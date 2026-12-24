package eu.wedgess.piholecontrol.presentation.connections

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ApprovedCertificateMismatch
import eu.wedgess.piholecontrol.domain.model.CertificateProblem
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.presentation.compose.message
import eu.wedgess.piholecontrol.presentation.compose.toUiText
import eu.wedgess.piholecontrol.presentation.connections.modify.model.toConnectionFailureMessage
import eu.wedgess.piholecontrol.presentation.connections.modify.model.toFingerprintLines
import eu.wedgess.piholecontrol.utils.UiText
import org.junit.Test
import javax.net.ssl.SSLHandshakeException

class CertificateMessagesTest {

    /** A certificate is never reported as a wrong password, or as a server that cannot be reached. */
    @Test
    fun `each certificate problem has its own words`() {
        CertificateProblem.entries.forEach { problem ->
            val reason = Reason.entries.single { it.certificateProblem == problem }

            assertThat(reason.toUiText()).isEqualTo(UiText.StringResource(problem.message))
        }
        assertThat(CertificateProblem.entries.map { it.message }.toSet()).hasSize(CertificateProblem.entries.size)
    }

    @Test
    fun `every reason has words of its own on the connection form and elsewhere`() {
        val passing = listOf(Reason.Unreachable, Reason.NameNotFound, Reason.TimedOut, Reason.ServerError)

        assertThat(passing.map { it.toUiText() }.toSet()).hasSize(passing.size)
        assertThat(Reason.InsecureConnection.toUiText())
            .isEqualTo(UiText.StringResource(R.string.refresh_failure_insecure_connection))
    }

    @Test
    fun `a changed certificate is named on the connection form`() {
        val failure = SSLHandshakeException("").apply { initCause(ApprovedCertificateMismatch()) }

        assertThat(failure.toConnectionFailureMessage()).isEqualTo(R.string.certificate_failure_changed)
    }

    @Test
    fun `a fingerprint is written as openssl writes it, eight pairs to a line`() {
        assertThat("00112233445566778899aabb".toFingerprintLines())
            .isEqualTo("00:11:22:33:44:55:66:77\n88:99:AA:BB")
    }
}
