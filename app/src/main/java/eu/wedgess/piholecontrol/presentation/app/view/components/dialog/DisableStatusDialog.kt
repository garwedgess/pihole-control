package eu.wedgess.piholecontrol.presentation.app.view.components.dialog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.app.model.DisableDurationChoice
import eu.wedgess.piholecontrol.presentation.app.model.DisableDurationPreset
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.components.BlockingTargetsText
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.components.CustomTimePicker
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.components.DisableDurationButton
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import kotlin.time.Duration

@Composable
fun DisableStatusDialog(
    targets: List<ConnectionEntity>,
    durationChoice: DisableDurationChoice,
    onDurationChoiceChange: (DisableDurationChoice) -> Unit,
    onDisableStatus: () -> Unit,
    onDismissDialog: () -> Unit
) {
    Dialog(onDismissRequest = onDismissDialog) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            DisableStatusDialogContent(
                targets = targets,
                durationChoice = durationChoice,
                onDurationChoiceChange = onDurationChoiceChange,
                onDisableStatus = onDisableStatus,
                onDismiss = onDismissDialog
            )
        }
    }
}

@Composable
private fun DisableStatusDialogContent(
    targets: List<ConnectionEntity>,
    durationChoice: DisableDurationChoice,
    onDurationChoiceChange: (DisableDurationChoice) -> Unit,
    onDisableStatus: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(PiHoleControlTheme.dimens.padding.dialogContent),
        verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)
    ) {
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = PiHoleControlTheme.dimens.padding.itemContentLarge),
            text = stringResource(R.string.status_disable_dialog_title),
            style = MaterialTheme.typography.headlineSmall
        )
        DisableDurationButtons(
            durationChoice = durationChoice,
            onDurationChoiceChange = onDurationChoiceChange
        )
        AnimatedVisibility(visible = durationChoice is DisableDurationChoice.Custom) {
            val customChoice = durationChoice as? DisableDurationChoice.Custom ?: DisableDurationChoice.Custom()
            CustomTimePicker(
                currentHours = customChoice.hoursText,
                currentMinutes = customChoice.minutesText,
                onHoursChange = { onDurationChoiceChange(customChoice.copy(hoursText = it)) },
                onMinutesChange = { onDurationChoiceChange(customChoice.copy(minutesText = it)) }
            )
        }
        DurationSummary(durationChoice)
        BlockingTargetsText(targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = PiHoleControlTheme.dimens.padding.itemContentXLarge),
            horizontalArrangement = Arrangement.spacedBy(
                PiHoleControlTheme.dimens.padding.itemContent,
                Alignment.End
            )
        ) {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.all_btn_cancel))
            }
            TextButton(
                onClick = onDisableStatus,
                enabled = durationChoice.duration != null
            ) {
                Text(text = stringResource(R.string.all_btn_confirm))
            }
        }
    }
}

@Composable
private fun DisableDurationButtons(
    durationChoice: DisableDurationChoice,
    onDurationChoiceChange: (DisableDurationChoice) -> Unit
) {
    DisableDurationPreset.entries.chunked(2).forEach { presetsInRow ->
        Row(horizontalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)) {
            presetsInRow.forEach { preset ->
                val presetChoice = DisableDurationChoice.Preset(preset)
                DisableDurationButton(
                    text = stringResource(preset.labelResId),
                    isSelected = durationChoice == presetChoice,
                    onClick = { onDurationChoiceChange(presetChoice) },
                    modifier = Modifier.weight(PiHoleControlTheme.dimens.weight.full)
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)) {
        DisableDurationButton(
            text = stringResource(R.string.status_disable_btn_indefinite),
            isSelected = durationChoice == DisableDurationChoice.Indefinite,
            onClick = { onDurationChoiceChange(DisableDurationChoice.Indefinite) },
            modifier = Modifier.weight(PiHoleControlTheme.dimens.weight.full)
        )
        DisableDurationButton(
            text = stringResource(R.string.status_disable_btn_custom),
            isSelected = durationChoice is DisableDurationChoice.Custom,
            onClick = {
                if (durationChoice !is DisableDurationChoice.Custom) {
                    onDurationChoiceChange(DisableDurationChoice.Custom())
                }
            },
            modifier = Modifier.weight(PiHoleControlTheme.dimens.weight.full)
        )
    }
}

@Composable
private fun DurationSummary(durationChoice: DisableDurationChoice) {
    val duration = durationChoice.duration
    val isInvalid = durationChoice is DisableDurationChoice.Custom && !durationChoice.isBlank && duration == null
    Text(
        text = when {
            durationChoice == DisableDurationChoice.None -> stringResource(R.string.status_disable_summary_none)
            duration == null -> stringResource(R.string.status_disable_summary_custom_invalid)
            duration.isInfinite() -> stringResource(R.string.status_disable_summary_indefinite)
            else -> stringResource(R.string.status_disable_summary_duration, duration.inWords())
        },
        color = if (isInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
}

@Composable
private fun Duration.inWords(): String = toComponents { hours, minutes, seconds, _ ->
    listOf(
        R.plurals.duration_hours to hours.toInt(),
        R.plurals.duration_minutes to minutes,
        R.plurals.duration_seconds to seconds
    )
        .filter { (_, amount) -> amount > 0 }
        .map { (unitResId, amount) -> pluralStringResource(unitResId, amount, amount) }
        .joinToString(separator = " ")
}

@ThemePreview
@Composable
private fun DisableStatusDialogPreview() {
    PiHoleControlTheme {
        DisableStatusDialog(
            targets = listOf(ConnectionEntity.default),
            durationChoice = DisableDurationChoice.Preset(DisableDurationPreset.OneMinute),
            onDurationChoiceChange = {},
            onDisableStatus = {},
            onDismissDialog = {}
        )
    }
}
