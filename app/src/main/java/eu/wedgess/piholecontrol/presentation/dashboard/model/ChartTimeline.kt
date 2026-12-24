package eu.wedgess.piholecontrol.presentation.dashboard.model

import eu.wedgess.piholecontrol.domain.model.OverTimeEntity

/**
 * The time axis of a chart. Samples are placed by their time and not by their number, so a missing one leaves a gap
 * and the labels after it stay right.
 *
 * @property stepSeconds the shortest time between two samples.
 */
data class ChartTimeline(val stepSeconds: Long, private val durationSeconds: Long) {

    /** How many steps there are from one label to the next. */
    fun stepsBetweenLabels(labelCount: Int): Int =
        ((durationSeconds / stepSeconds + 1) / labelCount).toInt().coerceAtLeast(1)

    companion object {
        fun of(samples: List<OverTimeEntity>): ChartTimeline {
            val times = samples.map { it.timestamp }
            val intervals = times.zipWithNext { earlier, later -> later - earlier }
            return ChartTimeline(
                stepSeconds = intervals.filter { it > 0 }.minOrNull() ?: 1,
                durationSeconds = if (times.isEmpty()) 0 else times.last() - times.first()
            )
        }
    }
}
