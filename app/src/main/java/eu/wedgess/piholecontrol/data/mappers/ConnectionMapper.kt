package eu.wedgess.piholecontrol.data.mappers

import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.db.hasClearText
import eu.wedgess.piholecontrol.data.security.SecretCipher
import eu.wedgess.piholecontrol.data.security.SecretException
import eu.wedgess.piholecontrol.data.security.SecretField
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.CredentialProblem
import io.ktor.http.URLProtocol

/** Clear text that an earlier version left is never used. It only says that the connection is not secured yet. */
fun Connection.toEntity(cipher: SecretCipher): ConnectionEntity {
    var password = ""
    var authPassword = ""
    val problem = if (hasClearText) {
        CredentialProblem.NotYetSecured
    } else {
        try {
            password = cipher.decrypt(EncryptedPassword, Id, SecretField.Password)
            authPassword = cipher.decrypt(EncryptedAuthPassword, Id, SecretField.ProxyPassword)
            null
        } catch (failure: SecretException) {
            password = ""
            failure.failure.problem
        }
    }
    return ConnectionEntity(
        id = Id,
        name = Name,
        protocol = Protocol,
        host = Host,
        port = Port,
        password = password,
        apiPath = ApiPath,
        authUsername = AuthUserName,
        authPassword = authPassword,
        certificateTrust = certificateTrust(),
        needsCertificateReview = TrustAllCerts && Protocol == URLProtocol.HTTPS,
        isDeleted = IsDeleted,
        isActive = Active,
        credentialProblem = problem
    )
}

private const val USER_AUTHORITIES_POLICY = 1L
private const val APPROVED_CERTIFICATE_POLICY = 2L

/** A policy that is not known means normal checking, which accepts the least. */
private fun Connection.certificateTrust(): CertificateTrust = when (CertificatePolicy) {
    USER_AUTHORITIES_POLICY -> CertificateTrust.UserAuthorities
    // Without a fingerprint nothing matches, rather than falling back to another policy.
    APPROVED_CERTIFICATE_POLICY -> CertificateTrust.Approved(CertificateFingerprint.orEmpty())
    else -> CertificateTrust.Standard
}

val CertificateTrust.storedPolicy: Long
    get() = when (this) {
        CertificateTrust.Standard -> 0L
        CertificateTrust.UserAuthorities -> USER_AUTHORITIES_POLICY
        is CertificateTrust.Approved -> APPROVED_CERTIFICATE_POLICY
    }

val CertificateTrust.storedFingerprint: String? get() = (this as? CertificateTrust.Approved)?.fingerprint
