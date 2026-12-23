package eu.wedgess.piholecontrol.presentation.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingChangeOutcome
import eu.wedgess.piholecontrol.domain.model.BlockingChangeResult
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.usecases.app.ChangeBlockingUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchAppInfoUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchBlockingTargetsUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.ObserveNetworkConnectivityUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.SetConnectionAsActiveUseCase
import eu.wedgess.piholecontrol.presentation.app.AppContract
import eu.wedgess.piholecontrol.presentation.app.model.AppDialogType
import eu.wedgess.piholecontrol.presentation.app.model.DisableDurationChoice
import eu.wedgess.piholecontrol.presentation.app.model.withAppInfo
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    private val fetchAppInfoUseCase: FetchAppInfoUseCase,
    private val fetchBlockingTargetsUseCase: FetchBlockingTargetsUseCase,
    private val changeBlockingUseCase: ChangeBlockingUseCase,
    private val setConnectionAsActiveUseCase: SetConnectionAsActiveUseCase,
    private val observeNetworkConnectivityUseCase: ObserveNetworkConnectivityUseCase
) : ViewModel(),
    EventDrivenViewModel<AppContract.Event>,
    SideEffectViewModel<AppContract.Effect> by SideEffectViewModelImpl() {

    private val _uiState = MutableStateFlow(AppContract.UiState.initial())
    private var timerJob: Job? = null
    private var blockingChangeJob: Job? = null
    private var shouldShowNetworkStatus: Boolean = false

    val uiState = combine(
        fetchAppInfoUseCase(),
        _uiState
    ) { appInfo, uiState ->
        uiState.copy(
            appInfo = appInfo,
            appBarState = uiState.appBarState.withAppInfo(
                adBlockingEnabled = appInfo.status == StatusEntity.ENABLED,
                currentConnection = appInfo.currentConnection,
                connections = appInfo.connections
            )
        )
    }
        .onCompletion {
            shouldShowNetworkStatus = false
        }
        .onStart {
            observeNetworkConnectivityUseCase()
                .onEach { handleNetworkStatusChange(it) }
                .launchIn(viewModelScope)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppContract.UiState.initial()
        )

    override fun onEvent(event: AppContract.Event) {
        when (event) {
            AppContract.Event.DismissDialog -> _uiState.update {
                it.copy(dialogType = AppDialogType.None)
            }

            is AppContract.Event.ChangeDisableDuration -> changeDisableDuration(event.choice)
            AppContract.Event.SetDisabledStatus,
            AppContract.Event.SetEnabledStatus -> confirmBlockingChange()
            is AppContract.Event.OnConnectionSelected -> setConnectionActive(event.mihHole)
            AppContract.Event.CancelBlockingChange -> cancelBlockingChange()
            AppContract.Event.RetryBlockingChange -> retryBlockingChange()
            AppContract.Event.ShowEnabledStatusDialog -> showBlockingDialog(isEnabling = true)
            AppContract.Event.ShowDisabledStatusDialog -> showBlockingDialog(isEnabling = false)
            AppContract.Event.RetryLoadingBlockingTargets -> retryLoadingBlockingTargets()
            AppContract.Event.ChooseSelectedConnectionOnly -> confirmForSelectedConnectionOnly()

            is AppContract.Event.UpdateAppBarState -> {
                _uiState.update {
                    it.copy(appBarState = event.updateState)
                }
            }
        }
    }

    private fun handleNetworkStatusChange(connectionState: NetworkConnectionState) {
        when (connectionState) {
            NetworkConnectionState.Available -> {
                startTimer()
            }

            NetworkConnectionState.Unavailable -> {
                shouldShowNetworkStatus = true
                timerJob?.cancel()
            }
        }
        _uiState.update {
            it.copy(
                networkConnectionState = it.networkConnectionState.copy(
                    networkConnectionState = connectionState,
                    isVisible = shouldShowNetworkStatus
                )
            )
        }
        if (!shouldShowNetworkStatus) shouldShowNetworkStatus = true
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            delay(CONNECTION_DISMISS_TIME)
            _uiState.update {
                it.copy(networkConnectionState = it.networkConnectionState.copy(isVisible = false))
            }
        }
    }

    private fun setConnectionActive(mihHole: ConnectionEntity) {
        viewModelScope.launch {
            setConnectionAsActiveUseCase(mihHole.id)
                .onFailure { Timber.e(it, "Failed to change active connection") }
        }
    }

    private fun changeDisableDuration(choice: DisableDurationChoice) {
        _uiState.update {
            val dialog = it.dialogType as? AppDialogType.DisableAdBlocking ?: return
            it.copy(dialogType = dialog.copy(durationChoice = choice))
        }
    }

    private fun showBlockingDialog(
        isEnabling: Boolean,
        selectedConnection: ConnectionEntity = uiState.value.appInfo.currentConnection
    ) {
        viewModelScope.launch {
            val dialog = fetchBlockingTargetsUseCase(selectedConnection).fold(
                onSuccess = { targets ->
                    if (targets.isEmpty()) {
                        AppDialogType.BlockingTargetsUnavailable(isEnabling, selectedConnection = null)
                    } else {
                        confirmationDialog(isEnabling, targets)
                    }
                },
                onFailure = {
                    Timber.e(it, "Failed to load the Pi-holes to change")
                    AppDialogType.BlockingTargetsUnavailable(isEnabling, selectedConnection)
                }
            )
            _uiState.update { if (it.dialogType == AppDialogType.None) it.copy(dialogType = dialog) else it }
        }
    }

    private fun confirmationDialog(isEnabling: Boolean, targets: List<ConnectionEntity>): AppDialogType =
        if (isEnabling) AppDialogType.EnableAdBlocking(targets) else AppDialogType.DisableAdBlocking(targets)

    private fun retryLoadingBlockingTargets() {
        val dialog = _uiState.value.dialogType as? AppDialogType.BlockingTargetsUnavailable ?: return
        _uiState.update { it.copy(dialogType = AppDialogType.None) }
        showBlockingDialog(dialog.isEnabling, dialog.selectedConnection ?: return)
    }

    /** Asks for a confirmation of its own. The user had chosen to change all of them, which is something else. */
    private fun confirmForSelectedConnectionOnly() {
        val dialog = _uiState.value.dialogType as? AppDialogType.BlockingTargetsUnavailable ?: return
        val selectedConnection = dialog.selectedConnection ?: return
        _uiState.update {
            it.copy(dialogType = confirmationDialog(dialog.isEnabling, listOf(selectedConnection)))
        }
    }

    private fun confirmBlockingChange() {
        when (val dialog = _uiState.value.dialogType) {
            is AppDialogType.EnableAdBlocking -> changeBlocking(dialog.targets, BlockingChange.Enable)
            is AppDialogType.DisableAdBlocking -> {
                val duration = dialog.durationChoice.duration ?: return
                changeBlocking(dialog.targets, BlockingChange.Disable(duration))
            }

            is AppDialogType.BlockingTargetsUnavailable,
            is AppDialogType.BlockingChangeProgress,
            AppDialogType.None -> Unit
        }
    }

    private fun retryBlockingChange() {
        val dialog = _uiState.value.dialogType as? AppDialogType.BlockingChangeProgress ?: return
        if (!dialog.isRunning) changeBlocking(dialog.targetsWithoutSuccess, dialog.change, dialog.unconfirmedTargets)
    }

    private fun changeBlocking(
        targets: List<ConnectionEntity>,
        change: BlockingChange,
        unconfirmed: Set<UUID> = emptySet()
    ) {
        val waiting = targets.map { BlockingChangeResult(it, BlockingChangeOutcome.InProgress) }
        var progress = AppDialogType.BlockingChangeProgress(change, waiting)
        // Replaces the dialog before the request starts, so a second tap finds nothing to confirm.
        _uiState.update { it.copy(dialogType = progress) }
        blockingChangeJob = viewModelScope.launch {
            changeBlockingUseCase(targets, change, unconfirmed).collect { results ->
                progress = progress.copy(results = results)
                _uiState.update { it.copy(dialogType = progress) }
            }
            if (progress.targetsWithoutSuccess.isEmpty()) {
                _uiState.update { it.copy(dialogType = AppDialogType.None) }
                viewModelScope.emitSideEffect(AppContract.Effect.ShowMessage(progress.successMessage()))
            }
            delay(REFRESH_DELAY)
            fetchAppInfoUseCase.refresh()
        }
    }

    private fun cancelBlockingChange() {
        val dialog = _uiState.value.dialogType as? AppDialogType.BlockingChangeProgress ?: return
        blockingChangeJob?.cancel()
        _uiState.update { it.copy(dialogType = dialog.cancelled()) }
        fetchAppInfoUseCase.refresh()
    }
}

private const val CONNECTION_DISMISS_TIME: Long = 3_000
private const val REFRESH_DELAY: Long = 300
