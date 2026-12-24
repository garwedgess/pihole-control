package eu.wedgess.piholecontrol.domain.model

import io.ktor.http.URLProtocol
import java.util.UUID

/** Where a Pi-hole is and how to sign in to it. Its session is kept in the database only, see `ConnectionSessions`. */
data class ConnectionEntity(
    val id: UUID,
    val name: String,
    val protocol: URLProtocol,
    val host: String,
    val port: Int,
    val password: String,
    val apiPath: String,
    val authUsername: String,
    val authPassword: String,
    val authRealm: String,
    val trustAllCerts: Boolean,
    val isDeleted: Boolean,
    val isActive: Boolean
) {

    /** An IPv6 address needs brackets in a URL, or its last part would be read as the port. */
    val hostInUrl: String get() = if (':' in host) "[$host]" else host

    val hasAuthCredentials: Boolean get() = authUsername.isNotBlank() && authPassword.isNotBlank()

    /** Whether [other] is the same Pi-hole, reached and signed in to in the same way. Its name may differ. */
    fun hasSameAccessAs(other: ConnectionEntity): Boolean =
        this == other.copy(name = name, isDeleted = isDeleted, isActive = isActive)

    /** Leaves out the passwords, which the generated version would print. */
    override fun toString(): String = "ConnectionEntity(id=$id)"

    companion object {
        val default = ConnectionEntity(
            id = UUID.randomUUID(),
            name = "Default",
            protocol = URLProtocol.HTTP,
            host = "pi.hole",
            port = 80,
            password = "",
            apiPath = "/api",
            authUsername = "",
            authPassword = "",
            authRealm = "",
            trustAllCerts = false,
            isDeleted = false,
            isActive = true
        )
    }
}
