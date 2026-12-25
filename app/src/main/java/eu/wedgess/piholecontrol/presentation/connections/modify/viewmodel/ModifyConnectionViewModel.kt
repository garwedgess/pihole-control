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
import eu.wedgess.piholecontrol.domain.model.toCertificateProblem
import eu.wedgess.piholecontrol.domain.usecases.connections.DeleteClearTextPasswordsUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchConnectionByIdUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.InspectCertificateUseCase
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
import io.ktor.http.URLProtocol
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ModifyConnectionViewModel @Inject constructor(
    private val fetchConnectionByIdUseCase: FetchConnectionByIdUseCase,
    private val saveConnectionUseCase: SaveConnectionUseCase,
    private val deleteClearTextPasswordsUseCase: DeleteClearTextPasswordsUseCase,
    private val inspectCertificateUseCase: InspectCertificateUseCase,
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
    private val draft = ConnectionDraft(savedStateHandle)
    private var saving: Job? = null
    private var inspecting: Job? = null

    /** A cancelled test goes on until its sign-in is answered. The next one waits, so that only one runs at a time. */
    private val oneTestAtATime = Mutex()

    init {
        updateUiState { copy(isLoading = existingConnectionId != null) }
        if (existingConnectionId == null) updateUiState { withDraft() }
    }

    override fun onEvent(event: ModifyConnectionsContract.Event) {
        when (event) {
            ModifyConnectionsContract.Event.FetchCurrentConnection -> fetchConnection()
            ModifyConnectionsContract.Event.SaveConnection -> saveConnection()
            ModifyConnectionsContract.Event.DeleteClearTextPasswords -> updateUiState {
                copy(dialogType = ModifyConnectionDialogType.ConfirmDeleteClearTextPasswords)
            }
            ModifyConnectionsContract.Event.DeleteClearTextPasswordsConfirmed -> deleteClearTextPasswords()
            ModifyConnectionsContract.Event.InspectCertificate -> inspectCertificate()

            ModifyConnectionsContract.Event.OnDismissDialog -> {
                cancelRunningChecks()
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
        cancelRunningChecks()
        updateUiState { withChangedInput(event) }
        draft.save(uiState.value.input, saved = uiState.value.savedInput)
    }

    /** What had been typed before Android ended the process, over what the form starts with. */
    private fun ModifyConnectionsContract.UiState.withDraft(): ModifyConnectionsContract.UiState {
        val restored = draft.restoreOnto(input) ?: return this
        return copy(input = restored.input, isPasswordNotKept = restored.isPasswordNeeded)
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
            is ModifyConnectionsContract.Event.OnTrustUserAuthoritiesChanged ->
                input.copy(trustUserAuthorities = event.trustUserAuthorities)
            is ModifyConnectionsContract.Event.OnCertificateApproved -> input.withApproved(event.fingerprint)
            ModifyConnectionsContract.Event.OnCertificateForgotten -> input.copy(approval = null)
        }
        return copy(
            input = newInput,
            isPasswordRefused = isPasswordRefused && newInput.password == input.password,
            isPasswordNotKept = isPasswordNotKept && !event.typesAPassword,
            dialogType = ModifyConnectionDialogType.None
        )
    }

    private val ModifyConnectionsContract.Event.typesAPassword: Boolean
        get() = this is ModifyConnectionsContract.Event.OnPasswordChanged ||
            this is ModifyConnectionsContract.Event.OnAuthPasswordChanged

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

    /** Only reads. Whether the certificate is accepted is decided by the user, and tested again when saving. */
    private fun inspectCertificate() {
        val form = uiState.value
        if (!form.canInspectCertificate) return
        // Name and path do not change who is at the other end, so what is still missing there does not matter.
        val address = form.input.copy(name = "-", apiPath = "")
        val connection = (address.validate(newConnectionId) as? ConnectionInputValidation.Valid)?.connection
            ?: return
        cancelRunningChecks()
        updateUiState {
            copy(
                dialogType = ModifyConnectionDialogType.LoadingDialog(
                    UiText.StringResource(R.string.certificate_loading_message)
                )
            )
        }
        inspecting = viewModelScope.launch {
            inspectCertificateUseCase(connection.host, connection.port)
                .onSuccess { inspection ->
                    updateUiState {
                        copy(
                            dialogType = ModifyConnectionDialogType.CertificateReview(
                                address = "${connection.hostInUrl}:${connection.port}",
                                inspection = inspection,
                                approvedBefore = input.approvedFingerprint
                                    ?.takeIf { it != inspection.certificate.fingerprint }
                            )
                        )
                    }
                }
                .onFailure(::showFailure)
        }
    }

    /** What was typed stays. Only the saved connection is read again. */
    private fun deleteClearTextPasswords() {
        val id = existingConnectionId ?: return
        updateUiState { copy(dialogType = ModifyConnectionDialogType.None) }
        viewModelScope.launch {
            deleteClearTextPasswordsUseCase(id)
                .mapCatching { fetchConnectionByIdUseCase(id).getOrThrow() }
                .onSuccess { updateUiState { copy(currentConnection = it) } }
                .onFailure {
                    Timber.e(it, "Failed to delete old passwords")
                    updateUiState { copy(dialogType = ModifyConnectionDialogType.FailedToDeleteClearTextPasswords) }
                }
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
                canRetry = error !is PiHoleRequestException.ConnectionChanged,
                offersCertificate = input.protocol == URLProtocol.HTTPS && error.toCertificateProblem() != null
            )
        )
    }

    /** What was tested or read is not what the user wants any more, so its result must not be used. */
    private fun cancelRunningChecks() {
        saving?.cancel()
        inspecting?.cancel()
    }

    /** Only once. The screen asks again after it was rotated, and what was typed by then must stay. */
    private fun fetchConnection() {
        if (existingConnectionId == null || !uiState.value.isLoading) return
        viewModelScope.launch {
            fetchConnectionByIdUseCase(existingConnectionId)
                .onSuccess {
                    updateUiState {
                        copy(currentConnection = it, input = ConnectionInput(it), isLoading = false).withDraft()
                    }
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
