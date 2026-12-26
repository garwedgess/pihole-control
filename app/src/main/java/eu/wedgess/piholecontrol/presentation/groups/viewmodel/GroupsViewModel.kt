package eu.wedgess.piholecontrol.presentation.groups.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.model.GroupInput
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.FetchManagedGroupsUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.GroupChangeUseCases
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.changes.ItemChanges
import eu.wedgess.piholecontrol.presentation.changes.ItemKind
import eu.wedgess.piholecontrol.presentation.compose.stateOfSelectedPiHole
import eu.wedgess.piholecontrol.presentation.compose.toFailureText
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract.Dialog
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract.Effect.Toast
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract.Event
import eu.wedgess.piholecontrol.presentation.management.DialogState
import eu.wedgess.piholecontrol.presentation.management.PiHoleListing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.TimeSource

@HiltViewModel
class GroupsViewModel @Inject constructor(
    fetchGroupsUseCase: FetchManagedGroupsUseCase,
    private val changes: GroupChangeUseCases,
    confirmedChanges: ConfirmedChanges,
    timeSource: TimeSource.WithComparableMarks,
    observeActiveUserUseCase: ObserveActiveUserUseCase
) : ViewModel(),
    EventDrivenViewModel<Event>,
    SideEffectViewModel<GroupsContract.Effect> by SideEffectViewModelImpl() {

    private val dialogs = DialogState<Dialog>(Dialog.None)
    private val listing = PiHoleListing(
        scope = viewModelScope,
        timeSource = timeSource,
        errorTitle = R.string.groups_fetch_error_title,
        fetch = { connection, isRetry -> fetchGroupsUseCase(connection, isRetry) },
        onRefreshFailed = { viewModelScope.emitSideEffect(Toast.RefreshFailed) },
        changes = ItemChanges(confirmedChanges, ItemKind.GROUP)
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState = combine(
        observeActiveUserUseCase()
            .onEach { listing.onConnectionSelected(it.getOrNull()) }
            .flatMapLatest { listing.result },
        listing.isRefreshing,
        dialogs.dialog,
        listing.changing
    ) { groups, isRefreshing, dialog, changing ->
        GroupsContract.UiState(groups, isRefreshing, dialog, changing)
    }
        .stateOfSelectedPiHole(viewModelScope, observeActiveUserUseCase(), GroupsContract.UiState())

    override fun onEvent(event: Event) {
        when (event) {
            Event.OnAddClick -> openForm(original = null)
            is Event.OnGroupClick -> openForm(event.group)
            is Event.OnSwitch -> switch(event.group, event.enabled)
            is Event.FormEvent -> dialogs.edit<Dialog.Form> { with(event) }
            Event.OnFormConfirmed -> save()
            Event.OnDeleteClick -> askToDelete()
            Event.OnDeleteConfirmed -> delete()
            Event.OnDisableDefaultConfirmed -> disableDefault()
            // Cancelling a confirmation that a form asked for goes back to the form.
            Event.OnDismissDialog ->
                dialogs.show((dialogs.current as? Dialog.ConfirmDisableDefault)?.form ?: Dialog.None)
            Event.OnRefresh -> listing.refresh(isRetry = true)
        }
    }

    private fun openForm(original: GroupEntity?) {
        val connection = listing.connection ?: return
        if (original != null && listing.isChanging(connection, original.id)) return
        dialogs.show(Dialog.Form(connection, original))
    }

    private fun switch(group: GroupEntity, enabled: Boolean) {
        val connection = listing.connection ?: return
        if (!enabled && group.id == GroupEntity.DEFAULT_ID) {
            dialogs.show(Dialog.ConfirmDisableDefault(connection, group))
        } else {
            setEnabled(connection, group, enabled)
        }
    }

    private fun disableDefault() {
        val confirmation = dialogs.current as? Dialog.ConfirmDisableDefault ?: return
        if (confirmation.form != null) {
            send(confirmation.form)
        } else {
            dialogs.show(Dialog.None)
            setEnabled(confirmation.connection, confirmation.group, enabled = false)
        }
    }

    private fun setEnabled(connection: ConnectionEntity, group: GroupEntity, enabled: Boolean) {
        fun failed(error: Throwable) = Toast.ChangeFailed(group.name, connection.name, error.toFailureText())
        val input = GroupInput(group.name, group.comment.orEmpty(), enabled)
        listing.change(
            connection = connection,
            id = group.id,
            noticeIfLeft = { failed(it).message },
            send = { changes.update(connection, group, input) }
        ) { result ->
            result.onFailure {
                Timber.e(it, "Failed to switch a group")
                emitSideEffect(failed(it))
            }
        }
    }

    private fun save() {
        val form = (dialogs.current as? Dialog.Form)?.takeIf { it.canConfirm } ?: return
        if (form.isTurningOffDefault) {
            dialogs.show(Dialog.ConfirmDisableDefault(form.connection, checkNotNull(form.original), form))
        } else {
            send(form)
        }
    }

    /** The form stays open until the Pi-hole confirmed the group, so that a failure does not lose the input. */
    private fun send(form: Dialog.Form) {
        val saving = form.copy(isSaving = true, problem = null)
        dialogs.show(saving)
        fun failed(error: Throwable) = Toast.SaveFailed(form.connection.name, error.toFailureText())
        val input = GroupInput(form.nameToSave, form.comment, form.enabled)
        listing.change(
            connection = form.connection,
            id = form.original?.id,
            noticeIfLeft = { failed(it).message },
            send = {
                if (form.original == null) {
                    changes.add(form.connection, input)
                } else {
                    changes.update(form.connection, form.original, input)
                }
            }
        ) { result ->
            result
                .onSuccess { dialogs.replaceIfOpen(saving, Dialog.None) }
                .onFailure {
                    Timber.e(it, "Failed to save a group")
                    val reason = it.toFailureText()
                    if (!dialogs.replaceIfOpen(saving, saving.copy(isSaving = false, problem = reason))) {
                        emitSideEffect(failed(it))
                    }
                }
        }
    }

    private fun askToDelete() {
        val form = (dialogs.current as? Dialog.Form)?.takeIf { it.canDelete } ?: return
        dialogs.show(Dialog.ConfirmDelete(form.connection, checkNotNull(form.original)))
    }

    /** Closing the dialog first means a second tap finds no confirmation and sends no request. */
    private fun delete() {
        val confirmation = dialogs.current as? Dialog.ConfirmDelete ?: return
        dialogs.show(Dialog.None)
        val (connection, group) = confirmation
        fun failed(error: Throwable) = Toast.DeleteFailed(group.name, connection.name, error.toFailureText())
        listing.change(
            connection = connection,
            id = group.id,
            noticeIfLeft = { failed(it).message },
            send = { changes.delete(connection, group) }
        ) { result ->
            result.onFailure {
                Timber.e(it, "Failed to delete a group")
                emitSideEffect(failed(it))
            }
        }
    }

    private fun Dialog.Form.with(input: Event.FormEvent): Dialog.Form = when (input) {
        is Event.OnNameChanged -> copy(name = input.name, problem = null)
        is Event.OnCommentChanged -> copy(comment = input.comment)
        is Event.OnEnabledChanged -> copy(enabled = input.enabled)
    }
}
