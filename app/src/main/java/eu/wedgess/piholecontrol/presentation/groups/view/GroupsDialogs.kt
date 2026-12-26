package eu.wedgess.piholecontrol.presentation.groups.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.common.components.AlertMessageDialog
import eu.wedgess.piholecontrol.presentation.common.components.ProblemText
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract.Dialog
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract.Event
import eu.wedgess.piholecontrol.presentation.management.FormDialog
import eu.wedgess.piholecontrol.presentation.management.LabelledCheckbox
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@Composable
fun GroupsDialogs(dialog: Dialog, onEvent: (GroupsContract.Event) -> Unit) {
    val onDismiss = { onEvent(Event.OnDismissDialog) }
    when (dialog) {
        is Dialog.Form -> FormDialog(onDismiss) { GroupForm(dialog, onEvent) }

        is Dialog.ConfirmDelete -> AlertMessageDialog(
            titleText = stringResource(R.string.groups_delete_title),
            messageText = stringResource(R.string.groups_delete_message, dialog.group.name, dialog.connection.name),
            dismissText = stringResource(R.string.all_btn_cancel),
            confirmText = stringResource(R.string.groups_btn_delete),
            onDismiss = onDismiss,
            onConfirm = { onEvent(Event.OnDeleteConfirmed) }
        )

        is Dialog.ConfirmDisableDefault -> AlertMessageDialog(
            titleText = stringResource(R.string.groups_disable_default_title, dialog.group.name),
            messageText = stringResource(R.string.groups_disable_default_message, dialog.connection.name),
            dismissText = stringResource(R.string.all_btn_cancel),
            confirmText = stringResource(R.string.groups_btn_turn_off),
            onDismiss = onDismiss,
            onConfirm = { onEvent(Event.OnDisableDefaultConfirmed) }
        )

        Dialog.None -> Unit
    }
}

/** The content without its dialog, because tests cannot render a labelled text field in a dialog. */
@Composable
fun GroupForm(form: Dialog.Form, onEvent: (GroupsContract.Event) -> Unit) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(PiHoleControlTheme.dimens.padding.dialogContent),
        verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)
    ) {
        Text(
            text = stringResource(if (form.original == null) R.string.groups_add_title else R.string.groups_edit_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = stringResource(R.string.all_on_pi_hole, form.connection.name),
            style = MaterialTheme.typography.bodyMedium
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.groups_label_name)) },
            value = form.name,
            enabled = !form.isSaving,
            singleLine = true,
            onValueChange = { onEvent(Event.OnNameChanged(it)) }
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.management_label_comment)) },
            value = form.comment,
            enabled = !form.isSaving,
            singleLine = true,
            onValueChange = { onEvent(Event.OnCommentChanged(it)) }
        )
        LabelledCheckbox(
            label = stringResource(R.string.management_label_enabled),
            checked = form.enabled,
            enabled = !form.isSaving,
            onCheckedChange = { onEvent(Event.OnEnabledChanged(it)) }
        )
        form.problem?.let { ProblemText(it.asString()) }
        GroupFormButtons(form, onEvent)
    }
}

@Composable
private fun GroupFormButtons(form: Dialog.Form, onEvent: (GroupsContract.Event) -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        if (form.canDelete) {
            TextButton(onClick = { onEvent(Event.OnDeleteClick) }) {
                Text(stringResource(R.string.groups_btn_delete), color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { onEvent(Event.OnDismissDialog) }) {
            Text(stringResource(R.string.all_btn_cancel))
        }
        TextButton(enabled = form.canConfirm, onClick = { onEvent(Event.OnFormConfirmed) }) {
            Text(stringResource(if (form.isSaving) R.string.all_msg_saving else R.string.management_btn_save))
        }
    }
}
