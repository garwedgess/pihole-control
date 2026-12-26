package eu.wedgess.piholecontrol.data.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.ManagedPiHole
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator
import eu.wedgess.piholecontrol.presentation.app.model.toBlockingIndicator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** PHC-007 and PHC-008 from the server to the state of the shield: real HTTP and sessions, virtual waiting. */
@RunWith(AndroidJUnit4::class)
class StatusPollingTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val home get() = piHoles.home
    private val office get() = piHoles.office

    private inner class Polling(scope: TestScope) {
        val network = MutableStateFlow<NetworkConnectionState>(NetworkConnectionState.Available)
        val status = piHoles.statusPolling(scope.testScheduler, network)
        val history = CopyOnWriteArrayList<Refreshed<BlockingStatus>>()
        private val latest = MutableStateFlow(Refreshed<BlockingStatus>())

        init {
            scope.backgroundScope.launch {
                status().collect {
                    history += it
                    latest.value = it
                }
            }
        }

        suspend fun await(isWanted: (Refreshed<BlockingStatus>) -> Boolean) = latest.first(isWanted)

        suspend fun awaitSuccessOf(piHole: ManagedPiHole) =
            await { it.connection?.id == piHole.connection.id && it.lastSuccess != null && it.failure == null }

        suspend fun loseNetworkForAMoment() {
            network.value = NetworkConnectionState.Unavailable
            delay(5.seconds)
            network.value = NetworkConnectionState.Available
            delay(5.seconds)
        }
    }

    private fun pollingTest(test: suspend Polling.() -> Unit) = runTest { Polling(this).test() }

    private fun ManagedPiHole.refusePassword() {
        server.password = ANOTHER_PASSWORD
        server.expireSession()
    }

    private fun ManagedPiHole.answerEverythingWith(response: () -> MockResponse) {
        server.answerInstead = { response() }
    }

    @Test
    fun `a wrong password is sent once, whatever happens to the network and however long it takes`() {
        home.refusePassword()
        pollingTest {
            await { it.failure?.reason == Reason.SignInRefused }

            delay(24.hours)
            repeat(3) { loseNetworkForAMoment() }
            delay(24.hours)

            assertThat(home.server.signIns.get()).isEqualTo(1)
            assertThat(home.server.requests).hasSize(1)
        }
    }

    @Test
    fun `retrying sends the password one more time`() {
        home.refusePassword()
        pollingTest {
            await { it.failure != null }

            status.retry()
            await { it.isRetrying }
            await { !it.isRetrying }
            delay(24.hours)

            assertThat(home.server.signIns.get()).isEqualTo(2)
        }
    }

    @Test
    fun `entering the right password is enough to go on`() {
        home.refusePassword()
        pollingTest {
            await { it.failure != null }

            piHoles.edit(home.connection.copy(password = ANOTHER_PASSWORD))

            awaitSuccessOf(home)
            assertThat(home.server.signIns.get()).isEqualTo(2)
        }
    }

    @Test
    fun `a Pi-hole with a wrong password does not affect the other one, and stays known as such`() {
        home.refusePassword()
        pollingTest {
            await { it.failure != null }

            piHoles.select(office)
            awaitSuccessOf(office)
            while (office.server.requests.size < 10) delay(1.seconds)
            piHoles.select(home)
            await { it.connection?.id == home.connection.id && it.failure?.reason == Reason.SignInRefused }

            assertThat(home.server.signIns.get()).isEqualTo(1)
        }
    }

    @Test
    fun `an ended session is renewed without anyone noticing`() = pollingTest {
        awaitSuccessOf(home)

        home.server.expireSession()
        while (home.server.signIns.get() == 0) delay(1.seconds)
        delay(1.hours)

        assertThat(home.server.signIns.get()).isEqualTo(1)
        assertThat(history.mapNotNull { it.failure }).isEmpty()
    }

    @Test
    fun `a sign-in that fails for another reason than the password is tried again`() {
        home.server.expireSession()
        home.server.answerInstead = { request ->
            if (request.url.encodedPath == "/api/auth" && home.server.signIns.get() <= 2) {
                MockResponse(code = 503)
            } else {
                null
            }
        }
        pollingTest {
            await { it.failure?.reason == Reason.ServerError }

            awaitSuccessOf(home)
            assertThat(home.server.signIns.get()).isEqualTo(3)
        }
    }

    @Test
    fun `no broken answer is ever read as on or off`() {
        val brokenAnswers = listOf(
            { json(200, "not json") },
            { json(200, "{}") },
            { json(200, """{"blocking":"something new","timer":null}""") },
            { json(500, """{"error":{"key":"internal_error","message":"","hint":null},"took":0.1}""") },
            { MockResponse(code = 200) },
            { MockResponse(code = 502) }
        )
        pollingTest {
            for (answer in brokenAnswers) {
                home.server.answerInstead = { null }
                awaitSuccessOf(home)
                await { it.toBlockingIndicator() is BlockingIndicator.Confirmed }

                home.answerEverythingWith(answer)

                await { it.toBlockingIndicator() is BlockingIndicator.Unconfirmed }
            }
            assertThat(history.mapNotNull { it.lastSuccess?.value?.status }).doesNotContain(StatusEntity.DISABLED)
        }
    }

    @Test
    fun `what the server asks for in seconds is respected, a date is not understood`() {
        fun tooManyRequests(retryAfter: String) = MockResponse.Builder()
            .code(429)
            .addHeader("Retry-After", retryAfter)
            .build()
        home.answerEverythingWith { tooManyRequests("120") }
        pollingTest {
            assertThat(await { it.failure != null }.failure?.reason).isEqualTo(Reason.RateLimited)
            assertThat(history.last().failure?.retryAfter).isEqualTo(120.seconds)

            home.answerEverythingWith { tooManyRequests("Wed, 21 Oct 2099 07:28:00 GMT") }

            await { it.failure?.reason == Reason.RateLimited && it.failure?.retryAfter == null }
        }
    }

    private companion object {
        const val ANOTHER_PASSWORD = "another-password"
    }
}
