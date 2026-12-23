package eu.wedgess.piholecontrol.presentation.app.view.components.dialog

import androidx.compose.runtime.Composable
import eu.wedgess.piholecontrol.presentation.app.AppContract
import eu.wedgess.piholecontrol.presentation.app.model.AppDialogType

@Composable
fun AppDialogs(dialogType: AppDialogType, onEvent: (AppContract.Event) -> Unit) {
    when (dialogType) {
        AppDialogType.None -> Unit
        AppDialogType.EnableAdBlocking -> EnableStatusDialog(
            onEnabledStatus = { onEvent(AppContract.Event.SetEnabledStatus) },
            onDismiss = { onEvent(AppContract.Event.DismissDialog) }
        )

        is AppDialogType.DisableAdBlocking -> DisableStatusDialog(
            durationChoice = dialogType.durationChoice,
            onDurationChoiceChange = { onEvent(AppContract.Event.ChangeDisableDuration(it)) },
            onDisableStatus = { onEvent(AppContract.Event.SetDisabledStatus) },
            onDismissDialog = { onEvent(AppContract.Event.DismissDialog) }
        )
    }
}
