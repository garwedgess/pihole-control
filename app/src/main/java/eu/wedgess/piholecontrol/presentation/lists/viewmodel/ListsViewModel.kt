package eu.wedgess.piholecontrol.presentation.lists.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.AdlistInput
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ListGroupsNotSaved
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.FetchAllGroupsUseCase
import eu.wedgess.piholecontrol.domain.usecases.lists.FetchListsUseCase
import eu.wedgess.piholecontrol.domain.usecases.lists.ListChangeUseCases
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.changes.ItemChanges
import eu.wedgess.piholecontrol.presentation.changes.ItemKind
import eu.wedgess.piholecontrol.presentation.compose.stateOfSelectedPiHole
import eu.wedgess.piholecontrol.presentation.compose.toFailureText
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.lists.ListsContract
import eu.wedgess.piholecontrol.presentation.lists.ListsContract.Dialog
import eu.wedgess.piholecontrol.presentation.lists.ListsContract.Effect.Toast
import eu.wedgess.piholecontrol.presentation.lists.ListsContract.Event
import eu.wedgess.piholecontrol.presentation.management.DialogState
import eu.wedgess.piholecontrol.presentation.management.PiHoleListing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.TimeSource

@HiltViewModel
class ListsViewModel @Inject constructor(
    fetchListsUseCase: FetchListsUseCase,
    private val changes: ListChangeUseCases,
    confirmedChanges: ConfirmedChanges,
    private val fetchGroupsUseCase: FetchAllGroupsUseCase,
    timeSource: TimeSource.WithComparableMarks,
    observeActiveUserUseCase: ObserveActiveUserUseCase
) : ViewModel(),
    EventDrivenViewModel<Event>,
    SideEffectViewModel<ListsContract.Effect> by SideEffectViewModelImpl() {

    private val _uiState = MutableStateFlow(ListsContract.UiState())
    private val dialogs = DialogState<Dialog>(Dialog.None)
    private val listing = PiHoleListing(
        scope = viewModelScope,
        timeSource = timeSource,
        errorTitle = R.string.lists_fetch_error_title,
        fetch = { connection, isRetry -> fetchListsUseCase(connection, isRetry) },
        onRefreshFailed = { viewModelScope.emitSideEffect(Toast.RefreshFailed) },
        changes = ItemChanges(confirmedChanges, ItemKind.LIST)
    )
    private var loadingGroups: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState = combine(
        _uiState,
        observeActiveUserUseCase()
            .onEach { listing.onConnectionSelected(it.getOrNull()) }
            .flatMapLatest { listing.result },
        listing.isRefreshing,
        dialogs.dialog,
        listing.changing
    ) { uiState, lists, isRefreshing, dialog, changing ->
        uiState.copy(lists = lists, isRefreshing = isRefreshing, dialog = dialog, changing = changing)
    }
        .stateOfSelectedPiHole(viewModelScope, observeActiveUserUseCase(), ListsContract.UiState())

    override fun onEvent(event: Event) {
        when (event) {
            is Event.OnTabSelected -> _uiState.update { it.copy(tab = event.tab) }
            Event.OnAddClick -> openForm(_uiState.value.tab)
            is Event.OnListClick -> openForm(event.list.type, event.list)
            is Event.OnSwitch -> setEnabled(event.list, event.enabled)
            is Event.FormEvent -> dialogs.edit<Dialog.Form> { with(event) }
            Event.OnRetryLoadingGroups -> (dialogs.current as? Dialog.Form)?.let { loadGroups(it.connection) }
            Event.OnFormConfirmed -> save()
            Event.OnDeleteClick -> askToDelete()
            Event.OnDeleteConfirmed -> delete()
            Event.OnDismissDialog -> dialogs.show(Dialog.None)
            Event.OnRefresh -> listing.refresh(isRetry = true)
        }
    }

    private fun openForm(type: AdlistType, original: AdlistEntity? = null) {
        val connection = listing.connection ?: return
        if (original != null && listing.isChanging(connection, original.id)) return
        dialogs.show(Dialog.Form(connection, type, original))
        loadGroups(connection)
    }

    /** The groups of the Pi-hole of the form, which need not be the selected one any more. */
    private fun loadGroups(connection: ConnectionEntity) {
        loadingGroups?.cancel()
        dialogs.edit<Dialog.Form> { copy(groups = RuleGroups.Loading) }
        loadingGroups = viewModelScope.launch {
            val groups = fetchGroupsUseCase(connection).fold(
                onSuccess = { RuleGroups.Loaded(it) },
                onFailure = {
                    Timber.e(it, "Failed to read the groups for a list")
                    RuleGroups.Unavailable
                }
            )
            dialogs.edit<Dialog.Form> { if (this.connection == connection) copy(groups = groups) else this }
        }
    }

    private fun setEnabled(list: AdlistEntity, enabled: Boolean) {
        val connection = listing.connection ?: return
        fun failed(error: Throwable) = Toast.ChangeFailed(connection.name, error.toFailureText())
        listing.change(
            connection = connection,
            id = list.id,
            noticeIfLeft = { failed(it).message },
            send = { changes.update(connection, list, AdlistInput(list.comment, enabled, groups = null)) }
        ) { result ->
            result.onFailure {
                Timber.e(it, "Failed to switch a list")
                emitSideEffect(failed(it))
            }
        }
    }

    /** The form stays open until the Pi-hole confirmed the list, so that a failure does not lose the input. */
    private fun save() {
        val form = (dialogs.current as? Dialog.Form)?.takeIf { it.canConfirm } ?: return
        val saving = form.copy(isSaving = true, problem = null)
        dialogs.show(saving)
        val input = AdlistInput(form.comment, form.enabled, form.groupsToSave)
        listing.change(
            connection = form.connection,
            id = form.original?.id,
            noticeIfLeft = { Toast.SaveFailed(form.connection.name, it.toFailureText()).message },
            send = {
                if (form.original == null) {
                    changes.add(form.connection, form.type, form.address.trim(), input)
                } else {
                    changes.update(form.connection, form.original, input)
                }
            }
        ) { result ->
            result
                .onSuccess { dialogs.replaceIfOpen(saving, Dialog.None) }
                .onFailure { showProblem(saving, it) }
        }
    }

    private fun showProblem(saving: Dialog.Form, error: Throwable) {
        Timber.e(error, "Failed to save a list")
        val reason = error.toFailureText()
        // With the groups not saved the list exists by now, so adding it again would not help.
        val isFormStillUseful = error !is ListGroupsNotSaved
        val next = if (isFormStillUseful) saving.copy(isSaving = false, problem = reason) else Dialog.None
        if (!dialogs.replaceIfOpen(saving, next) || !isFormStillUseful) {
            viewModelScope.emitSideEffect(Toast.SaveFailed(saving.connection.name, reason))
        }
    }

    private fun askToDelete() {
        val form = (dialogs.current as? Dialog.Form)?.takeIf { !it.isSaving } ?: return
        val list = form.original ?: return
        dialogs.show(Dialog.ConfirmDelete(form.connection, list))
    }

    /** Closing the dialog first means a second tap finds no confirmation and sends no request. */
    private fun delete() {
        val confirmation = dialogs.current as? Dialog.ConfirmDelete ?: return
        dialogs.show(Dialog.None)
        val (connection, list) = confirmation
        fun failed(error: Throwable) = Toast.DeleteFailed(connection.name, error.toFailureText())
        listing.change(
            connection = connection,
            id = list.id,
            noticeIfLeft = { failed(it).message },
            send = { changes.delete(connection, list) }
        ) { result ->
            result.onFailure {
                Timber.e(it, "Failed to delete a list")
                emitSideEffect(failed(it))
            }
        }
    }

    private fun Dialog.Form.with(input: Event.FormEvent): Dialog.Form = when (input) {
        is Event.OnAddressChanged -> copy(address = input.address, problem = null)
        is Event.OnCommentChanged -> copy(comment = input.comment)
        is Event.OnEnabledChanged -> copy(enabled = input.enabled)
        is Event.OnGroupsChanged -> copy(chosenIds = input.groups.map { it.id }.toSet())
    }
}
