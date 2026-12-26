package eu.wedgess.piholecontrol.domain.model

import com.google.common.truth.Truth.assertThat
import io.ktor.http.URLProtocol
import org.junit.Test
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import java.util.Date
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

class CertificateTrustInputTest {

    private val input = ConnectionInput(
        ConnectionEntity.default.copy(protocol = URLProtocol.HTTPS, host = "pihole.lan", port = 8443)
    )
    private val approved = input.withApproved("synthetic-fingerprint")

    private fun savedTrust(input: ConnectionInput) =
        (input.validate(ConnectionEntity.default.id) as ConnectionInputValidation.Valid).connection.certificateTrust

    @Test
    fun `an approval is saved for the address it was given for`() {
        assertThat(savedTrust(approved)).isEqualTo(CertificateTrust.Approved("synthetic-fingerprint"))
        assertThat(savedTrust(approved.copy(host = "PiHole.LAN", name = "Attic", apiPath = "/other")))
            .isEqualTo(CertificateTrust.Approved("synthetic-fingerprint"))
    }

    @Test
    fun `an approval does not follow to another address or to HTTP`() {
        listOf(
            approved.copy(host = "other.lan"),
            approved.copy(port = "443"),
            approved.copy(protocol = URLProtocol.HTTP)
        ).forEach {
            assertThat(savedTrust(it)).isEqualTo(CertificateTrust.Standard)
            assertThat(it.approvedFingerprint).isNull()
        }
    }

    @Test
    fun `installed authorities are asked only when chosen, and only over HTTPS`() {
        val chosen = input.copy(trustUserAuthorities = true)

        assertThat(savedTrust(input)).isEqualTo(CertificateTrust.Standard)
        assertThat(savedTrust(chosen)).isEqualTo(CertificateTrust.UserAuthorities)
        assertThat(savedTrust(chosen.copy(protocol = URLProtocol.HTTP))).isEqualTo(CertificateTrust.Standard)
    }

    @Test
    fun `the form of a saved connection keeps its trust`() {
        listOf(
            CertificateTrust.Standard,
            CertificateTrust.UserAuthorities,
            CertificateTrust.Approved("synthetic-fingerprint")
        ).forEach {
            val saved = ConnectionEntity.default.copy(protocol = URLProtocol.HTTPS, certificateTrust = it)

            assertThat(savedTrust(ConnectionInput(saved))).isEqualTo(it)
        }
    }

    @Test
    fun `a failure is told apart by what is wrong with the certificate`() {
        fun handshake(cause: Throwable) = SSLHandshakeException("").apply { initCause(cause) }

        mapOf(
            handshake(ApprovedCertificateMismatch()) to CertificateProblem.Changed,
            handshake(CertificateException(CertificateExpiredException())) to CertificateProblem.Expired,
            handshake(CertificateNotYetValidException()) to CertificateProblem.NotYetValid,
            handshake(CertificateException(CertPathValidatorException())) to CertificateProblem.UntrustedIssuer,
            SSLPeerUnverifiedException("") to CertificateProblem.WrongName,
            PiHoleRequestException.CertificateReviewRequired(handshake(CertificateException())) to
                CertificateProblem.ReviewRequired,
            java.io.IOException() to null
        ).forEach { (failure, problem) ->
            assertThat(failure.toCertificateProblem()).isEqualTo(problem)
            assertThat(failure.toRefreshFailure().reason.certificateProblem).isEqualTo(problem)
        }
    }

    @Test
    fun `an approval cannot make a certificate valid at another time`() {
        val details = CertificateDetails("", "", "", Date(0), Date(0), emptyList())

        (CertificateProblem.entries + null).forEach { problem ->
            val isAboutTime = problem == CertificateProblem.Expired || problem == CertificateProblem.NotYetValid
            assertThat(CertificateInspection(details, problem).canBeApproved).isEqualTo(!isAboutTime)
        }
    }

    @Test
    fun `addresses of a local network are told from others`() {
        listOf(
            "pi.hole", "pi.hole.lan", "pihole", "raspberrypi.local", "router.home.arpa.", "a.internal",
            "10.0.0.2", "172.16.0.1", "172.31.255.1", "192.168.1.2", "127.0.0.1", "169.254.1.1",
            "::1", "fd00::2", "fe80::1"
        ).forEach { assertThat(isLocalNetworkAddress(it)).isTrue() }

        listOf(
            "example.com",
            "pihole.lan.example.com",
            "172.32.0.1",
            "8.8.8.8",
            "192.169.0.1",
            "2001:db8::1",
            "10.0.0.2.example.com",
            ""
        ).forEach { assertThat(isLocalNetworkAddress(it)).isFalse() }
    }
}
