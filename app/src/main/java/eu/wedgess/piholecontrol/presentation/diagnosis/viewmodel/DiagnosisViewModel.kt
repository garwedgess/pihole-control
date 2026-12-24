package eu.wedgess.piholecontrol.presentation.diagnosis.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.RefreshTiming
import eu.wedgess.piholecontrol.domain.usecases.diagnosis.DismissDiagnosisMessagesUseCase
import eu.wedgess.piholecontrol.domain.usecases.diagnosis.FetchDiagnosisMessagesUseCase
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import eu.wedgess.piholecontrol.presentation.common.model.SelectionMode
import eu.wedgess.piholecontrol.presentation.common.model.selectedItems
import eu.wedgess.piholecontrol.presentation.compose.RefreshStatus
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.withFailedRefresh
import eu.wedgess.piholecontrol.presentation.compose.withRefreshStatus
import eu.wedgess.piholecontrol.presentation.diagnosis.DiagnosisContract
import eu.wedgess.piholecontrol.presentation.diagnosis.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.diagnosis.model.DiagnosisDialogType
import eu.wedgess.piholecontrol.presentation.diagnosis.model.DiagnosisMessageInfo
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.TimeSource

@HiltViewModel
class DiagnosisViewModel @Inject constructor(
    private val fetchDiagnosisMessagesUseCase: FetchDiagnosisMessagesUseCase,
    private val dismissDiagnosisMessagesUseCase: DismissDiagnosisMessagesUseCase,
    private val timeSource: TimeSource.WithComparableMarks,
    observeActiveUserUseCase: ObserveActiveUserUseCase
) : ViewModel(),
    EventDrivenViewModel<DiagnosisContract.Event>,
    SideEffectViewModel<DiagnosisContract.Effect> by SideEffectViewModelImpl() {

    private val _uiState = MutableStateFlow(DiagnosisContract.UiState.initial())
    private val _messagesResult = MutableStateFlow<UIResult<List<DiagnosisMessageInfo>>>(
        UIResult.Loading(ResultType.Loading.WithTitle())
    )

    private var selectedConnection: ConnectionEntity? = null
    private var loading: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val messagesResult = observeActiveUserUseCase()
        .onEach { onConnectionSelected(it.getOrNull()) }
        .flatMapLatest { _messagesResult }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UIResult.Loading(ResultType.Loading.WithTitle())
        )

    val uiState = combine(
        _uiState,
        messagesResult
    ) { uiState, messagesResult ->
        uiState.copy(messagesResult = messagesResult)
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DiagnosisContract.UiState.initial()
        )

    override fun onEvent(event: DiagnosisContract.Event) {
        when (event) {
            is DiagnosisContract.Event.OnDiagnosisMessageClick -> updateUiState {
                if (selectionMode is SelectionMode.Active) {
                    copy(selectionMode = selectionMode.toggle(event.message))
                } else {
                    copy(dialogType = DiagnosisDialogType.ShowMessageDetails(event.message))
                }
            }
            is DiagnosisContract.Event.OnDiagnosisMessageLongClick -> updateUiState {
                copy(selectionMode = selectionMode.toggle(event.message))
            }
            is DiagnosisContract.Event.OnDismissDiagnosisMessageClick -> updateUiState {
                copy(dialogType = DiagnosisDialogType.ConfirmDismissMessage(event.message))
            }
            DiagnosisContract.Event.OnDismissDiagnosisMessageConfirmed,
            DiagnosisContract.Event.OnDismissSelectedDiagnosisMessagesConfirmed ->
                dismissMessagesAwaitingConfirmation()
            DiagnosisContract.Event.OnDismissSelectedDiagnosisMessagesClick -> updateUiState {
                val selectedMessages = selectionMode.selectedItems()
                if (selectedMessages.isEmpty()) {
                    copy(selectionMode = SelectionMode.Inactive)
                } else {
                    copy(
                        dialogType = DiagnosisDialogType.ConfirmDismissSelectedMessages(
                            selectedMessages
                        )
                    )
                }
            }
            DiagnosisContract.Event.OnClearSelection -> updateUiState {
                copy(selectionMode = SelectionMode.Inactive)
            }
            DiagnosisContract.Event.OnDismissDialog -> updateUiState {
                copy(dialogType = DiagnosisDialogType.None)
            }
            DiagnosisContract.Event.OnRefresh -> refreshDiagnosisMessages(isRetry = true)
            DiagnosisContract.Event.OnRetry -> loadDiagnosisMessages(isRetry = true)
        }
    }

    /** The messages and the selection of one Pi-hole must not stay on the screen for another. */
    private fun onConnectionSelected(connection: ConnectionEntity?) {
        val isStillTheSame = connection != null && selectedConnection?.hasSameAccessAs(connection) == true
        // What is selected carries its connection, so any edit, even of the name, sets it apart from the list.
        if (connection != selectedConnection) updateUiState { copy(selectionMode = SelectionMode.Inactive) }
        selectedConnection = connection
        if (isStillTheSame && _messagesResult.value !is UIResult.Error) {
            refreshDiagnosisMessages()
        } else {
            loadDiagnosisMessages()
        }
    }

    private fun loadDiagnosisMessages(isRetry: Boolean = false) {
        _messagesResult.update { UIResult.Loading(ResultType.Loading.WithTitle()) }
        fetchDiagnosisMessages(isRetry) { error ->
            _messagesResult.update {
                UIResult.Error(
                    ResultType.Error.WithTitleAndSubTitleAndRetry(
                        title = UiText.StringResource(R.string.diagnosis_fetch_error_title),
                        subTitle = UiText.StringResourceWithArgs(
                            R.string.diagnosis_fetch_error,
                            error.message.orEmpty()
                        ),
                        onRetry = { onEvent(DiagnosisContract.Event.OnRetry) }
                    )
                )
            }
        }
    }

    /** Keeps what is shown until the Pi-hole answers. When there is nothing to keep, a failure has to be shown. */
    private fun refreshDiagnosisMessages(isRetry: Boolean = false) {
        if (_messagesResult.value is UIResult.Loading) return loadDiagnosisMessages(isRetry)
        updateUiState { copy(isRefreshing = true) }
        fetchDiagnosisMessages(isRetry) {
            _messagesResult.update { it.withFailedRefresh() }
            viewModelScope.emitSideEffect(DiagnosisContract.Effect.Toast.RefreshFailed)
        }
    }

    private fun fetchDiagnosisMessages(isRetry: Boolean, onFailure: (Throwable) -> Unit) {
        loading?.cancel()
        val connection = selectedConnection ?: return
        loading = viewModelScope.launch {
            fetchDiagnosisMessagesUseCase(connection, isRetry)
                .onSuccess { messages ->
                    _messagesResult.update {
                        messages.map { it.toInfo() }.toMessagesResult().withRefreshStatus(justRefreshed())
                    }
                }
                .onFailure { error ->
                    Timber.e(error, "Failed to fetch diagnosis messages")
                    onFailure(error)
                }
            updateUiState { copy(isRefreshing = false) }
        }
    }

    /** Closing the dialog first means a second tap finds no confirmation and sends no request. */
    private fun dismissMessagesAwaitingConfirmation() {
        val messages = when (val dialog = _uiState.value.dialogType) {
            is DiagnosisDialogType.ConfirmDismissMessage -> setOf(dialog.message)
            is DiagnosisDialogType.ConfirmDismissSelectedMessages -> dialog.messages
            else -> return
        }
        updateUiState { copy(dialogType = DiagnosisDialogType.None, selectionMode = SelectionMode.Inactive) }
        val connection = messages.first().connection
        viewModelScope.launch {
            dismissDiagnosisMessagesUseCase(connection, messages.map { it.id })
                .onSuccess { emitSideEffect(DiagnosisContract.Effect.Toast.MessageDismissed(connection.name)) }
                .onFailure {
                    Timber.e(it, "Failed to dismiss diagnosis messages")
                    emitSideEffect(
                        DiagnosisContract.Effect.Toast.MessageDismissFailed(connection.name, it.message.orEmpty())
                    )
                }
            if (selectedConnection?.hasSameAccessAs(connection) == true) refreshDiagnosisMessages()
        }
    }

    /** This screen has no interval of its own, so the shortest limit applies. */
    private fun justRefreshed() = RefreshStatus(
        freshness = DataFreshness(timeSource.markNow(), staleAfter = RefreshTiming.MIN_STALE_AFTER),
        refreshesItself = false,
        onRetry = { refreshDiagnosisMessages(isRetry = true) }
    )

    private fun updateUiState(block: DiagnosisContract.UiState.() -> DiagnosisContract.UiState) {
        _uiState.update { it.block() }
    }

    private fun SelectionMode<DiagnosisMessageInfo>.toggle(
        item: DiagnosisMessageInfo
    ): SelectionMode<DiagnosisMessageInfo> {
        val selected = when (this) {
            is SelectionMode.Active -> selected.toMutableSet()
            SelectionMode.Inactive -> mutableSetOf()
        }
        if (!selected.add(item)) {
            selected.remove(item)
        }
        return if (selected.isEmpty()) SelectionMode.Inactive else SelectionMode.Active(selected)
    }

    private fun List<DiagnosisMessageInfo>.toMessagesResult(): UIResult<List<DiagnosisMessageInfo>> {
        return if (isEmpty()) {
            UIResult.Empty(
                ResultType.Empty.WithTitleAndSubTitle(
                    title = UiText.StringResource(R.string.diagnosis_empty_title),
                    subTitle = UiText.StringResource(R.string.diagnosis_empty_message)
                )
            )
        } else {
            UIResult.Loaded(this)
        }
    }
}
