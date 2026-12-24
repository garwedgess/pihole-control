package eu.wedgess.piholecontrol.presentation.dashboard.model

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.OverTimeEntity
import org.junit.Test

class ChartTimelineTest {

    private fun timeline(vararg timestamps: Long) = ChartTimeline.of(timestamps.map { OverTimeEntity(it, hits = 1) })

    @Test
    fun `a day of ten minute slots gets six labels, four hours apart`() {
        val day = LongArray(145) { 1_766_500_500L + it * 600 }

        val timeline = timeline(*day)

        assertThat(timeline.stepSeconds).isEqualTo(600)
        assertThat(timeline.stepsBetweenLabels(labelCount = 6) * timeline.stepSeconds).isEqualTo(4 * 60 * 60)
    }

    @Test
    fun `missing slots change neither the step nor the distance of the labels`() {
        val complete = LongArray(145) { it * 600L }
        val withGap = complete.filterIndexed { index, _ -> index !in 20..90 }.toLongArray()

        assertThat(timeline(*withGap)).isEqualTo(timeline(*complete))
    }

    @Test
    fun `the shortest interval is the step when intervals are uneven`() {
        assertThat(timeline(0, 1200, 1500, 5100).stepSeconds).isEqualTo(300)
    }

    @Test
    fun `few or repeated samples still make an axis`() {
        listOf(timeline(), timeline(600), timeline(600, 600)).forEach {
            assertThat(it.stepSeconds).isEqualTo(1)
            assertThat(it.stepsBetweenLabels(labelCount = 6)).isEqualTo(1)
        }
    }
}
