package eu.wedgess.piholecontrol.domain.model

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The rules for how often the app reads data from the Pi-hole again. */
object RefreshInterval {
    const val DEFAULT_MILLIS = 5_000L
    val allowedSeconds = 1..60

    fun isAllowed(millis: Long): Boolean =
        millis.milliseconds in allowedSeconds.first.seconds..allowedSeconds.last.seconds

    /** Returns the interval in milliseconds, or null when the text is not a whole number of allowed seconds. */
    fun parseSeconds(text: String): Long? =
        text.toIntOrNull()?.takeIf { it in allowedSeconds }?.seconds?.inWholeMilliseconds
}
