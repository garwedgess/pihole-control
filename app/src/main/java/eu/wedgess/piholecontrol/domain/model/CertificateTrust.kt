package eu.wedgess.piholecontrol.domain.model

import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import java.util.Date
import javax.net.ssl.SSLPeerUnverifiedException

/** Which certificates a connection accepts over HTTPS. There is no choice that accepts every certificate. */
sealed interface CertificateTrust {

    /** What Android confirms with the authorities that came with it. */
    data object Standard : CertificateTrust

    /** As [Standard], and also what an authority confirms that was installed on this phone. */
    data object UserAuthorities : CertificateTrust

    /**
     * Exactly one certificate, for the address that the connection has, whatever Android thinks of it.
     *
     * @property fingerprint the SHA-256 of the whole certificate, as lower-case hex.
     */
    data class Approved(val fingerprint: String) : CertificateTrust
}

/** Why a secure connection was not made. Nothing of the connection was sent. */
enum class CertificateProblem {
    /** The connection used to accept any certificate, and what the server shows is not confirmed by Android. */
    ReviewRequired,

    /** The server shows another certificate than the approved one. */
    Changed,
    Expired,
    NotYetValid,
    UntrustedIssuer,
    WrongName
}

/** What a certificate says about itself, for the user to compare. */
data class CertificateDetails(
    val fingerprint: String,
    val subject: String,
    val issuer: String,
    val validFrom: Date,
    val validUntil: Date,
    val names: List<String>
)

/**
 * The certificate that a server showed just now.
 *
 * @property problem why Android does not accept it for this address, or null when it does.
 */
data class CertificateInspection(val certificate: CertificateDetails, val problem: CertificateProblem?) {

    /** An approval does not make a certificate valid at another time. */
    val canBeApproved: Boolean
        get() = problem != CertificateProblem.Expired && problem != CertificateProblem.NotYetValid
}

/** The server showed another certificate than the one that was approved for this connection. */
class ApprovedCertificateMismatch : CertificateException("The certificate is not the approved one")

private const val MAX_CAUSES = 10

/** What is wrong with the certificate, or null when the failure is not about it. */
fun Throwable.toCertificateProblem(): CertificateProblem? {
    val causes = generateSequence(this) { it.cause }.take(MAX_CAUSES).toList()
    return when {
        causes.any { it is PiHoleRequestException.CertificateReviewRequired } -> CertificateProblem.ReviewRequired
        causes.any { it is ApprovedCertificateMismatch } -> CertificateProblem.Changed
        causes.any { it is CertificateExpiredException } -> CertificateProblem.Expired
        causes.any { it is CertificateNotYetValidException } -> CertificateProblem.NotYetValid
        causes.any { it is SSLPeerUnverifiedException } -> CertificateProblem.WrongName
        causes.any { it is CertificateException || it is CertPathValidatorException } ->
            CertificateProblem.UntrustedIssuer
        else -> null
    }
}
