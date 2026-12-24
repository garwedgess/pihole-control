package eu.wedgess.piholecontrol.presentation.connections.modify.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionInput
import eu.wedgess.piholecontrol.domain.model.ConnectionInputValidation
import eu.wedgess.piholecontrol.domain.usecases.auth.GenerateSessionIdUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.AddConnectionUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchConnectionByIdUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.UpdateConnectionUseCase
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import eu.wedgess.piholecontrol.presentation.base.UiStateViewModel
import eu.wedgess.piholecontrol.presentation.base.UiStateViewModelImpl
import eu.wedgess.piholecontrol.presentation.connections.modify.ModifyConnectionsContract
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType
import eu.wedgess.piholecontrol.presentation.navigation.Screens
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ModifyConnectionViewModel @Inject constructor(
    private val fetchConnectionByIdUseCase: FetchConnectionByIdUseCase,
    private val addConnectionUseCase: AddConnectionUseCase,
    private val updateConnectionUseCase: UpdateConnectionUseCase,
    private val generateSessionIdUseCase: GenerateSessionIdUseCase,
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

    init {
        updateUiState { copy(isLoading = existingConnectionId != null) }
    }

    override fun onEvent(event: ModifyConnectionsContract.Event) {
        when (event) {
            ModifyConnectionsContract.Event.FetchCurrentConnection -> fetchConnection()
            ModifyConnectionsContract.Event.SaveConnection -> saveConnection()

            ModifyConnectionsContract.Event.OnDismissDialog -> updateUiState {
                copy(dialogType = ModifyConnectionDialogType.None)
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
    private fun changeInput(event: ModifyConnectionsContract.Event.InputChanged) = updateUiState {
        val newInput = when (event) {
            is ModifyConnectionsContract.Event.OnNameChanged -> input.copy(name = event.name)
            is ModifyConnectionsContract.Event.OnHostChanged -> input.copy(host = event.host)
            is ModifyConnectionsContract.Event.OnPortChanged -> input.copy(port = event.port)
            is ModifyConnectionsContract.Event.OnProtocolChanged -> input.withProtocol(event.protocol)
            is ModifyConnectionsContract.Event.OnApiPathChanged -> input.copy(apiPath = event.apiPath)
            is ModifyConnectionsContract.Event.OnPasswordChanged -> input.copy(password = event.password)
            is ModifyConnectionsContract.Event.OnAuthUsernameChanged -> input.copy(authUsername = event.authUsername)
            is ModifyConnectionsContract.Event.OnAuthPasswordChanged -> input.copy(authPassword = event.authPassword)
            is ModifyConnectionsContract.Event.OnAuthRealmChanged -> input.copy(authRealm = event.authRealm)
            is ModifyConnectionsContract.Event.OnTrustAllCertsChanged -> input.copy(trustAllCerts = event.trustAllCerts)
        }
        copy(input = newInput, isPasswordRefused = isPasswordRefused && newInput.password == input.password)
    }

    private fun saveConnection() {
        if (!uiState.value.canSave) return
        val validation = uiState.value.input.validate(existingConnectionId ?: UUID.randomUUID())
        val connection = (validation as? ConnectionInputValidation.Valid)?.connection ?: return
        viewModelScope.launch {
            if (existingConnectionId != null) {
                updateUiState {
                    copy(
                        dialogType = ModifyConnectionDialogType.LoadingDialog(
                            UiText.StringResource(
                                R.string.connection_loading_dialog_updating_message
                            )
                        )
                    )
                }
                updateConnection(connection)
            } else {
                generateSessionAndInsert(connection)
            }
        }
    }

    private fun generateSessionAndInsert(newConnection: ConnectionEntity) {
        updateUiState {
            copy(
                dialogType = ModifyConnectionDialogType.LoadingDialog(
                    UiText.StringResource(
                        R.string.connection_loading_dialog_validating_password_message
                    )
                )
            )
        }
        viewModelScope.launch {
            generateSessionIdUseCase.invoke(newConnection)
                .onSuccess { response ->
                    insertConnection(newConnection, sessionId = response.sid)
                }
                .onFailure {
                    val errorMessage = it.message ?: "unknown error"
                    updateUiState {
                        copy(
                            dialogType = ModifyConnectionDialogType.FailedToSaveConnection(
                                UiText.StringResourceWithArgs(
                                    R.string.connection_dialog_message_saving_failed,
                                    errorMessage
                                )
                            ),
                            isPasswordRefused = errorMessage.contains("password incorrect")
                        )
                    }
                }
        }
    }

    private suspend fun insertConnection(connectionEntity: ConnectionEntity, sessionId: String) {
        updateUiState {
            copy(
                dialogType = ModifyConnectionDialogType.LoadingDialog(
                    UiText.StringResource(
                        R.string.connection_loading_dialog_saving_message
                    )
                )
            )
        }
        addConnectionUseCase(connectionEntity, sessionId)
            .onFailure {
                updateUiState {
                    copy(
                        dialogType = ModifyConnectionDialogType.FailedToSaveConnection(
                            UiText.StringResourceWithArgs(
                                R.string.connection_dialog_message_saving_failed,
                                it.message ?: "unknown error"
                            )
                        )
                    )
                }
            }
            .onSuccess {
                updateUiState {
                    copy(dialogType = ModifyConnectionDialogType.None)
                }
                navigateTo(ModifyConnectionsContract.Effect.Navigation.Back)
            }
    }

    private suspend fun updateConnection(connectionEntity: ConnectionEntity) {
        updateConnectionUseCase(connectionEntity)
            .onSuccess {
                updateUiState {
                    copy(dialogType = ModifyConnectionDialogType.None)
                }
                navigateTo(ModifyConnectionsContract.Effect.Navigation.Back)
            }
            .onFailure {
                updateUiState {
                    copy(
                        dialogType = ModifyConnectionDialogType.FailedToSaveConnection(
                            UiText.StringResourceWithArgs(
                                R.string.connection_dialog_message_update_failed,
                                it.message ?: "unknown error"
                            )
                        )
                    )
                }
            }
    }

    private fun navigateTo(destination: ModifyConnectionsContract.Effect.Navigation) {
        viewModelScope.emitSideEffect(destination)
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
                                UiText.StringResource(R.string.connection_error_not_stored)
                            )
                        )
                    }
                }
        }
    }
}
