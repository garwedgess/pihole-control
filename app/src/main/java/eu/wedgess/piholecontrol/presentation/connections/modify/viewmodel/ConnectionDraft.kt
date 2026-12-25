package eu.wedgess.piholecontrol.presentation.connections.modify.viewmodel

import androidx.lifecycle.SavedStateHandle
import eu.wedgess.piholecontrol.domain.model.CertificateApproval
import eu.wedgess.piholecontrol.domain.model.ConnectionInput
import io.ktor.http.URLProtocol

/**
 * What was typed into the connection form, kept for when Android ends the process.
 *
 * Passwords are never written. After such a restart a password field holds the saved one only if it had not
 * been edited and the address is still the saved one, and is empty otherwise: the old password must not be
 * sent to another server, or silently take the place of a new one.
 */
class ConnectionDraft(private val state: SavedStateHandle) {

    data class Restored(val input: ConnectionInput, val isPasswordNeeded: Boolean)

    fun save(input: ConnectionInput, saved: ConnectionInput) {
        state[NAME] = input.name
        state[PROTOCOL] = input.protocol.name
        state[HOST] = input.host
        state[PORT] = input.port
        state[API_PATH] = input.apiPath
        state[USERNAME] = input.authUsername
        state[USER_AUTHORITIES] = input.trustUserAuthorities
        state[FINGERPRINT] = input.approval?.fingerprint
        state[APPROVED_HOST] = input.approval?.host
        state[APPROVED_PORT] = input.approval?.port
        state[PASSWORD_EDITED] = input.password != saved.password
        state[AUTH_PASSWORD_EDITED] = input.authPassword != saved.authPassword
    }

    /** Null if nothing was typed. [saved] is what the form starts with. */
    fun restoreOnto(saved: ConnectionInput): Restored? {
        val name = state.get<String>(NAME) ?: return null
        val restored = saved.copy(
            name = name,
            protocol = URLProtocol.createOrDefault(text(PROTOCOL).lowercase()),
            host = text(HOST),
            port = text(PORT),
            apiPath = text(API_PATH),
            authUsername = text(USERNAME),
            trustUserAuthorities = state[USER_AUTHORITIES] ?: false,
            approval = state.get<String>(FINGERPRINT)?.let {
                CertificateApproval(it, host = text(APPROVED_HOST), port = text(APPROVED_PORT))
            }
        )
        return withPasswords(restored, saved)
    }

    private fun withPasswords(restored: ConnectionInput, saved: ConnectionInput): Restored {
        val isElsewhere = restored.protocol != saved.protocol || restored.host != saved.host ||
            restored.port != saved.port
        val password = Password(saved.password, isEdited = state[PASSWORD_EDITED] ?: false, isElsewhere)
        val authPassword = Password(saved.authPassword, isEdited = state[AUTH_PASSWORD_EDITED] ?: false, isElsewhere)
        return Restored(
            input = restored.copy(password = password.restored, authPassword = authPassword.restored),
            isPasswordNeeded = password.isLost || authPassword.isLost
        )
    }

    private class Password(saved: String, isEdited: Boolean, isElsewhere: Boolean) {
        private val isDropped = isEdited || isElsewhere
        val restored = if (isDropped) "" else saved

        /** There was something in the field, and it is empty now. */
        val isLost = isEdited || isDropped && saved.isNotEmpty()
    }

    private fun text(key: String): String = state[key] ?: ""

    private companion object {
        const val NAME = "draft.name"
        const val PROTOCOL = "draft.protocol"
        const val HOST = "draft.host"
        const val PORT = "draft.port"
        const val API_PATH = "draft.apiPath"
        const val USERNAME = "draft.authUsername"
        const val USER_AUTHORITIES = "draft.trustUserAuthorities"
        const val FINGERPRINT = "draft.fingerprint"
        const val APPROVED_HOST = "draft.approvedHost"
        const val APPROVED_PORT = "draft.approvedPort"
        const val PASSWORD_EDITED = "draft.passwordEdited"
        const val AUTH_PASSWORD_EDITED = "draft.authPasswordEdited"
    }
}
