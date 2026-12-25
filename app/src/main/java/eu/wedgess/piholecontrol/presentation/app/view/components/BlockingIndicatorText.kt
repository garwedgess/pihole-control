package eu.wedgess.piholecontrol.presentation.app.view.components

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator.Reason

/** A few words for the app bar. */
@Composable
fun BlockingIndicator.shortText(): String = when (this) {
    is BlockingIndicator.Confirmed -> if (timeLeft == null) {
        stringResource(if (isBlocking) R.string.blocking_enabled else R.string.blocking_disabled)
    } else {
        stringResource(
            if (isBlocking) R.string.blocking_enabled_time_left else R.string.blocking_disabled_time_left,
            DateUtils.formatElapsedTime(timeLeft.inWholeSeconds)
        )
    }

    is BlockingIndicator.Unconfirmed -> {
        val reasonText = stringResource(reason.textId)
        when (lastKnown?.isBlocking) {
            null -> reasonText
            true -> stringResource(R.string.blocking_short_was_enabled, reasonText)
            false -> stringResource(R.string.blocking_short_was_disabled, reasonText)
        }
    }
}

/** Whole sentences for screen readers. Names the end of a timer, because a countdown would never be up to date. */
@Composable
fun BlockingIndicator.description(): String = when (this) {
    is BlockingIndicator.Confirmed -> if (timeLeft == null) {
        shortText()
    } else {
        stringResource(
            if (isBlocking) R.string.blocking_enabled_until else R.string.blocking_disabled_until,
            DateUtils.formatDateTime(
                LocalContext.current,
                System.currentTimeMillis() + timeLeft.inWholeMilliseconds,
                DateUtils.FORMAT_SHOW_TIME
            )
        )
    }

    is BlockingIndicator.Unconfirmed -> {
        val reasonText = stringResource(reason.textId)
        val separator = if (reasonText.endsWith('…')) " " else ". "
        listOfNotNull(reasonText, lastKnown?.description()).joinToString(separator)
    }
}

@Composable
fun BlockingIndicator.LastKnown.description(): String = stringResource(
    when {
        isBlocking && hasTimerEnded -> R.string.blocking_last_known_enabled_timer_ended
        isBlocking -> R.string.blocking_last_known_enabled
        hasTimerEnded -> R.string.blocking_last_known_disabled_timer_ended
        else -> R.string.blocking_last_known_disabled
    }
)

@get:StringRes
val Reason.textId: Int
    get() = when (this) {
        Reason.Checking -> R.string.blocking_checking
        Reason.Unavailable -> R.string.blocking_unavailable
        Reason.Unreadable -> R.string.blocking_unreadable
        Reason.SignInNeeded -> R.string.blocking_sign_in_needed
        Reason.CertificateNeeded -> R.string.blocking_certificate_needed
        Reason.OutOfDate -> R.string.blocking_out_of_date
        Reason.TimerEnded -> R.string.blocking_timer_ended
        Reason.NotReported -> R.string.blocking_not_reported
    }
