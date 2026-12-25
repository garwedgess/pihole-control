package eu.wedgess.piholecontrol.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone
import kotlin.time.Duration.Companion.seconds

/** Writes a time of day like the clock of this device: in its time zone and language, and with 12 or 24 hours. */
class ClockFormat(context: Context, timeZone: TimeZone = TimeZone.getDefault()) {

    private val format: DateFormat =
        android.text.format.DateFormat.getTimeFormat(context).also { it.timeZone = timeZone }

    fun format(epochSeconds: Long): String = format.format(Date(epochSeconds.seconds.inWholeMilliseconds))
}

/** Follows the settings of the device while the screen is open. */
@Composable
fun rememberClockFormat(): ClockFormat {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    var clockFormat by remember(context, configuration) { mutableStateOf(ClockFormat(context)) }

    DisposableEffect(context, configuration) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                clockFormat = ClockFormat(context)
            }
        }
        // Android also announces a change between 12 and 24 hours as a change of the time.
        val changes = IntentFilter(Intent.ACTION_TIMEZONE_CHANGED).apply { addAction(Intent.ACTION_TIME_CHANGED) }
        ContextCompat.registerReceiver(context, receiver, changes, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return clockFormat
}
