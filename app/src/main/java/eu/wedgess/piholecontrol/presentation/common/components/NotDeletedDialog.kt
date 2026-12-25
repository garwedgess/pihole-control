package eu.wedgess.piholecontrol.presentation.common.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R

/** Names what a deletion of several items left behind. */
@Composable
fun NotDeletedDialog(piHole: String, names: List<String>, onDismiss: () -> Unit) {
    AlertMessageDialog(
        titleText = stringResource(R.string.not_deleted_title),
        messageText = stringResource(R.string.not_deleted_message, piHole, names.sorted().joinToString("\n")),
        dismissText = stringResource(R.string.all_btn_close),
        onDismiss = onDismiss
    )
}
