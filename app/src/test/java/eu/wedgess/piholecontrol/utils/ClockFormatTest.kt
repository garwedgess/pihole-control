package eu.wedgess.piholecontrol.utils

import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.TimeZone

/** The expected times come from the IANA time zone rules and `date`, not from the code under test. */
@RunWith(AndroidJUnit4::class)
class ClockFormatTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val zoneBefore = TimeZone.getDefault()

    @Before
    fun setUp() = use24Hours(true)

    @After
    fun tearDown() = TimeZone.setDefault(zoneBefore)

    private fun use24Hours(is24Hours: Boolean) {
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, if (is24Hours) "24" else "12")
    }

    private fun timeIn(zone: String, epochSeconds: Long) =
        ClockFormat(context, TimeZone.getTimeZone(zone)).format(epochSeconds)

    @Test
    fun `one moment is written in the time of the zone`() {
        val inWinter = 1_766_563_500L // 2025-12-24T08:05:00Z
        val inSummer = 1_782_892_800L // 2026-07-01T08:00:00Z

        assertThat(timeIn("UTC", inWinter)).isEqualTo("08:05")
        assertThat(timeIn("Europe/Dublin", inWinter)).isEqualTo("08:05")
        assertThat(timeIn("Europe/Dublin", inSummer)).isEqualTo("09:00")
        assertThat(timeIn("America/New_York", inWinter)).isEqualTo("03:05")
        assertThat(timeIn("Asia/Tokyo", inWinter)).isEqualTo("17:05")
        assertThat(timeIn("Asia/Kathmandu", inWinter)).isEqualTo("13:50")
        assertThat(timeIn("America/St_Johns", inWinter)).isEqualTo("04:35")
    }

    @Test
    fun `the clock goes on and back with summer time`() {
        val forward = 1_774_746_000L // 2026-03-29T01:00:00Z, when Dublin goes from 01:00 to 02:00
        assertThat(timeIn("Europe/Dublin", forward - 1)).isEqualTo("00:59")
        assertThat(timeIn("Europe/Dublin", forward)).isEqualTo("02:00")

        val back = 1_792_890_000L // 2026-10-25T01:00:00Z, when Dublin goes from 02:00 to 01:00
        assertThat(timeIn("Europe/Dublin", back - 1)).isEqualTo("01:59")
        assertThat(timeIn("Europe/Dublin", back)).isEqualTo("01:00")
    }

    @Test
    fun `midnight belongs to the zone`() {
        val midnightUtc = 1_766_534_400L // 2025-12-24T00:00:00Z

        assertThat(timeIn("UTC", midnightUtc - 60)).isEqualTo("23:59")
        assertThat(timeIn("UTC", midnightUtc)).isEqualTo("00:00")
        assertThat(timeIn("America/New_York", midnightUtc)).isEqualTo("19:00")
    }

    @Test
    fun `the device decides between 12 and 24 hours`() {
        val afternoon = 1_766_584_800L // 2025-12-24T14:00:00Z
        assertThat(timeIn("UTC", afternoon)).isEqualTo("14:00")

        use24Hours(false)

        assertThat(timeIn("UTC", afternoon).replace('\u202f', ' ')).isEqualTo("2:00 PM")
    }

    @Test
    @Config(qualifiers = "ar-rEG")
    fun `the device decides about the language`() {
        use24Hours(false)

        assertThat(timeIn("UTC", 1_766_584_800L)).doesNotContain("PM")
    }

    @Test
    fun `a new time zone or hour format is used while the screen is open`() {
        val afternoon = 1_766_584_800L
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        var shown = ""
        composeRule.setContent { shown = rememberClockFormat().format(afternoon) }
        composeRule.runOnIdle { assertThat(shown).isEqualTo("14:00") }

        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
        context.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
        composeRule.runOnIdle { assertThat(shown).isEqualTo("23:00") }

        use24Hours(false)
        context.sendBroadcast(Intent(Intent.ACTION_TIME_CHANGED))
        composeRule.runOnIdle { assertThat(shown.replace('\u202f', ' ')).isEqualTo("11:00 PM") }
    }
}
