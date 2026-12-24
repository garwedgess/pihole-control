package eu.wedgess.piholecontrol.presentation.connections.modify.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionInput
import eu.wedgess.piholecontrol.domain.model.ConnectionInputValidation
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.usecases.connections.DeleteClearTextPasswordsUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchConnectionByIdUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.SaveConnectionUseCase
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import eu.wedgess.piholecontrol.presentation.base.UiStateViewModel
import eu.wedgess.piholecontrol.presentation.base.UiStateViewModelImpl
import eu.wedgess.piholecontrol.presentation.connections.modify.ModifyConnectionsContract
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType
import eu.wedgess.piholecontrol.presentation.connections.modify.model.toConnectionFailureMessage
import eu.wedgess.piholecontrol.presentation.navigation.Screens
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ModifyConnectionViewModel @Inject constructor(
    private val fetchConnectionByIdUseCase: FetchConnectionByIdUseCase,
    private val saveConnectionUseCase: SaveConnectionUseCase,
    private val deleteClearTextPasswordsUseCase: DeleteClearTextPasswordsUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel(),
    EventDrivenViewModel<ModifyConnectionsContract.Event>,
    SideEffectViewModel<ModifyConnectionsContract.Effect> by SideEffectViewModelImpl(),
    UiStateViewModel<ModifyConnectionsContract.UiState> by UiStateViewModelImpl(
        ModifyConnectionsContract.UiState.initial()
    ) {

    private val existingConnectionId: UUID? =
        savedStateHandle.toRoute<Screens.ModifyConnection>().connectionId?.run {
            UUID.fromString(this@run)
        }

    private val newConnectionId = UUID.randomUUID()
    private var saving: Job? = null

    /** A cancelled test goes on until its sign-in is answered. The next one waits, so that only one runs at a time. */
    private val oneTestAtATime = Mutex()

    init {
        updateUiState { copy(isLoading = existingConnectionId != null) }
    }

    override fun onEvent(event: ModifyConnectionsContract.Event) {
        when (event) {
            ModifyConnectionsContract.Event.FetchCurrentConnection -> fetchConnection()
            ModifyConnectionsContract.Event.SaveConnection -> saveConnection()
            ModifyConnectionsContract.Event.DeleteClearTextPasswords -> deleteClearTextPasswords()

            ModifyConnectionsContract.Event.OnDismissDialog -> {
                cancelSaving()
                updateUiState { copy(dialogType = ModifyConnectionDialogType.None) }
            }

            is ModifyConnectionsContract.Event.OnToggleAdvancedSettingsChanged -> updateUiState {
                copy(showAdvancedSettings = event.showAdvancedSettings)
            }

            is ModifyConnectionsContract.Event.OnPasswordFieldVisibilityChanged -> updateUiState {
                copy(passwordVisible = event.visible)
            }

            is ModifyConnectionsContract.Event.OnBasicPasswordFieldVisibilityChanged -> updateUiState {
                copy(basicAuthPasswordVisible = event.visible)
            }

            is ModifyConnectionsContract.Event.InputChanged -> changeInput(event)
        }
    }

    /** Keeps what was typed as it is, also while it is wrong. */
    private fun changeInput(event: ModifyConnectionsContract.Event.InputChanged) {
        cancelSaving()
        updateUiState { withChangedInput(event) }
    }

    private fun ModifyConnectionsContract.UiState.withChangedInput(
        event: ModifyConnectionsContract.Event.InputChanged
    ): ModifyConnectionsContract.UiState {
        val newInput = when (event) {
            is ModifyConnectionsContract.Event.OnNameChanged -> input.copy(name = event.name)
            is ModifyConnectionsContract.Event.OnHostChanged -> input.copy(host = event.host)
            is ModifyConnectionsContract.Event.OnPortChanged -> input.copy(port = event.port)
            is ModifyConnectionsContract.Event.OnProtocolChanged -> input.withProtocol(event.protocol)
            is ModifyConnectionsContract.Event.OnApiPathChanged -> input.copy(apiPath = event.apiPath)
            is ModifyConnectionsContract.Event.OnPasswordChanged -> input.copy(password = event.password)
            is ModifyConnectionsContract.Event.OnAuthUsernameChanged -> input.copy(authUsername = event.authUsername)
            is ModifyConnectionsContract.Event.OnAuthPasswordChanged -> input.copy(authPassword = event.authPassword)
            is ModifyConnectionsContract.Event.OnTrustAllCertsChanged -> input.copy(trustAllCerts = event.trustAllCerts)
        }
        return copy(
            input = newInput,
            isPasswordRefused = isPasswordRefused && newInput.password == input.password,
            dialogType = ModifyConnectionDialogType.None
        )
    }

    /** Saves exactly what is in the form now, after testing it. Another request while that runs is ignored. */
    private fun saveConnection() {
        val form = uiState.value
        val validation = form.input.validate(existingConnectionId ?: newConnectionId)
        if (form.isLoading || saving?.isActive == true || validation !is ConnectionInputValidation.Valid) return
        updateUiState {
            copy(
                dialogType = ModifyConnectionDialogType.LoadingDialog(
                    UiText.StringResource(R.string.connection_loading_dialog_testing_message)
                )
            )
        }
        saving = viewModelScope.launch {
            oneTestAtATime.withLock {
                saveConnectionUseCase(form.currentConnection, validation.connection, onSaved = ::close)
                    .onFailure(::showFailure)
            }
        }
    }

    /** What was typed stays. Only the saved connection is read again. */
    private fun deleteClearTextPasswords() {
        val id = existingConnectionId ?: return
        viewModelScope.launch {
            deleteClearTextPasswordsUseCase(id)
                .mapCatching { fetchConnectionByIdUseCase(id).getOrThrow() }
                .onSuccess { updateUiState { copy(currentConnection = it) } }
                .onFailure(::showFailure)
        }
    }

    private fun close() {
        updateUiState { copy(dialogType = ModifyConnectionDialogType.None) }
        viewModelScope.emitSideEffect(ModifyConnectionsContract.Effect.Navigation.Back)
    }

    private fun showFailure(error: Throwable) = updateUiState {
        copy(
            isPasswordRefused = error is PiHoleRequestException.SignInRefused,
            dialogType = ModifyConnectionDialogType.FailedToSaveConnection(
                message = UiText.StringResource(error.toConnectionFailureMessage()),
                canRetry = error !is PiHoleRequestException.ConnectionChanged
            )
        )
    }

    /** What was tested is not what the user wants any more, so its result must not be saved. */
    private fun cancelSaving() {
        saving?.cancel()
    }

    /** Only once. The screen asks again after it was rotated, and what was typed by then must stay. */
    private fun fetchConnection() {
        if (existingConnectionId == null || !uiState.value.isLoading) return
        viewModelScope.launch {
            fetchConnectionByIdUseCase(existingConnectionId)
                .onSuccess {
                    updateUiState { copy(currentConnection = it, input = ConnectionInput(it), isLoading = false) }
                }
                .onFailure {
                    updateUiState {
                        copy(
                            dialogType = ModifyConnectionDialogType.FailedToSaveConnection(
                                message = UiText.StringResource(R.string.connection_error_not_stored),
                                canRetry = false
                            )
                        )
                    }
                }
        }
    }
}
