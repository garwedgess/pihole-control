package eu.wedgess.piholecontrol.presentation.app.view.components.dialog

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.app.AppContract
import eu.wedgess.piholecontrol.presentation.app.model.AppDialogType
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator
import eu.wedgess.piholecontrol.presentation.app.view.components.description
import eu.wedgess.piholecontrol.presentation.app.view.components.textId
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

/** Offers both changes by name. Each of them asks for its own confirmation. */
@Composable
fun BlockingStatusUnconfirmedDialog(
    dialog: AppDialogType.BlockingStatusUnconfirmed,
    onEvent: (AppContract.Event) -> Unit,
    onEditConnection: (ConnectionEntity) -> Unit
) {
    val onDismiss = { onEvent(AppContract.Event.DismissDialog) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(dialog.indicator.reason.textId)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)) {
                Text(
                    stringResource(
                        when (dialog.indicator.reason) {
                            BlockingIndicator.Reason.SignInNeeded -> R.string.blocking_sign_in_message
                            BlockingIndicator.Reason.CertificateNeeded -> R.string.blocking_certificate_message
                            else -> R.string.blocking_unconfirmed_message
                        },
                        dialog.connection.name
                    )
                )
                dialog.indicator.lastKnown?.let { Text(it.description()) }
                if (dialog.needsUser && dialog.canChange) {
                    Text(stringResource(R.string.blocking_sign_in_others_message))
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (dialog.needsUser) {
                    DialogButton(R.string.blocking_btn_edit_connection) {
                        onDismiss()
                        onEditConnection(dialog.connection)
                    }
                    DialogButton(R.string.all_btn_retry) { onEvent(AppContract.Event.RetrySignIn) }
                }
                if (dialog.canChange) {
                    DialogButton(R.string.blocking_btn_enable) {
                        onEvent(AppContract.Event.ShowEnabledStatusDialog)
                    }
                    DialogButton(R.string.blocking_btn_disable) {
                        onEvent(AppContract.Event.ShowDisabledStatusDialog)
                    }
                }
                DialogButton(R.string.all_btn_cancel, onDismiss)
            }
        }
    )
}

@Composable
private fun DialogButton(@StringRes textId: Int, onClick: () -> Unit) =
    TextButton(onClick = onClick) { Text(stringResource(textId)) }

@ThemePreview
@Composable
private fun BlockingStatusUnconfirmedDialogPreview() {
    PiHoleControlTheme {
        BlockingStatusUnconfirmedDialog(
            dialog = AppDialogType.BlockingStatusUnconfirmed(
                connection = ConnectionEntity.default,
                indicator = BlockingIndicator.Unconfirmed(BlockingIndicator.Reason.Unavailable),
                canChange = true
            ),
            onEvent = {},
            onEditConnection = {}
        )
    }
}
