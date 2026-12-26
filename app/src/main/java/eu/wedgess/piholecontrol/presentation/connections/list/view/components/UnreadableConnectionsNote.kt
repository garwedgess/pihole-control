package eu.wedgess.piholecontrol.presentation.connections.list.view.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.common.components.AlertMessageDialog
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

/** Says that saved connections are damaged, and removes them after asking. */
@Composable
fun UnreadableConnectionsNote(count: Int, onRemove: () -> Unit) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(PiHoleControlTheme.dimens.padding.screenContent)) {
        Text(
            text = pluralStringResource(R.plurals.connections_unreadable, count, count),
            color = MaterialTheme.colorScheme.error
        )
        TextButton(onClick = { isAsking = true }) {
            Text(stringResource(R.string.connections_unreadable_remove))
        }
    }
    if (isAsking) {
        AlertMessageDialog(
            titleText = stringResource(R.string.connections_unreadable_remove),
            messageText = stringResource(R.string.connections_unreadable_remove_message),
            dismissText = stringResource(R.string.all_btn_cancel),
            onDismiss = { isAsking = false },
            confirmText = stringResource(R.string.connections_unreadable_confirm),
            onConfirm = {
                isAsking = false
                onRemove()
            }
        )
    }
}
