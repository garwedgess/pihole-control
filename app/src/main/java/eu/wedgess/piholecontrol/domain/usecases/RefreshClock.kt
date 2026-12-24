package eu.wedgess.piholecontrol.domain.usecases

import eu.wedgess.piholecontrol.domain.model.DataFreshness
import javax.inject.Inject
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.TimeSource

/** What repeated reading needs to know about time, so that a test can replace it. */
class RefreshClock @Inject constructor(
    private val timeSource: TimeSource.WithComparableMarks,
    private val random: Random
) {
    fun timingFor(interval: Duration) = RefreshTiming(interval, random)

    /** Data that has just been read. */
    fun freshNow(staleAfter: Duration) = DataFreshness(timeSource.markNow(), staleAfter)
}
