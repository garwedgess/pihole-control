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
    val certificateTrust: CertificateTrust,
    /** Set on a connection that used to accept any certificate, until its certificate has been looked at. */
    val needsCertificateReview: Boolean = false,
    val isDeleted: Boolean,
    val isActive: Boolean,
    /** Set on a saved connection whose passwords cannot be used. They are then empty here. */
    val credentialProblem: CredentialProblem? = null
) {

    /** An IPv6 address needs brackets in a URL, or its last part would be read as the port. */
    val hostInUrl: String get() = if (':' in host) "[$host]" else host

    val hasAuthCredentials: Boolean get() = authUsername.isNotBlank() && authPassword.isNotBlank()

    /** This connection without everything that does not affect how the Pi-hole is reached. */
    fun accessDetailsOnly() = copy(name = "", isDeleted = false, isActive = false, needsCertificateReview = false)

    /** Whether [other] is the same Pi-hole, reached and signed in to in the same way. Its name may differ. */
    fun hasSameAccessAs(other: ConnectionEntity): Boolean =
        accessDetailsOnly() == other.accessDetailsOnly()

    /**
     * Whether this is [original] with nothing changed but its name and less trust in certificates: back to what Android
     * confirms by itself.
     */
    fun onlyWithdrawsTrustFrom(original: ConnectionEntity): Boolean =
        certificateTrust == CertificateTrust.Standard &&
            original.certificateTrust != CertificateTrust.Standard &&
            hasSameAccessAs(original.copy(certificateTrust = CertificateTrust.Standard))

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
            certificateTrust = CertificateTrust.Standard,
            isDeleted = false,
            isActive = true
        )
    }
}
