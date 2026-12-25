package eu.wedgess.piholecontrol.presentation.connections.modify.view.components.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.common.components.AlertMessageDialog
import eu.wedgess.piholecontrol.presentation.common.components.LoadingDialog
import eu.wedgess.piholecontrol.presentation.connections.modify.ModifyConnectionsContract
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType

@Composable
fun ModifyConnectionDialogs(
    dialogType: ModifyConnectionDialogType,
    onEvent: (ModifyConnectionsContract.Event) -> Unit
) {
    when (dialogType) {
        ModifyConnectionDialogType.None -> Unit

        ModifyConnectionDialogType.ConfirmDeleteClearTextPasswords -> AlertMessageDialog(
            titleText = stringResource(R.string.connection_delete_old_title),
            messageText = stringResource(R.string.connection_delete_old_message),
            dismissText = stringResource(R.string.all_btn_cancel),
            onDismiss = { onEvent(ModifyConnectionsContract.Event.OnDismissDialog) },
            confirmText = stringResource(R.string.connection_credentials_delete_old),
            onConfirm = { onEvent(ModifyConnectionsContract.Event.DeleteClearTextPasswordsConfirmed) }
        )

        ModifyConnectionDialogType.FailedToDeleteClearTextPasswords -> AlertMessageDialog(
            titleText = stringResource(R.string.connection_delete_old_failed_title),
            messageText = stringResource(R.string.connection_delete_old_failed_message),
            dismissText = stringResource(R.string.all_btn_cancel),
            onDismiss = { onEvent(ModifyConnectionsContract.Event.OnDismissDialog) },
            confirmText = stringResource(R.string.all_btn_retry),
            onConfirm = { onEvent(ModifyConnectionsContract.Event.DeleteClearTextPasswordsConfirmed) }
        )

        is ModifyConnectionDialogType.CertificateReview -> CertificateReviewDialog(
            review = dialogType,
            onDismiss = { onEvent(ModifyConnectionsContract.Event.OnDismissDialog) },
            onTrust = { onEvent(ModifyConnectionsContract.Event.OnCertificateApproved(it)) }
        )

        is ModifyConnectionDialogType.FailedToSaveConnection -> if (dialogType.offersCertificate) {
            AlertMessageDialog(
                titleText = stringResource(R.string.connection_dialog_title_saving_failed),
                messageText = dialogType.message.asString(),
                dismissText = stringResource(R.string.all_btn_cancel),
                onDismiss = { onEvent(ModifyConnectionsContract.Event.OnDismissDialog) },
                confirmText = stringResource(R.string.certificate_btn_view),
                onConfirm = { onEvent(ModifyConnectionsContract.Event.InspectCertificate) }
            )
        } else {
            AlertMessageDialog(
                titleText = stringResource(R.string.connection_dialog_title_saving_failed),
                messageText = dialogType.message.asString(),
                dismissText = stringResource(R.string.all_btn_cancel),
                onDismiss = { onEvent(ModifyConnectionsContract.Event.OnDismissDialog) },
                confirmText = stringResource(R.string.all_btn_retry).takeIf { dialogType.canRetry },
                onConfirm = { onEvent(ModifyConnectionsContract.Event.SaveConnection) }
            )
        }

        is ModifyConnectionDialogType.LoadingDialog -> LoadingDialog(
            message = dialogType.message.asString(),
            cancelText = stringResource(R.string.all_btn_cancel),
            onDismiss = { onEvent(ModifyConnectionsContract.Event.OnDismissDialog) }
        )
    }
}
