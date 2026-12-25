package eu.wedgess.piholecontrol.presentation.app.view.components.dialog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

const val DISABLE_HOURS_TAG = "disable_hours"
const val DISABLE_MINUTES_TAG = "disable_minutes"

@Composable
fun CustomTimePicker(
    currentHours: String,
    currentMinutes: String,
    onHoursChange: (hours: String) -> Unit,
    onMinutesChange: (minutes: String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContentLarge)
    ) {
        Text(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(R.string.status_custom_time_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.wrapContentHeight()) {
                Text(
                    text = stringResource(R.string.status_custom_time_hours),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Normal
                )
                TimeTextField(
                    value = currentHours,
                    onValueChange = onHoursChange,
                    modifier = Modifier.testTag(DISABLE_HOURS_TAG)
                )
            }
            Box(Modifier.width(24.dp)) {
                Text(
                    ":",
                    modifier = Modifier.align(Alignment.Center),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.status_custom_time_minutes),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Normal
                )
                TimeTextField(
                    value = currentMinutes,
                    onValueChange = onMinutesChange,
                    modifier = Modifier.testTag(DISABLE_MINUTES_TAG)
                )
            }
        }
    }
}
