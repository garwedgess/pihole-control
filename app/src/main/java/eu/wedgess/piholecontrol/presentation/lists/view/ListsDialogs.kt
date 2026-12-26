package eu.wedgess.piholecontrol.presentation.lists.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.presentation.common.components.AlertMessageDialog
import eu.wedgess.piholecontrol.presentation.common.components.DropdownTextField
import eu.wedgess.piholecontrol.presentation.common.components.ProblemText
import eu.wedgess.piholecontrol.presentation.filters.extensions.displayName
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.lists.ListsContract
import eu.wedgess.piholecontrol.presentation.lists.ListsContract.Dialog
import eu.wedgess.piholecontrol.presentation.lists.ListsContract.Event
import eu.wedgess.piholecontrol.presentation.management.FormDialog
import eu.wedgess.piholecontrol.presentation.management.LabelledCheckbox
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@Composable
fun ListsDialogs(dialog: Dialog, onEvent: (ListsContract.Event) -> Unit) {
    val onDismiss = { onEvent(Event.OnDismissDialog) }
    when (dialog) {
        is Dialog.Form -> FormDialog(onDismiss) { ListForm(dialog, onEvent) }

        is Dialog.ConfirmDelete -> AlertMessageDialog(
            titleText = stringResource(R.string.lists_delete_title),
            messageText = stringResource(R.string.lists_delete_message, dialog.list.address, dialog.connection.name),
            dismissText = stringResource(R.string.all_btn_cancel),
            confirmText = stringResource(R.string.lists_btn_delete),
            onDismiss = onDismiss,
            onConfirm = { onEvent(Event.OnDeleteConfirmed) }
        )

        Dialog.None -> Unit
    }
}

/** The content without its dialog, because tests cannot render a labelled text field in a dialog. */
@Composable
fun ListForm(form: Dialog.Form, onEvent: (ListsContract.Event) -> Unit) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(PiHoleControlTheme.dimens.padding.dialogContent),
        verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)
    ) {
        Text(text = stringResource(form.title), style = MaterialTheme.typography.headlineSmall)
        Text(
            text = stringResource(R.string.all_on_pi_hole, form.connection.name),
            style = MaterialTheme.typography.bodyMedium
        )
        AddressField(form, onEvent)
        ListGroupsField(form, onEvent)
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
        ListFormButtons(form, onEvent)
    }
}

/** A new list is typed. An existing one keeps its address, which is shown in full so that it can be copied. */
@Composable
private fun AddressField(form: Dialog.Form, onEvent: (ListsContract.Event) -> Unit) {
    val original = form.original
    if (original == null) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.lists_label_address)) },
            supportingText = { Text(stringResource(R.string.lists_address_hint)) },
            value = form.address,
            enabled = !form.isSaving,
            onValueChange = { onEvent(Event.OnAddressChanged(it)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
        )
    } else {
        SelectionContainer { Text(original.address, style = MaterialTheme.typography.bodyLarge) }
        Text(original.downloadText(), style = MaterialTheme.typography.bodySmall)
        if (original.invalidDomains > 0) {
            Text(
                text = stringResource(R.string.lists_invalid_lines, original.invalidDomains),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun ListGroupsField(form: Dialog.Form, onEvent: (ListsContract.Event) -> Unit) {
    when (val groups = form.groups) {
        RuleGroups.Loading -> Text(stringResource(R.string.filters_groups_loading))

        RuleGroups.Unavailable -> Row {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(
                    if (form.original == null) R.string.lists_groups_unavailable_new else R.string.lists_groups_kept
                )
            )
            TextButton(onClick = { onEvent(Event.OnRetryLoadingGroups) }) {
                Text(stringResource(R.string.all_btn_retry))
            }
        }

        is RuleGroups.Loaded -> Column {
            val names = groups.groups.associateWith { it.displayName() }
            DropdownTextField(
                selectedValues = form.chosenGroups.toSet(),
                options = groups.groups,
                label = stringResource(R.string.filters_dialog_label_group),
                onValueChange = { onEvent(Event.OnGroupsChanged(it)) },
                valueFormatter = { names.getValue(it) },
                enabled = !form.isSaving,
                multiSelect = true
            )
            when {
                form.chosenGroups.isEmpty() -> ProblemText(stringResource(R.string.lists_groups_none_chosen))
                form.chosenGroups.none { it.enabled } -> ProblemText(stringResource(R.string.lists_groups_all_off))
            }
        }
    }
}

@Composable
private fun ListFormButtons(form: Dialog.Form, onEvent: (ListsContract.Event) -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        if (form.original != null && !form.isSaving) {
            TextButton(onClick = { onEvent(Event.OnDeleteClick) }) {
                Text(stringResource(R.string.lists_btn_delete), color = MaterialTheme.colorScheme.error)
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

private val Dialog.Form.title: Int
    get() = when {
        original == null -> type.addTitle
        type == AdlistType.BLOCK -> R.string.lists_edit_block_title
        else -> R.string.lists_edit_allow_title
    }
