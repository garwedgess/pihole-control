package eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart

import androidx.compose.ui.geometry.Offset
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** A ring of radius 100 and width 20 around (100, 100), in two halves that start at three o'clock. */
class TappedSliceTest {

    private val slices = listOf(DrawingAngles(0f, 180f), DrawingAngles(180f, 180f))

    private fun tapped(x: Float, y: Float) = tappedSlice(Offset(100f, 100f), Offset(x, y), slices, listOf(20f, 20f))

    @Test
    fun `a tap on the ring picks the slice there, clockwise from three o'clock`() {
        assertThat(tapped(100f, 190f)).isEqualTo(0)
        assertThat(tapped(100f, 10f)).isEqualTo(1)
    }

    @Test
    fun `a tap in the hole or beside the ring picks nothing`() {
        assertThat(tapped(100f, 130f)).isEqualTo(-1)
        assertThat(tapped(100f, 205f)).isEqualTo(-1)
    }
}
