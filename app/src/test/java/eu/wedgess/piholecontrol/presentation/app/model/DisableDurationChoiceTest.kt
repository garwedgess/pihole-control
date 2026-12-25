package eu.wedgess.piholecontrol.presentation.app.model

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DisableDurationChoiceTest {

    @Test
    fun `nothing selected has no duration`() {
        assertThat(DisableDurationChoice.None.duration).isNull()
    }

    @Test
    fun `every preset lasts as long as it says`() {
        assertThat(DisableDurationPreset.entries.map { DisableDurationChoice.Preset(it).duration })
            .containsExactly(30.seconds, 1.minutes, 2.minutes, 5.minutes)
            .inOrder()
    }

    @Test
    fun `only the indefinite choice is endless`() {
        assertThat(DisableDurationChoice.Indefinite.duration).isEqualTo(Duration.INFINITE)
        assertThat(DisableDurationChoice.Custom("99", "59").duration).isEqualTo(99.hours + 59.minutes)
    }

    @Test
    fun `valid custom times are converted exactly`() {
        mapOf(
            ("" to "1") to 1.minutes,
            ("0" to "59") to 59.minutes,
            ("1" to "") to 1.hours,
            ("03" to "05") to 3.hours + 5.minutes,
            ("99" to "0") to 99.hours
        ).forEach { (input, expected) ->
            assertWithMessage("$input").that(custom(input).duration).isEqualTo(expected)
        }
    }

    @Test
    fun `invalid custom times have no duration`() {
        listOf(
            "" to "",
            " " to " ",
            "0" to "0",
            "" to "00",
            "-1" to "0",
            "1" to "-5",
            "0" to "60",
            "100" to "0",
            "1.5" to "0",
            "one" to "0",
            "99999999999999999999" to "0",
            "0" to "9223372036854775808"
        ).forEach { input ->
            assertWithMessage("$input").that(custom(input).duration).isNull()
        }
    }

    private fun custom(input: Pair<String, String>) =
        DisableDurationChoice.Custom(hoursText = input.first, minutesText = input.second)
}
