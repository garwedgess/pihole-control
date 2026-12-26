package eu.wedgess.piholecontrol.presentation.localdns.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OriginalNotRemoved
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.RefreshTiming
import eu.wedgess.piholecontrol.domain.usecases.localdns.FetchLocalDnsRecordsUseCase
import eu.wedgess.piholecontrol.domain.usecases.localdns.LocalDnsChangeUseCases
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.changes.failureNotice
import eu.wedgess.piholecontrol.presentation.common.model.SelectionMode
import eu.wedgess.piholecontrol.presentation.common.model.selectedItems
import eu.wedgess.piholecontrol.presentation.common.model.toggle
import eu.wedgess.piholecontrol.presentation.compose.RefreshStatus
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.stateOfSelectedPiHole
import eu.wedgess.piholecontrol.presentation.compose.toFailureText
import eu.wedgess.piholecontrol.presentation.compose.withFailedRefresh
import eu.wedgess.piholecontrol.presentation.compose.withRefreshStatus
import eu.wedgess.piholecontrol.presentation.localdns.LocalDnsContract
import eu.wedgess.piholecontrol.presentation.localdns.extensions.toDraft
import eu.wedgess.piholecontrol.presentation.localdns.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.localdns.extensions.toUpdateEntity
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsDialogType
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsRecordDraft
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsRecordInfo
import eu.wedgess.piholecontrol.utils.UiText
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
class LocalDnsViewModel @Inject constructor(
    private val fetchLocalDnsRecordsUseCase: FetchLocalDnsRecordsUseCase,
    private val changes: LocalDnsChangeUseCases,
    private val confirmedChanges: ConfirmedChanges,
    private val timeSource: TimeSource.WithComparableMarks,
    observeActiveUserUseCase: ObserveActiveUserUseCase
) : ViewModel(),
    EventDrivenViewModel<LocalDnsContract.Event>,
    SideEffectViewModel<LocalDnsContract.Effect> by SideEffectViewModelImpl() {

    private val _uiState = MutableStateFlow(LocalDnsContract.UiState.initial())
    private val _recordsResult = MutableStateFlow<UIResult<List<LocalDnsRecordInfo>>>(
        UIResult.Loading(ResultType.Loading.WithTitle())
    )

    private var selectedConnection: ConnectionEntity? = null
    private var loading: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState = combine(
        _uiState,
        observeActiveUserUseCase()
            .onEach { onConnectionSelected(it.getOrNull()) }
            .flatMapLatest { _recordsResult }
    ) { uiState, recordsResult ->
        uiState.copy(recordsResult = recordsResult)
    }
        .stateOfSelectedPiHole(viewModelScope, observeActiveUserUseCase(), LocalDnsContract.UiState.initial())

    override fun onEvent(event: LocalDnsContract.Event) {
        when (event) {
            LocalDnsContract.Event.OnShowSearchView -> updateUiState { copy(showSearchView = true) }
            is LocalDnsContract.Event.OnSearchExpandedChanged -> updateUiState {
                copy(showSearchView = event.expanded)
            }
            is LocalDnsContract.Event.OnSearchQueryChanged -> updateUiState {
                copy(searchQuery = event.query)
            }
            is LocalDnsContract.Event.OnClearSearchQuery -> handleClearSearchQuery(event.query)
            LocalDnsContract.Event.OnAddLocalDnsRecordClick -> selectedConnection?.let {
                updateUiState { copy(dialogType = LocalDnsDialogType.RecordForm(connection = it)) }
            }
            is LocalDnsContract.Event.OnLocalDnsRecordClick -> updateUiState {
                if (selectionMode is SelectionMode.Active) {
                    copy(selectionMode = selectionMode.toggle(event.record))
                } else {
                    copy(dialogType = LocalDnsDialogType.ShowLocalDnsRecordInfo(event.record))
                }
            }
            is LocalDnsContract.Event.OnLocalDnsRecordLongClick -> updateUiState {
                copy(selectionMode = selectionMode.toggle(event.record))
            }
            is LocalDnsContract.Event.OnEditLocalDnsRecordClick -> updateUiState {
                copy(
                    dialogType = LocalDnsDialogType.RecordForm(
                        connection = event.record.connection,
                        draft = event.record.toDraft(),
                        original = event.record
                    )
                )
            }
            is LocalDnsContract.Event.OnDeleteLocalDnsRecordClick -> updateUiState {
                copy(dialogType = LocalDnsDialogType.ConfirmDeleteLocalDnsRecord(event.record))
            }
            LocalDnsContract.Event.OnRecordFormConfirmed -> saveRecordForm()
            LocalDnsContract.Event.OnDeleteLocalDnsRecordConfirmed -> deleteRecordAwaitingConfirmation()
            LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsClick -> updateUiState {
                val selectedRecords = selectionMode.selectedItems()
                if (selectedRecords.isEmpty()) {
                    copy(selectionMode = SelectionMode.Inactive)
                } else {
                    copy(
                        dialogType = LocalDnsDialogType.ConfirmDeleteSelectedLocalDnsRecords(
                            selectedRecords
                        )
                    )
                }
            }
            LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsConfirmed ->
                deleteRecordsAwaitingConfirmation()
            LocalDnsContract.Event.OnClearSelection -> updateUiState {
                copy(selectionMode = SelectionMode.Inactive)
            }
            is LocalDnsContract.Event.OnLocalDnsRecordIpAddressChanged ->
                updateDraft { copy(ipAddress = event.ipAddress) }
            is LocalDnsContract.Event.OnLocalDnsRecordDomainChanged ->
                updateDraft { copy(domain = event.domain) }
            LocalDnsContract.Event.OnRefresh -> refreshLocalDnsRecords(isRetry = true)
            LocalDnsContract.Event.OnDismissDialog -> updateUiState {
                copy(dialogType = LocalDnsDialogType.None)
            }
            LocalDnsContract.Event.OnRetry -> loadLocalDnsRecords(isRetry = true)
        }
    }

    /** The records and the selection of one Pi-hole must not stay on the screen for another. */
    private fun onConnectionSelected(connection: ConnectionEntity?) {
        val isStillTheSame = connection != null && selectedConnection?.hasSameAccessAs(connection) == true
        // What is selected carries its connection, so any edit, even of the name, sets it apart from the list.
        if (connection != selectedConnection) updateUiState { copy(selectionMode = SelectionMode.Inactive) }
        selectedConnection = connection
        if (isStillTheSame && _recordsResult.value !is UIResult.Error) {
            refreshLocalDnsRecords()
        } else {
            loadLocalDnsRecords()
        }
    }

    private fun loadLocalDnsRecords(isRetry: Boolean = false) {
        _recordsResult.update { UIResult.Loading(ResultType.Loading.WithTitle()) }
        fetchLocalDnsRecords(isRetry) { error ->
            _recordsResult.update {
                UIResult.Error(
                    ResultType.Error.WithTitleAndSubTitleAndRetry(
                        title = UiText.StringResource(R.string.local_dns_fetch_error_title),
                        subTitle = error.toFailureText(),
                        onRetry = { onEvent(LocalDnsContract.Event.OnRetry) }
                    )
                )
            }
        }
    }

    /** Keeps what is shown until the Pi-hole answers. When there is nothing to keep, a failure has to be shown. */
    private fun refreshLocalDnsRecords(isRetry: Boolean = false) {
        if (_recordsResult.value is UIResult.Loading) return loadLocalDnsRecords(isRetry)
        updateUiState { copy(isRefreshing = true) }
        fetchLocalDnsRecords(isRetry) {
            _recordsResult.update { it.withFailedRefresh() }
            viewModelScope.emitSideEffect(LocalDnsContract.Effect.Toast.RefreshFailed)
        }
    }

    private fun fetchLocalDnsRecords(isRetry: Boolean, onFailure: (Throwable) -> Unit) {
        loading?.cancel()
        val connection = selectedConnection ?: return
        loading = viewModelScope.launch {
            fetchLocalDnsRecordsUseCase(connection, isRetry)
                .onSuccess { records ->
                    _recordsResult.update {
                        records.map { it.toInfo() }.toRecordsResult().withRefreshStatus(justRefreshed())
                    }
                }
                .onFailure { error ->
                    Timber.e(error, "Failed to fetch local DNS records")
                    onFailure(error)
                }
            updateUiState { copy(isRefreshing = false) }
        }
    }

    /** The form stays open until the Pi-hole confirmed the record, so that a failure does not lose the input. */
    private fun saveRecordForm() {
        val form = (_uiState.value.dialogType as? LocalDnsDialogType.RecordForm)?.takeIf { it.canConfirm } ?: return
        val savingForm = form.copy(isSaving = true, problem = null)
        updateUiState { copy(dialogType = savingForm) }
        val piHole = form.connection.name
        viewModelScope.launch {
            confirmedChanges.carryOut<Result<*>>(
                { it.failureNotice { error -> savingForm.toFailureToast(error.toFailureText()).message } }
            ) { save(form) }
                .onSuccess {
                    replaceIfOpen(savingForm, LocalDnsDialogType.None)
                    emitSideEffect(
                        if (form.original == null) {
                            LocalDnsContract.Effect.Toast.RecordAdded(piHole)
                        } else {
                            LocalDnsContract.Effect.Toast.RecordUpdated(piHole)
                        }
                    )
                }
                .onFailure {
                    Timber.e(it, "Failed to save local DNS record")
                    showProblem(savingForm, it)
                }
            refreshRecordsOf(form.connection)
        }
    }

    private suspend fun save(form: LocalDnsDialogType.RecordForm) = if (form.original == null) {
        changes.add(form.connection, ipAddress = form.draft.ipAddress, domain = form.draft.domain)
    } else {
        changes.update(form.connection, form.draft.toUpdateEntity(form.original.rawValue))
    }

    private fun showProblem(savingForm: LocalDnsDialogType.RecordForm, error: Throwable) {
        val reason = error.toFailureText()
        val isFormOpen = if (error is OriginalNotRemoved) {
            // The new record exists, so saving the form again would not help.
            replaceIfOpen(savingForm, LocalDnsDialogType.None)
            false
        } else {
            replaceIfOpen(savingForm, savingForm.copy(isSaving = false, problem = reason))
        }
        if (!isFormOpen) viewModelScope.emitSideEffect(savingForm.toFailureToast(reason))
    }

    private fun LocalDnsDialogType.RecordForm.toFailureToast(reason: UiText) = if (original == null) {
        LocalDnsContract.Effect.Toast.RecordAddFailed(connection.name, reason)
    } else {
        LocalDnsContract.Effect.Toast.RecordUpdateFailed(connection.name, reason)
    }

    /** Leaves the dialogs alone if the user closed this form while it was being saved. */
    private fun replaceIfOpen(savingForm: LocalDnsDialogType.RecordForm, dialog: LocalDnsDialogType): Boolean {
        val isOpen = _uiState.value.dialogType == savingForm
        if (isOpen) updateUiState { copy(dialogType = dialog) }
        return isOpen
    }

    /** Closing the dialog first means a second tap finds no confirmation and sends no request. */
    private fun deleteRecordAwaitingConfirmation() {
        val confirmation =
            _uiState.value.dialogType as? LocalDnsDialogType.ConfirmDeleteLocalDnsRecord ?: return
        updateUiState { copy(dialogType = LocalDnsDialogType.None) }
        val record = confirmation.record
        val piHole = record.connection.name
        fun failed(error: Throwable) = LocalDnsContract.Effect.Toast.RecordDeleteFailed(piHole, error.toFailureText())
        viewModelScope.launch {
            confirmedChanges.carryOut<Result<*>>({ it.failureNotice { error -> failed(error).message } }) {
                changes.delete(record.connection, record.rawValue)
            }
                .onSuccess { emitSideEffect(LocalDnsContract.Effect.Toast.RecordDeleted(piHole)) }
                .onFailure {
                    Timber.e(it, "Failed to delete local DNS record")
                    emitSideEffect(failed(it))
                }
            refreshRecordsOf(record.connection)
        }
    }

    private fun deleteRecordsAwaitingConfirmation() {
        val confirmation =
            _uiState.value.dialogType as? LocalDnsDialogType.ConfirmDeleteSelectedLocalDnsRecords ?: return
        updateUiState { copy(dialogType = LocalDnsDialogType.None, selectionMode = SelectionMode.Inactive) }
        val records = confirmation.records
        val connection = records.first().connection
        fun partly(failed: Int) =
            LocalDnsContract.Effect.Toast.SelectedRecordsDeleteFailed(connection.name, failed, records.size)
        viewModelScope.launch {
            val failed = confirmedChanges.carryOut<List<LocalDnsRecordInfo>>(
                { notDeleted -> partly(notDeleted.size).message.takeIf { notDeleted.isNotEmpty() } }
            ) {
                records.filter { record ->
                    changes.delete(record.connection, record.rawValue)
                        .onFailure { Timber.e(it, "Failed to delete a selected local DNS record") }
                        .isFailure
                }
            }
            emitSideEffect(
                if (failed.isEmpty()) {
                    LocalDnsContract.Effect.Toast.SelectedRecordsDeleted(connection.name)
                } else {
                    partly(failed.size)
                }
            )
            nameNotDeleted(connection, failed)
            refreshRecordsOf(connection)
        }
    }

    /** Unless another Pi-hole was selected or another dialog was opened in the meantime. */
    private fun nameNotDeleted(connection: ConnectionEntity, failed: List<LocalDnsRecordInfo>) {
        val isStillShown = selectedConnection?.hasSameAccessAs(connection) == true
        if (failed.isNotEmpty() && isStillShown && _uiState.value.dialogType == LocalDnsDialogType.None) {
            val notDeleted = LocalDnsDialogType.SelectedRecordsNotDeleted(connection.name, failed.map { it.rawValue })
            updateUiState { copy(dialogType = notDeleted) }
        }
    }

    /** Shows what the Pi-hole has now, unless another one was selected in the meantime. */
    private fun refreshRecordsOf(connection: ConnectionEntity) {
        if (selectedConnection?.hasSameAccessAs(connection) == true) refreshLocalDnsRecords()
    }

    private fun handleClearSearchQuery(query: String) {
        if (query.isEmpty()) {
            updateUiState { copy(showSearchView = false) }
        } else {
            updateUiState { copy(searchQuery = "") }
        }
    }

    private fun updateDraft(change: LocalDnsRecordDraft.() -> LocalDnsRecordDraft) {
        val form = _uiState.value.dialogType as? LocalDnsDialogType.RecordForm ?: return
        if (!form.isSaving) updateUiState { copy(dialogType = form.copy(draft = form.draft.change())) }
    }

    /** This screen has no interval of its own, so the shortest limit applies. */
    private fun justRefreshed() = RefreshStatus(
        freshness = DataFreshness(timeSource.markNow(), staleAfter = RefreshTiming.MIN_STALE_AFTER),
        refreshesItself = false,
        onRetry = { refreshLocalDnsRecords(isRetry = true) }
    )

    private fun updateUiState(block: LocalDnsContract.UiState.() -> LocalDnsContract.UiState) {
        _uiState.update { it.block() }
    }

    private fun List<LocalDnsRecordInfo>.toRecordsResult(): UIResult<List<LocalDnsRecordInfo>> {
        return if (isEmpty()) {
            UIResult.Empty(
                ResultType.Empty.WithTitle(
                    UiText.StringResource(R.string.local_dns_empty_title)
                )
            )
        } else {
            UIResult.Loaded(this)
        }
    }
}
