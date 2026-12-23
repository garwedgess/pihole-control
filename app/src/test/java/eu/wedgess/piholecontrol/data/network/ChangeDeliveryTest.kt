package eu.wedgess.piholecontrol.data.network

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.AuthApiServiceImpl
import eu.wedgess.piholecontrol.data.api.StatusApiServiceImpl
import eu.wedgess.piholecontrol.data.api.requestExecutor
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes

/** PHC-069, PHC-072, PHC-073. A change arrives once, and only a usable session counts as signed in. */
@RunWith(AndroidJUnit4::class)
class ChangeDeliveryTest {

    private val piHole = FakePiHole("living-room")
    private val connection = piHole.connection()
    private val httpClient = NetworkModule.provideHttpClient(
        NetworkModule.provideOkHttpClient(),
        ApplicationProvider.getApplicationContext<Application>()
    )
    private val statusApi = StatusApiServiceImpl(requestExecutor(httpClient, httpClient))

    @Before
    fun setUp() = piHole.acceptSession("session-id")

    @After
    fun tearDown() {
        httpClient.close()
        piHole.close()
    }

    @Test
    fun `a change is made after the Pi-hole closed the idle connection`() = runBlocking {
        piHole.answerSignedIn = { request ->
            MockResponse.Builder().body(STATUS).addHeader("Content-Type", "application/json")
                .onResponseEnd(SocketEffect.CloseSocket()).build()
                .takeIf { request.method == "GET" }
        }
        statusApi.fetchStatus(connection).getOrThrow()
        Thread.sleep(TIME_TO_CLOSE_MILLIS)

        val disabling = statusApi.disableAdBlocking(connection, 5.minutes)

        assertThat(disabling.isSuccess).isTrue()
        assertThat(piHole.changes).containsExactly("POST /api/dns/blocking")
        Unit
    }

    @Test
    fun `a change is not repeated because a proxy asks for it`() = runBlocking {
        piHole.answerInstead = { MockResponse.Builder().code(503).addHeader("Retry-After", "0").build() }

        val disabling = statusApi.disableAdBlocking(connection, 5.minutes)

        assertThat(disabling.isFailure).isTrue()
        assertThat(piHole.requests).hasSize(1)
        Unit
    }

    @Test
    fun `an answer without a usable session is not a sign-in`() = runBlocking {
        val authApi = AuthApiServiceImpl(httpClient, httpClient)
        listOf("{}", """{"session":{"valid":true,"sid":"sëssion","validity":1800},"took":0.1}""").forEach { answer ->
            piHole.answerInstead = { json(200, answer) }

            assertThat(authApi.generateSessionId(connection).exceptionOrNull()?.message)
                .isEqualTo("The Pi-hole sent no valid session.")
        }
    }

    private companion object {
        const val STATUS = """{"blocking":"enabled","timer":null,"took":0.1}"""
        const val TIME_TO_CLOSE_MILLIS = 200L
    }
}
