package eu.wedgess.piholecontrol.domain

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.HttpFailure
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState.Available
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState.Unavailable
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.fakes.TestPolling
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** PHC-007. The normal interval is five seconds. */
@OptIn(ExperimentalCoroutinesApi::class)
class PeriodicRefreshUseCaseTest {

    private val home = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Home", host = "home")
    private val office = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Office", host = "office")

    private class ServerError(override val httpStatus: Int, override val retryAfter: Duration? = null) :
        Exception(),
        HttpFailure

    /** A loop, the Pi-holes it asks, and what it told. */
    private inner class Polling(private val scope: TestScope) {
        val outside = TestPolling(scope.testScheduler, home)
        val loop = outside.loop<String>()
        val requestTimes = mutableListOf<Duration>()
        val requestsTo = mutableListOf<ConnectionEntity>()
        val states = mutableListOf<Refreshed<String>>()
        var error: Throwable? = null
        val errorsOf = mutableMapOf<UUID, Throwable>()
        var answerTime = Duration.ZERO
        var running = 0
        var mostRunning = 0

        fun start(
            interval: Duration? = null,
            question: Any? = null,
            timeUntilDue: (String) -> Duration? = { null }
        ): Job = scope.backgroundScope.launch {
            loop(interval?.let(::flowOf) ?: loop.configuredInterval(), question, timeUntilDue, ::answer)
                .collect { states += it }
        }.also { scope.runCurrent() }

        /** Another kind of data, which waits on its own. */
        fun startOther(answer: () -> Result<String>) = scope.backgroundScope.launch {
            outside.loop<String>()(flowOf(1.seconds)) { answer() }.collect {}
        }

        private suspend fun answer(connection: ConnectionEntity): Result<String> {
            requestTimes += scope.currentTime.milliseconds
            requestsTo += connection
            running++
            mostRunning = maxOf(mostRunning, running)
            try {
                delay(answerTime)
            } finally {
                running--
            }
            val error = errorsOf[connection.id] ?: error
            return if (error != null) Result.failure(error) else Result.success(connection.name)
        }

        /** The requests of the next [duration], as the time since now. */
        fun requestsDuring(duration: Duration): List<Duration> {
            val start = scope.currentTime.milliseconds
            requestTimes.clear()
            scope.advanceTimeBy(duration)
            scope.runCurrent()
            return requestTimes.map { it - start }
        }

        fun runCurrent() = scope.runCurrent()

        fun breakFor(duration: Duration) {
            outside.network.value = Unavailable
            scope.advanceTimeBy(duration)
            outside.network.value = Available
        }
    }

    private fun pollingTest(test: suspend Polling.() -> Unit) = runTest { Polling(this).test() }

    @Test
    fun `reads at once and then after each interval`() = pollingTest {
        start()

        assertThat(states.map { it.lastSuccess?.value }).containsExactly(null, "Home").inOrder()
        assertThat(requestsDuring(15.seconds)).containsExactly(5.seconds, 10.seconds, 15.seconds).inOrder()
    }

    @Test
    fun `one failure is followed by another attempt after the normal interval`() = pollingTest {
        error = IOException()
        start()
        error = null

        assertThat(requestsDuring(10.seconds)).containsExactly(5.seconds, 10.seconds).inOrder()
        assertThat(states.last().failure).isNull()
    }

    @Test
    fun `the wait doubles with each failure, up to a minute`() = pollingTest {
        error = IOException()
        start()

        assertThat(requestsDuring(260.seconds))
            .containsExactly(5.seconds, 15.seconds, 35.seconds, 75.seconds, 135.seconds, 195.seconds, 255.seconds)
            .inOrder()
    }

    @Test
    fun `after a day without the Pi-hole the data is fresh within a minute, and the interval is normal again`() =
        pollingTest {
            error = IOException()
            start()
            requestsDuring(24.hoursInMinutes)
            error = null

            assertThat(requestsDuring(60.seconds)).isNotEmpty()
            assertThat(states.last().failure).isNull()
            advanceToNextRequest()
            assertThat(requestsDuring(10.seconds)).containsExactly(5.seconds, 10.seconds).inOrder()
        }

    @Test
    fun `a failure keeps the last data and the time it was read`() = pollingTest {
        start()
        val success = states.last().lastSuccess
        error = IOException()

        requestsDuring(30.seconds)

        assertThat(success?.value).isEqualTo("Home")
        assertThat(states.last().lastSuccess).isEqualTo(success)
        assertThat(states.last().failure?.reason).isEqualTo(Reason.Unknown)
    }

    @Test
    fun `an outage shorter than the interval is not noticed`() = pollingTest {
        start()

        error = IOException()
        advance(4.seconds)
        error = null
        advance(10.seconds)

        assertThat(states.mapNotNull { it.failure }).isEmpty()
    }

    @Test
    fun `the server decides how long it is left alone, but the user may ask`() = pollingTest {
        error = ServerError(httpStatus = 429, retryAfter = 90.seconds)
        start()

        breakFor(2.seconds)
        assertThat(requestsDuring(80.seconds)).isEmpty()
        assertThat(requestsDuring(10.seconds)).hasSize(1)

        loop.retry()
        assertThat(requestsDuring(1.seconds)).containsExactly(Duration.ZERO)
    }

    @Test
    fun `an answer that will not change by itself is asked for once a minute`() = pollingTest {
        error = ServerError(httpStatus = 404)
        start()

        assertThat(requestsDuring(120.seconds)).containsExactly(60.seconds, 120.seconds).inOrder()
    }

    @Test
    fun `refreshing ends the wait after a failure, and the wait starts again from there`() = pollingTest {
        error = IOException()
        start()
        requestsDuring(80.seconds)
        error = null

        loop.refresh()

        assertThat(requestsDuring(10.seconds)).containsExactly(0.seconds, 5.seconds, 10.seconds).inOrder()
    }

    @Test
    fun `Retry on another screen ends the wait after a failure, also one that the server asked for`() = pollingTest {
        val otherLoop = outside.loop<String>()
        listOf(IOException(), ServerError(httpStatus = 429, retryAfter = 90.seconds)).forEach {
            error = it
            start().run {
                requestsDuring(80.seconds)

                otherLoop.retry()

                assertThat(requestsDuring(1.seconds)).containsExactly(Duration.ZERO)
                cancel()
            }
        }
    }

    @Test
    fun `Retry on another screen changes nothing for data that is read normally`() = pollingTest {
        start()
        requestsDuring(1.seconds)

        outside.loop<String>().retry()

        assertThat(requestsDuring(5.seconds)).containsExactly(4.seconds)
    }

    @Test
    fun `one tap on Retry is one attempt`() = pollingTest {
        error = IOException()
        start()

        loop.retry()

        assertThat(requestsDuring(4.seconds)).containsExactly(Duration.ZERO)
    }

    @Test
    fun `many requests to refresh during one read cause one more read`() = pollingTest {
        answerTime = 2.seconds
        start()

        repeat(10) { loop.refresh() }
        advance(1.seconds)
        repeat(10) { loop.retry() }

        assertThat(requestsDuring(8.seconds)).containsExactly(1.seconds, 8.seconds).inOrder()
        assertThat(mostRunning).isEqualTo(1)
    }

    @Test
    fun `a slow Pi-hole is never asked twice at the same time`() = pollingTest {
        answerTime = 9.seconds
        start()

        repeat(5) {
            loop.refresh()
            breakFor(2.seconds)
            advance(2.seconds)
        }

        assertThat(mostRunning).isEqualTo(1)
    }

    @Test
    fun `the return of the network ends the wait once, however often it is reported`() = pollingTest {
        error = IOException()
        start()
        requestsDuring(80.seconds)

        repeat(5) { breakFor(100.milliseconds) }

        assertThat(requestsDuring(5.seconds)).containsExactly(1.seconds)
    }

    @Test
    fun `the return of the network does not add a second loop`() = pollingTest {
        start()

        repeat(5) {
            breakFor(2.seconds)
            advance(2.seconds)
        }
        advanceToNextRequest()

        assertThat(requestsDuring(20.seconds)).hasSize(4)
    }

    /** A Wi-Fi without internet is reported as unavailable on some phones. The Pi-hole is still there. */
    @Test
    fun `polling goes on when the phone reports no network`() = pollingTest {
        outside.network.value = Unavailable
        start()

        assertThat(states.last().lastSuccess?.value).isEqualTo("Home")
        assertThat(requestsDuring(15.seconds)).hasSize(3)
    }

    @Test
    fun `the first report about the network is not a return`() = pollingTest {
        start()

        assertThat(requestsDuring(4.seconds)).isEmpty()
    }

    @Test
    fun `after a refused sign-in nothing is sent until the user asks`() = pollingTest {
        error = PiHoleRequestException.SignInRefused("")
        start()

        assertThat(requestsDuring(24.hoursInMinutes)).isEmpty()
        breakFor(5.seconds)
        assertThat(requestsDuring(5.minutes)).isEmpty()
        assertThat(states.last().failure?.reason).isEqualTo(Reason.SignInRefused)

        loop.retry()
        assertThat(requestsDuring(5.minutes)).containsExactly(Duration.ZERO)
    }

    @Test
    fun `after a refused sign-in the loop goes on when another screen was allowed to try again`() = pollingTest {
        error = PiHoleRequestException.SignInRefused("")
        start()
        error = null

        outside.signInPermissions.value++

        assertThat(requestsDuring(5.seconds)).containsExactly(0.seconds, 5.seconds).inOrder()
    }

    @Test
    fun `a sign-in that another device wanted is over when the phone is back in its network`() = pollingTest {
        error = ServerError(httpStatus = 401)
        start()
        assertThat(requestsDuring(5.minutes)).isEmpty()
        error = null

        breakFor(5.seconds)

        assertThat(requestsDuring(2.seconds)).containsExactly(1.seconds)
        assertThat(states.last().lastSuccess?.value).isEqualTo("Home")
    }

    @Test
    fun `a request that something forbids for a while is tried again without the user`() = pollingTest {
        error = ServerError(httpStatus = 403)
        start()
        error = null

        assertThat(requestsDuring(62.seconds)).containsExactly(60.seconds)
        assertThat(states.last().failure).isNull()
    }

    @Test
    fun `what waits after a failure is read as soon as other data could be read again`() = pollingTest {
        var isUp = false
        startOther { if (isUp) Result.success("") else Result.failure(IOException()) }
        error = IOException()
        start()
        // This loop would wait until 135 s, the other one until 123 s.
        requestsDuring(80.seconds)
        error = null
        isUp = true

        assertThat(requestsDuring(47.seconds)).containsExactly(43.seconds)
    }

    @Test
    fun `the recovery of other data changes nothing for data that is read normally`() = pollingTest {
        start()
        advance(1.seconds)

        outside.signals.addRecovery()

        assertThat(requestsDuring(5.seconds)).containsExactly(4.seconds)
    }

    @Test
    fun `the recovery of other data does not overrule a server that asks for time`() = pollingTest {
        error = ServerError(httpStatus = 429, retryAfter = 90.seconds)
        start()

        outside.signals.addRecovery()

        assertThat(requestsDuring(80.seconds)).isEmpty()
    }

    @Test
    fun `after a refused sign-in an edited connection is asked at once`() = pollingTest {
        error = PiHoleRequestException.SignInRefused("")
        start()
        error = null

        outside.selected.value = Result.success(home.copy(password = "another one"))

        assertThat(requestsDuring(5.seconds)).containsExactly(0.seconds, 5.seconds).inOrder()
    }

    @Test
    fun `only what the user asked for allows a sign-in again and is shown as running`() = pollingTest {
        error = PiHoleRequestException.SignInRefused("")
        answerTime = 1.seconds
        start()
        advance(2.seconds)

        loop.refresh()
        advance(100.milliseconds)
        assertThat(outside.signInPermissions.value).isEqualTo(0)
        assertThat(states.last().isRetrying).isFalse()
        advance(2.seconds)

        loop.retry()
        advance(100.milliseconds)
        assertThat(outside.signInPermissions.value).isEqualTo(1)
        assertThat(states.last().isRetrying).isTrue()
        advance(2.seconds)
        assertThat(states.last().isRetrying).isFalse()
    }

    @Test
    fun `a failure of one Pi-hole does not slow down another one`() = pollingTest {
        errorsOf[home.id] = PiHoleRequestException.SignInRefused("")
        start()

        outside.selected.value = Result.success(office)

        assertThat(requestsDuring(10.seconds)).containsExactly(0.seconds, 5.seconds, 10.seconds).inOrder()
        assertThat(requestsTo.last()).isEqualTo(office)
    }

    @Test
    fun `selecting another Pi-hole takes everything known about the previous one away`() = pollingTest {
        start()
        error = IOException()
        requestsDuring(10.seconds)
        answerTime = 1.seconds

        outside.selected.value = Result.success(office)
        advance(100.milliseconds)

        assertThat(states.last()).isEqualTo(Refreshed<String>(office))
    }

    @Test
    fun `a slow answer of the previous Pi-hole is dropped`() = pollingTest {
        answerTime = 3.seconds
        start()
        advance(1.seconds)

        outside.selected.value = Result.success(office)
        advance(10.seconds)

        assertThat(states.mapNotNull { it.lastSuccess?.value }.distinct()).containsExactly("Office")
    }

    @Test
    fun `going to another Pi-hole and back does not bring old data back`() = pollingTest {
        start()
        answerTime = 1.seconds

        outside.selected.value = Result.success(office)
        advance(100.milliseconds)
        outside.selected.value = Result.success(home)
        advance(100.milliseconds)

        assertThat(states.last()).isEqualTo(Refreshed<String>(home))
    }

    @Test
    fun `another address is another Pi-hole, another name is not`() = pollingTest {
        start()
        answerTime = 1.seconds

        val renamed = home.copy(name = "Renamed")
        outside.selected.value = Result.success(renamed)
        advance(100.milliseconds)
        assertThat(states.last().connection).isEqualTo(renamed)
        assertThat(states.last().lastSuccess?.value).isEqualTo("Home")

        outside.selected.value = Result.success(renamed.copy(host = "elsewhere"))
        advance(100.milliseconds)
        assertThat(states.last().lastSuccess).isNull()
    }

    @Test
    fun `without a selected Pi-hole nothing is read`() = pollingTest {
        outside.selected.value = Result.failure(IllegalStateException())
        start()

        assertThat(requestsDuring(5.minutes)).isEmpty()
        assertThat(states).containsExactly(Refreshed<String>())
    }

    @Test
    fun `nothing is sent after the screen is gone, and an unfinished read is cancelled`() = pollingTest {
        answerTime = 3.seconds
        val screen = start()
        advance(1.seconds)

        screen.cancel()
        runCurrent()

        assertThat(running).isEqualTo(0)
        breakFor(5.seconds)
        assertThat(requestsDuring(1.minutes)).isEmpty()
    }

    @Test
    fun `a screen that comes back shows what it had with its age, and reads at once`() = pollingTest {
        start().cancel()
        advance(10.minutes)
        states.clear()
        answerTime = 1.seconds

        start()

        assertThat(states.single().lastSuccess?.value).isEqualTo("Home")
        assertThat(states.single().lastSuccess?.freshness?.isStale).isTrue()
        assertThat(states.single().lastSuccess?.freshness?.age).isEqualTo(10.minutes)
        advance(1.seconds)
        assertThat(states.last().lastSuccess?.freshness?.isStale).isFalse()
    }

    @Test
    fun `a screen that comes back shows nothing of a Pi-hole that is not selected any more`() = pollingTest {
        start().cancel()
        states.clear()
        answerTime = 1.seconds

        outside.selected.value = Result.success(office)
        start()

        assertThat(states).containsExactly(Refreshed<String>(office))
    }

    @Test
    fun `another interval counts at once and also decides what is out of date`() = pollingTest {
        start()
        assertThat(states.last().lastSuccess?.freshness?.staleAfter).isEqualTo(30.seconds)

        outside.intervalMillis.value = 60_000
        runCurrent()
        assertThat(states.last().lastSuccess?.freshness?.staleAfter).isEqualTo(180.seconds)

        assertThat(requestsDuring(120.seconds)).containsExactly(60.seconds, 120.seconds).inOrder()
    }

    @Test
    fun `a screen with an interval of its own keeps it through a failure`() = pollingTest {
        error = IOException()
        start(interval = 1.seconds)
        error = null

        assertThat(requestsDuring(3.seconds)).containsExactly(1.seconds, 2.seconds, 3.seconds).inOrder()
    }

    @Test
    fun `data that says when it changes is read again just after that`() = pollingTest {
        start(timeUntilDue = { 2.seconds })

        assertThat(requestsDuring(4.seconds)).containsExactly(3.seconds)
    }

    @Test
    fun `the answer to another question is not the last known data of this one`() = pollingTest {
        start(question = "first").cancel()
        states.clear()
        error = IOException()

        start(question = "second")

        assertThat(states.single().lastSuccess).isNull()
        assertThat(states.single().failure).isNotNull()
    }

    private val Int.hoursInMinutes get() = (this * 60).minutes

    private fun Polling.advance(duration: Duration) {
        requestsDuring(duration)
    }

    private fun Polling.advanceToNextRequest() {
        while (requestsDuring(1.seconds).isEmpty()) Unit
    }
}
