package eu.wedgess.piholecontrol.domain.usecases

import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Recovery
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** When data that is read every [interval] has to be read again, and when it is out of date. */
class RefreshTiming(private val interval: Duration, private val random: Random = Random.Default) {

    /** Three missed refreshes, but at least 30 seconds, so that one slow answer is no problem with a short interval. */
    val staleAfter: Duration = maxOf(MIN_STALE_AFTER, interval * MISSED_REFRESHES_UNTIL_STALE)

    /**
     * After the first failure the normal interval, then twice as long each time, up to a minute. Each wait is shortened
     * by a random part of up to a fifth, so that several apps do not return at the same moment. It is never shorter
     * than the normal interval, or than the server asked for.
     *
     * @param failuresInARow how many attempts failed since the last success, including the one of [failure].
     */
    fun waitAfterFailure(failure: RefreshFailure, failuresInARow: Int): Duration {
        val wait = when (failure.reason.recovery) {
            Recovery.WaitForUser -> return Duration.INFINITE
            Recovery.RetryRarely -> MAX_WAIT
            Recovery.RetrySoon -> {
                val doublings = (failuresInARow - 1).coerceIn(0, MAX_DOUBLINGS)
                minOf(interval * (1 shl doublings), MAX_WAIT)
            }
        }
        val waitWithJitter = wait * (1 - MAX_JITTER * random.nextDouble())
        val serverWait = failure.retryAfter?.coerceAtMost(MAX_SERVER_WAIT) ?: Duration.ZERO
        return maxOf(waitWithJitter, interval, serverWait)
    }

    /** @param timeUntilDue when the data itself says that it changes, for example because a timer ends. */
    fun waitAfterSuccess(timeUntilDue: Duration?): Duration =
        minOf(interval, timeUntilDue?.plus(DUE_MARGIN) ?: interval).coerceAtLeast(DUE_MARGIN)

    companion object {
        val MAX_WAIT = 60.seconds

        /** A server that asks for more than this is tried all the same. */
        val MAX_SERVER_WAIT = 10.minutes
        const val MAX_JITTER = 0.2
        val MIN_STALE_AFTER = 30.seconds
        private const val MISSED_REFRESHES_UNTIL_STALE = 3

        /** Enough to get from one second to a minute. */
        private const val MAX_DOUBLINGS = 6
        private val DUE_MARGIN = 1.seconds
    }
}
