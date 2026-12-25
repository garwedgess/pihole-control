package eu.wedgess.piholecontrol.presentation.compose

import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.threeten.bp.LocalDate
import java.util.TimeZone

/** The zones are the furthest from UTC on both sides, where reading a picked day in local time changes it. */
class PickerDatesTest {

    private val zoneBefore = TimeZone.getDefault()

    @After
    fun restoreZone() = TimeZone.setDefault(zoneBefore)

    @Test
    fun `the day that was picked is the day that is used, in every zone`() {
        listOf("Pacific/Kiritimati", "Pacific/Pago_Pago", "UTC").forEach { zone ->
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            val date = LocalDate.of(2026, 3, 29)

            assertThat(pickedDate(date.toPickerMillis())).isEqualTo(date)
        }
    }

    @Test
    fun `today can be picked and tomorrow cannot, in every zone`() {
        listOf("Pacific/Kiritimati", "Pacific/Pago_Pago").forEach { zone ->
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            val today = LocalDate.now()

            assertThat(PastOrPresentSelectableDates.isSelectableDate(today.toPickerMillis())).isTrue()
            assertThat(PastOrPresentSelectableDates.isSelectableDate(today.plusDays(1).toPickerMillis())).isFalse()
        }
    }
}
