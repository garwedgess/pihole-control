package eu.wedgess.piholecontrol.presentation.compose

import eu.wedgess.piholecontrol.domain.model.DataFreshness

/**
 * How current the data on a screen is, and what the user can do about it.
 *
 * @property hasFailed whether the last attempt to read it again failed.
 * @property refreshesItself false for a screen that only reads when it opens or the user asks.
 */
data class RefreshStatus(
    val freshness: DataFreshness,
    val hasFailed: Boolean = false,
    val isRetrying: Boolean = false,
    val refreshesItself: Boolean = true,
    val onRetry: () -> Unit
) {

    /** What to tell about the age of the data now, or null while there is nothing to tell. */
    fun toNote(): FreshnessNote? = if (hasFailed || freshness.isStale) {
        FreshnessNote(
            // Old data is what to expect from a screen that does not refresh itself, so it is no warning there.
            isWarning = hasFailed || refreshesItself,
            minutesSinceUpdate = freshness.age.takeUnless { it.isNegative() }?.inWholeMinutes
        )
    } else {
        null
    }
}

/** @property minutesSinceUpdate null when the age is not known. */
data class FreshnessNote(val isWarning: Boolean, val minutesSinceUpdate: Long?)
