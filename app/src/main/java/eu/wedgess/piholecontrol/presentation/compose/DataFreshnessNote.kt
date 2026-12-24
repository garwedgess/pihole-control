package eu.wedgess.piholecontrol.presentation.compose

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/** Says that the data below is not current and when it was read. Shows nothing while it is current. */
@Composable
fun DataFreshnessNote(status: RefreshStatus, modifier: Modifier = Modifier) {
    val note = rememberOverTime(status) { status.toNote() } ?: return
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = PiHoleControlTheme.dimens.padding.screenContent,
                vertical = PiHoleControlTheme.dimens.padding.itemContentSmall
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                if (note.isWarning) {
                    // Announced once. The line below changes every minute, which would be announced each time.
                    Text(
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        text = stringResource(R.string.freshness_not_up_to_date),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Text(text = note.lastUpdateText(), style = MaterialTheme.typography.bodyMedium)
            }
            RetryButton(status, note)
        }
    }
}

@Composable
private fun RetryButton(status: RefreshStatus, note: FreshnessNote) {
    if (status.isRetrying) {
        val description = stringResource(R.string.freshness_refreshing)
        CircularProgressIndicator(
            modifier = Modifier
                .padding(12.dp)
                .size(24.dp)
                .semantics { contentDescription = description }
        )
    } else {
        TextButton(onClick = status.onRetry) {
            Text(stringResource(if (note.isWarning) R.string.all_btn_retry else R.string.freshness_btn_refresh))
        }
    }
}

@Composable
private fun FreshnessNote.lastUpdateText(): String {
    val minutes = minutesSinceUpdate ?: return stringResource(R.string.freshness_last_updated_unknown)
    val context = LocalContext.current
    val clockTime = remember(this) { context.clockTimeOf(minutes) }
    return when (minutes) {
        0L -> stringResource(R.string.freshness_last_updated_just_now)
        in 1 until MINUTES_PER_HOUR ->
            pluralStringResource(R.plurals.freshness_last_updated_minutes, minutes.toInt(), minutes.toInt(), clockTime)
        else -> stringResource(R.string.freshness_last_updated_at, clockTime)
    }
}

/** In terms of what the clock of the phone says now, so it stays right when that clock was changed meanwhile. */
private fun Context.clockTimeOf(minutesAgo: Long): String {
    val time = System.currentTimeMillis() - minutesAgo.minutes.inWholeMilliseconds
    val day = if (DateUtils.isToday(time)) 0 else DateUtils.FORMAT_SHOW_DATE
    return DateUtils.formatDateTime(this, time, DateUtils.FORMAT_SHOW_TIME or day)
}

private const val MINUTES_PER_HOUR = 60L

@ThemePreview
@Composable
private fun DataFreshnessNotePreview() {
    PiHoleControlTheme {
        DataFreshnessNote(
            RefreshStatus(
                freshness = DataFreshness(TimeSource.Monotonic.markNow() - 2.minutes, staleAfter = 1.minutes),
                hasFailed = true,
                onRetry = {}
            )
        )
    }
}
