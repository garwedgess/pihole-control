package eu.wedgess.piholecontrol.domain.model

import kotlin.time.ComparableTimeMark
import kotlin.time.Duration

/**
 * What the app knows about some data of one Pi-hole that it reads again and again.
 *
 * | [lastSuccess] | [failure] | meaning |
 * |---|---|---|
 * | null | null | not read yet |
 * | set | null | the last attempt worked; the data is current until it is out of date |
 * | set | set | the last attempt failed; this is what was known before |
 * | null | set | never read, and the last attempt failed |
 *
 * @property connection the Pi-hole all of this is about, or null when none is selected.
 * @property isRetrying whether the user asked for the attempt that is running.
 */
data class Refreshed<out T>(
    val connection: ConnectionEntity? = null,
    val lastSuccess: SuccessfulRefresh<T>? = null,
    val failure: RefreshFailure? = null,
    val isRetrying: Boolean = false
)

data class SuccessfulRefresh<out T>(val value: T, val freshness: DataFreshness)

/**
 * How old data is, measured with a clock that the user cannot change and that runs while the phone sleeps. Nothing but
 * a successful answer moves [lastSuccessfulRefresh].
 */
data class DataFreshness(val lastSuccessfulRefresh: ComparableTimeMark, val staleAfter: Duration) {

    val age: Duration get() = lastSuccessfulRefresh.elapsedNow()

    /** Changes as time passes. An age that makes no sense is not fresh. */
    val isStale: Boolean get() = age.let { it.isNegative() || it >= staleAfter }
}
