package eu.wedgess.piholecontrol.presentation.connections.modify

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionInput
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem
import eu.wedgess.piholecontrol.domain.model.ConnectionInputValidation
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType
import io.ktor.http.URLProtocol
import java.util.UUID

interface ModifyConnectionsContract {

    data class UiState(
        val currentConnection: ConnectionEntity?,
        val input: ConnectionInput,
        /** Until the saved connection is read, there is nothing to edit yet. */
        val isLoading: Boolean,
        val dialogType: ModifyConnectionDialogType,
        val showAdvancedSettings: Boolean,
        val passwordVisible: Boolean,
        val basicAuthPasswordVisible: Boolean,
        /** What the Pi-hole answered to the password that is in [input]. */
        val isPasswordRefused: Boolean,
        /** A typed password was lost with the process, and has to be typed again. */
        val isPasswordNotKept: Boolean = false
    ) {
        /** What the form started with: the saved connection, or the defaults. */
        val savedInput: ConnectionInput get() = ConnectionInput(currentConnection ?: ConnectionEntity.default)

        val problems: Set<ConnectionInputProblem> =
            (input.validate(UUID.randomUUID()) as? ConnectionInputValidation.Invalid)?.problems.orEmpty()

        /** A certificate can be read once the form says where. */
        val canInspectCertificate: Boolean = !isLoading && input.protocol == URLProtocol.HTTPS &&
            problems.none { it != ConnectionInputProblem.NameBlank && it != ConnectionInputProblem.ApiPathInvalid }

        val canSave: Boolean = !isLoading && problems.isEmpty() && dialogType == ModifyConnectionDialogType.None

        fun problemIn(vararg candidates: ConnectionInputProblem) = candidates.firstOrNull { it in problems }

        companion object {
            fun initial(connection: ConnectionEntity = ConnectionEntity.default) = UiState(
                currentConnection = null,
                input = ConnectionInput(connection),
                isLoading = false,
                dialogType = ModifyConnectionDialogType.None,
                showAdvancedSettings = false,
                passwordVisible = false,
                basicAuthPasswordVisible = false,
                isPasswordRefused = false
            )
        }
    }

    sealed interface Effect {
        sealed interface Navigation : Effect {
            data object Back : Navigation
        }
    }

    sealed interface Event {
        /** What is to be saved changes, not only how the form looks. */
        sealed interface InputChanged : Event

        data object FetchCurrentConnection : Event
        data class OnNameChanged(val name: String) : InputChanged
        data class OnHostChanged(val host: String) : InputChanged
        data class OnPortChanged(val port: String) : InputChanged
        data class OnProtocolChanged(val protocol: URLProtocol) : InputChanged
        data class OnApiPathChanged(val apiPath: String) : InputChanged
        data class OnPasswordChanged(val password: String) : InputChanged
        data class OnPasswordFieldVisibilityChanged(val visible: Boolean) : Event
        data class OnBasicPasswordFieldVisibilityChanged(val visible: Boolean) : Event
        data class OnAuthUsernameChanged(val authUsername: String) : InputChanged
        data class OnAuthPasswordChanged(val authPassword: String) : InputChanged
        data class OnTrustUserAuthoritiesChanged(val trustUserAuthorities: Boolean) : InputChanged
        data class OnCertificateApproved(val fingerprint: String) : InputChanged
        data object OnCertificateForgotten : InputChanged

        /** Reads the certificate at the address in the form, without sending anything. */
        data object InspectCertificate : Event
        data class OnToggleAdvancedSettingsChanged(val showAdvancedSettings: Boolean) : Event
        data object OnDismissDialog : Event
        data object SaveConnection : Event

        /** Asks first: what is deleted cannot be brought back. */
        data object DeleteClearTextPasswords : Event
        data object DeleteClearTextPasswordsConfirmed : Event
    }
}
