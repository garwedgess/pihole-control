package eu.wedgess.piholecontrol.presentation.filters.view.components.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.presentation.common.components.DropdownTextField
import eu.wedgess.piholecontrol.presentation.common.components.ProblemText
import eu.wedgess.piholecontrol.presentation.compose.ThemePreviewWithBackground
import eu.wedgess.piholecontrol.presentation.filters.FiltersContract
import eu.wedgess.piholecontrol.presentation.filters.extensions.displayName
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.filters.model.FilterRuleDraft
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@Composable
fun FilterRuleFormDialog(
    form: FilterDialogType.RuleForm,
    onEvent: (FiltersContract.Event) -> Unit
) {
    Dialog(onDismissRequest = { onEvent(FiltersContract.Event.OnDismissDialog) }) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(PiHoleControlTheme.dimens.size.cornerRadiusLarge)
        ) {
            FilterRuleForm(form, domainFocus = focusRequester, onEvent = onEvent)
        }
    }
}

/** The content without its dialog, because tests cannot render a labelled text field in a dialog. */
@Composable
fun FilterRuleForm(
    form: FilterDialogType.RuleForm,
    domainFocus: FocusRequester,
    onEvent: (FiltersContract.Event) -> Unit
) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(PiHoleControlTheme.dimens.padding.dialogContent),
        verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)
    ) {
        FormTitle(form)
        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(domainFocus),
            label = { Text(stringResource(R.string.filters_add_rule_dialog_label_domain)) },
            value = form.draft.domain,
            enabled = !form.isSaving,
            singleLine = true,
            onValueChange = { onEvent(FiltersContract.Event.OnFilterRuleDomainChanged(it)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
        )
        GroupsField(form, onEvent)
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.filters_details_dialog_label_comment)) },
            value = form.draft.comment,
            enabled = !form.isSaving,
            singleLine = true,
            onValueChange = { onEvent(FiltersContract.Event.OnFilterRuleCommentChanged(it)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
        )
        if (form.original != null) {
            LabelledCheckbox(
                label = stringResource(R.string.filters_edit_rule_dialog_label_enabled),
                checked = form.draft.enabled,
                enabled = !form.isSaving,
                onCheckedChange = { onEvent(FiltersContract.Event.OnFilterRuleEnabledChanged(it)) }
            )
        }
        LabelledCheckbox(
            label = stringResource(R.string.filters_add_rule_dialog_label_as_regex),
            checked = form.draft.type.isRegex,
            enabled = !form.isSaving,
            onCheckedChange = { onEvent(FiltersContract.Event.OnFilterRuleRegexChanged(it)) }
        )
        form.problem?.let { ProblemText(it.asString()) }
        FormButtons(form, onEvent)
    }
}

@Composable
private fun FormTitle(form: FilterDialogType.RuleForm) {
    Column {
        Text(
            text = stringResource(
                if (form.original == null) {
                    R.string.filters_add_rule_dialog_title
                } else {
                    R.string.filters_edit_rule_dialog_title
                }
            ),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = stringResource(R.string.all_on_pi_hole, form.connection.name),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun GroupsField(
    form: FilterDialogType.RuleForm,
    onEvent: (FiltersContract.Event) -> Unit
) {
    when (val groups = form.groups) {
        RuleGroups.Loading -> Text(stringResource(R.string.filters_groups_loading))

        RuleGroups.Unavailable -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(
                    when {
                        !form.keepsGroups -> R.string.filters_groups_unavailable
                        form.draft.groups.isEmpty() -> R.string.filters_groups_unavailable_none
                        else -> R.string.filters_groups_unavailable_kept
                    }
                )
            )
            TextButton(onClick = { onEvent(FiltersContract.Event.OnRetryLoadingGroups) }) {
                Text(stringResource(R.string.all_btn_retry))
            }
        }

        is RuleGroups.Loaded -> Column {
            val names = groups.groups.associateWith { it.displayName() }
            DropdownTextField(
                selectedValues = form.chosenGroups.toSet(),
                options = groups.groups,
                label = stringResource(R.string.filters_dialog_label_group),
                onValueChange = { onEvent(FiltersContract.Event.OnFilterRuleGroupsChanged(it)) },
                valueFormatter = { names.getValue(it) },
                enabled = !form.isSaving,
                multiSelect = true
            )
            when {
                form.chosenGroups.isEmpty() -> ProblemText(stringResource(R.string.filters_groups_none_chosen))
                form.chosenGroups.none { it.enabled } -> ProblemText(stringResource(R.string.filters_groups_all_off))
            }
        }
    }
}

@Composable
private fun LabelledCheckbox(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .minimumInteractiveComponentSize(),
        horizontalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Checkbox(checked = checked, enabled = enabled, onCheckedChange = null)
    }
}

@Composable
private fun FormButtons(
    form: FilterDialogType.RuleForm,
    onEvent: (FiltersContract.Event) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        TextButton(onClick = { onEvent(FiltersContract.Event.OnDismissDialog) }) {
            Text(stringResource(R.string.all_btn_cancel))
        }
        TextButton(
            enabled = form.canConfirm,
            onClick = { onEvent(FiltersContract.Event.OnRuleFormConfirmed) }
        ) {
            Text(
                stringResource(
                    when {
                        form.isSaving -> R.string.all_msg_saving
                        form.original == null -> R.string.filters_add_rule_dialog_btn_add
                        else -> R.string.filters_edit_rule_dialog_btn_update
                    }
                )
            )
        }
    }
}

@ThemePreviewWithBackground
@Composable
private fun FilterRuleFormDialogPreview() {
    PiHoleControlTheme {
        FilterRuleFormDialog(
            form = FilterDialogType.RuleForm(
                connection = ConnectionEntity.default,
                draft = FilterRuleDraft(type = FilterRuleTypeEntity.DENY)
            ),
            onEvent = {}
        )
    }
}
