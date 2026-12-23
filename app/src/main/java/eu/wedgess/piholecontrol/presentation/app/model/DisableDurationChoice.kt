package eu.wedgess.piholecontrol.presentation.app.model

import androidx.annotation.StringRes
import eu.wedgess.piholecontrol.R
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What is selected in the Disable dialog. Only one option can be selected, so no other input can override it. */
sealed interface DisableDurationChoice {

    /** How long blocking stays off, or null while there is nothing valid to apply. */
    val duration: Duration?

    data object None : DisableDurationChoice {
        override val duration: Duration? = null
    }

    data class Preset(val preset: DisableDurationPreset) : DisableDurationChoice {
        override val duration: Duration = preset.duration
    }

    data object Indefinite : DisableDurationChoice {
        override val duration: Duration = Duration.INFINITE
    }

    /** Holds the text as typed. An empty field counts as 0. */
    data class Custom(val hoursText: String = "", val minutesText: String = "") : DisableDurationChoice {

        val isBlank: Boolean = hoursText.isBlank() && minutesText.isBlank()

        override val duration: Duration?
            get() {
                val hours = hoursText.toAmountIn(HOURS) ?: return null
                val minutes = minutesText.toAmountIn(MINUTES) ?: return null
                return (hours.hours + minutes.minutes).takeIf { it.isPositive() }
            }

        private fun String.toAmountIn(range: IntRange): Int? =
            if (isBlank()) 0 else toIntOrNull()?.takeIf { it in range }
    }

    private companion object {
        val HOURS = 0..99
        val MINUTES = 0..59
    }
}

enum class DisableDurationPreset(val duration: Duration, @param:StringRes val labelResId: Int) {
    ThirtySeconds(30.seconds, R.string.status_disable_btn_thirty_seconds),
    OneMinute(1.minutes, R.string.status_disable_btn_one_minute),
    TwoMinutes(2.minutes, R.string.status_disable_btn_two_minutes),
    FiveMinutes(5.minutes, R.string.status_disable_btn_five_minutes)
}
