package eu.wedgess.piholecontrol.presentation.settings.view.components.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.RefreshInterval
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.components.TimeTextField
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@Composable
fun RefreshIntervalDialog(
    secondsText: String,
    canConfirm: Boolean,
    onSecondsTextChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = { onDismiss() }) {
        Surface(shape = RoundedCornerShape(PiHoleControlTheme.dimens.size.cornerRadius)) {
            Column(
                Modifier.padding(PiHoleControlTheme.dimens.padding.dialogContent),
                verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)
            ) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    Text(
                        stringResource(R.string.refresh_interval_dialog_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.refresh_interval_dialog_label_seconds),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Normal
                    )
                    TimeTextField(
                        value = secondsText,
                        onValueChange = onSecondsTextChange
                    )
                    Text(
                        modifier = Modifier.padding(top = PiHoleControlTheme.dimens.padding.itemContent),
                        text = stringResource(
                            R.string.refresh_interval_dialog_allowed_range,
                            RefreshInterval.allowedSeconds.first,
                            RefreshInterval.allowedSeconds.last
                        ),
                        color = if (canConfirm || secondsText.isBlank()) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = PiHoleControlTheme.dimens.padding.itemContentXLarge),
                    horizontalArrangement = Arrangement.spacedBy(
                        PiHoleControlTheme.dimens.padding.itemContent,
                        Alignment.End
                    )
                ) {
                    TextButton(onClick = { onDismiss() }) {
                        Text(text = stringResource(R.string.all_btn_cancel))
                    }
                    TextButton(onClick = onConfirm, enabled = canConfirm) {
                        Text(text = stringResource(R.string.all_btn_confirm))
                    }
                }
            }
        }
    }
}

@ThemePreview
@Composable
private fun RefreshIntervalDialogPreview() {
    PiHoleControlTheme {
        RefreshIntervalDialog(
            secondsText = "10",
            canConfirm = true,
            onSecondsTextChange = {},
            onConfirm = {},
            onDismiss = {}
        )
    }
}
