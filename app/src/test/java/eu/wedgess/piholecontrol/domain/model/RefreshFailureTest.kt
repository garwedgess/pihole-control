package eu.wedgess.piholecontrol.domain.model

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.model.responses.ApiErrorResponse
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CredentialsUnavailable
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.SignInRefused
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.UnexpectedAnswer
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.Unreachable
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import io.mockk.mockk
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import kotlin.time.Duration.Companion.seconds

class RefreshFailureTest {

    @Test
    fun `problems with the connection are told apart by their cause`() {
        val reasons = mapOf(
            Unreachable(ConnectException()) to Reason.Unreachable,
            Unreachable(IOException()) to Reason.Unreachable,
            Unreachable(UnknownHostException()) to Reason.NameNotFound,
            Unreachable(SocketTimeoutException()) to Reason.TimedOut,
            Unreachable(IOException(SocketTimeoutException())) to Reason.TimedOut,
            Unreachable(SSLHandshakeException("")) to Reason.InsecureConnection,
            SignInRefused("") to Reason.SignInRefused,
            UnexpectedAnswer("") to Reason.UnreadableAnswer,
            IllegalStateException() to Reason.Unknown
        )

        reasons.forEach { (error, reason) -> assertThat(error.toRefreshFailure().reason).isEqualTo(reason) }
    }

    @Test
    fun `every status of an answer has a reason, also when the Pi-hole explains it`() {
        val reasons = mapOf(
            400 to Reason.UnreadableAnswer,
            401 to Reason.AuthenticationRequired,
            403 to Reason.AccessDenied,
            404 to Reason.NotSupported,
            405 to Reason.NotSupported,
            407 to Reason.AuthenticationRequired,
            408 to Reason.TimedOut,
            410 to Reason.NotSupported,
            429 to Reason.RateLimited,
            500 to Reason.ServerError,
            501 to Reason.NotSupported,
            502 to Reason.ServerError,
            503 to Reason.ServerError,
            504 to Reason.TimedOut,
            599 to Reason.ServerError
        )

        reasons.forEach { (status, reason) ->
            val explained =
                ApiErrorThrowable(mockk<ApiErrorResponse>(relaxed = true), httpStatus = status, retryAfter = 7.seconds)
            val unexplained = UnexpectedAnswer("", httpStatus = status, retryAfter = 7.seconds)

            listOf(explained, unexplained).forEach {
                assertThat(it.toRefreshFailure()).isEqualTo(RefreshFailure(reason, retryAfter = 7.seconds))
            }
        }
    }

    @Test
    fun `an error that is its own cause does not hang`() {
        val first = IOException()
        val second = IOException(first)
        first.initCause(second)

        assertThat(first.toRefreshFailure().reason).isEqualTo(Reason.Unknown)
    }

    @Test
    fun `a password that cannot be read waits for the user, unless the key store may work later`() {
        fun reasonFor(problem: CredentialProblem) = CredentialsUnavailable(problem).toRefreshFailure().reason

        assertThat(reasonFor(CredentialProblem.NotYetSecured)).isEqualTo(Reason.CredentialsUnavailable)
        assertThat(reasonFor(CredentialProblem.Unreadable)).isEqualTo(Reason.CredentialsUnavailable)
        assertThat(reasonFor(CredentialProblem.TemporarilyUnavailable)).isEqualTo(Reason.Unknown)
    }
}
