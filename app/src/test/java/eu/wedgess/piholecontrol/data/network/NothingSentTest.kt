package eu.wedgess.piholecontrol.data.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertWithMessage
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OutcomeUnknown
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.Unreachable
import eu.wedgess.piholecontrol.fakes.SingleClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.HttpMethod
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

/** A change that never left the phone, for instance because of the certificate, was not made. */
@RunWith(AndroidJUnit4::class)
class NothingSentTest {

    private val sessions = mockk<ConnectionSessions> {
        coEvery { currentSessionId(any()) } returns "synthetic-session"
    }

    private fun changeFailingWith(failure: IOException): Throwable? = runBlocking {
        val executor = PiHoleRequestExecutor(SingleClient(HttpClient(MockEngine { throw failure })), sessions)
        executor.execute<Unit>(ConnectionEntity.default, "dns/blocking") { method = HttpMethod.Post }
            .exceptionOrNull()
    }

    @Test
    fun `only a failure after sending leaves the outcome open`() {
        listOf(
            ConnectException(),
            UnknownHostException(),
            NoRouteToHostException(),
            SSLHandshakeException(""),
            SSLPeerUnverifiedException("")
        ).forEach {
            assertWithMessage(it.javaClass.simpleName)
                .that(changeFailingWith(it)).isInstanceOf(Unreachable::class.java)
        }
        assertWithMessage("broken off")
            .that(changeFailingWith(IOException())).isInstanceOf(OutcomeUnknown::class.java)
    }
}
