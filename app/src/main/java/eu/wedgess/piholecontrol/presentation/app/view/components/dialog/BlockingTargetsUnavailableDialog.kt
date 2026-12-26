package eu.wedgess.piholecontrol.presentation.app.view.components.dialog

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

/** @param selectedConnection the Pi-hole that can be changed on its own, or null when none is configured. */
@Composable
fun BlockingTargetsUnavailableDialog(
    selectedConnection: ConnectionEntity?,
    onRetry: () -> Unit,
    onChooseSelectedConnection: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.status_change_targets_unavailable_title)) },
        text = {
            Text(
                if (selectedConnection == null) {
                    stringResource(R.string.status_change_targets_empty_message)
                } else {
                    stringResource(R.string.status_change_targets_unavailable_message, selectedConnection.name)
                }
            )
        },
        confirmButton = {
            if (selectedConnection != null) {
                TextButton(onClick = onChooseSelectedConnection) {
                    Text(stringResource(R.string.status_change_btn_only_selected, selectedConnection.name))
                }
                TextButton(onClick = onRetry) { Text(stringResource(R.string.all_btn_retry)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(if (selectedConnection == null) R.string.all_btn_close else R.string.all_btn_cancel)
                )
            }
        }
    )
}

@ThemePreview
@Composable
private fun BlockingTargetsUnavailableDialogPreview() {
    PiHoleControlTheme {
        BlockingTargetsUnavailableDialog(
            selectedConnection = ConnectionEntity.default,
            onRetry = {},
            onChooseSelectedConnection = {},
            onDismiss = {}
        )
    }
}
