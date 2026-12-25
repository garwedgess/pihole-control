package eu.wedgess.piholecontrol.presentation.settings.view.components.dialogs

import androidx.compose.runtime.Composable
import eu.wedgess.piholecontrol.presentation.settings.SettingsContract
import eu.wedgess.piholecontrol.presentation.settings.model.SettingsDialogType

@Composable
fun SettingsDialog(dialogType: SettingsDialogType, onEvent: (SettingsContract.Event) -> Unit) {
    when (dialogType) {
        SettingsDialogType.None -> Unit
        is SettingsDialogType.RefreshInterval -> RefreshIntervalDialog(
            secondsText = dialogType.secondsText,
            canConfirm = dialogType.intervalMillis != null,
            onSecondsTextChange = { onEvent(SettingsContract.Event.OnRefreshIntervalTextChanged(it)) },
            onConfirm = { onEvent(SettingsContract.Event.OnRefreshIntervalConfirmed) },
            onDismiss = { onEvent(SettingsContract.Event.OnDismissDialog) }
        )
    }
}
