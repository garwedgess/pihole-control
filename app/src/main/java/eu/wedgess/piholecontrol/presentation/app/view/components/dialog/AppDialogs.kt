package eu.wedgess.piholecontrol.presentation.app.view.components.dialog

import androidx.compose.runtime.Composable
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.app.AppContract
import eu.wedgess.piholecontrol.presentation.app.model.AppDialogType

@Composable
fun AppDialogs(
    dialogType: AppDialogType,
    onEvent: (AppContract.Event) -> Unit,
    onEditConnection: (ConnectionEntity) -> Unit
) {
    when (dialogType) {
        AppDialogType.None -> Unit
        is AppDialogType.EnableAdBlocking -> EnableStatusDialog(
            targets = dialogType.targets,
            onEnabledStatus = { onEvent(AppContract.Event.SetEnabledStatus) },
            onDismiss = { onEvent(AppContract.Event.DismissDialog) }
        )

        is AppDialogType.DisableAdBlocking -> DisableStatusDialog(
            targets = dialogType.targets,
            durationChoice = dialogType.durationChoice,
            onDurationChoiceChange = { onEvent(AppContract.Event.ChangeDisableDuration(it)) },
            onDisableStatus = { onEvent(AppContract.Event.SetDisabledStatus) },
            onDismissDialog = { onEvent(AppContract.Event.DismissDialog) }
        )

        is AppDialogType.BlockingStatusUnconfirmed -> BlockingStatusUnconfirmedDialog(
            dialog = dialogType,
            onEvent = onEvent,
            onEditConnection = onEditConnection
        )

        is AppDialogType.BlockingTargetsUnavailable -> BlockingTargetsUnavailableDialog(
            selectedConnection = dialogType.selectedConnection,
            onRetry = { onEvent(AppContract.Event.RetryLoadingBlockingTargets) },
            onChooseSelectedConnection = { onEvent(AppContract.Event.ChooseSelectedConnectionOnly) },
            onDismiss = { onEvent(AppContract.Event.DismissDialog) }
        )

        is AppDialogType.BlockingChangeProgress -> BlockingChangeDialog(
            progress = dialogType,
            onCancel = { onEvent(AppContract.Event.CancelBlockingChange) },
            onRetry = { onEvent(AppContract.Event.RetryBlockingChange) },
            onDismiss = { onEvent(AppContract.Event.DismissDialog) }
        )
    }
}
