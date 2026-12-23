package eu.wedgess.piholecontrol.presentation.filters.view.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.presentation.common.components.AlertMessageDialog
import eu.wedgess.piholecontrol.presentation.filters.FiltersContract
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.filters.view.components.dialogs.AddFilterRuleDialog
import eu.wedgess.piholecontrol.presentation.filters.view.components.dialogs.DisplayFilterRuleDetailsDialog
import eu.wedgess.piholecontrol.presentation.filters.view.components.dialogs.EditFilterRuleDialog

@Composable
fun FilterDialogs(
    dialogType: FilterDialogType,
    onEvent: (FiltersContract.Event) -> Unit
) {
    val onDomainChange = { domain: String -> onEvent(FiltersContract.Event.OnFilterRuleDomainChanged(domain)) }
    val onGroupsChange = { groups: Set<GroupEntity> ->
        onEvent(FiltersContract.Event.OnFilterRuleGroupsChanged(groups))
    }
    val onCommentChange = { comment: String -> onEvent(FiltersContract.Event.OnFilterRuleCommentChanged(comment)) }
    val onRegexChange = { isRegex: Boolean -> onEvent(FiltersContract.Event.OnFilterRuleRegexChanged(isRegex)) }
    val onDismiss = { onEvent(FiltersContract.Event.OnDismissDialog) }

    when (dialogType) {
        FilterDialogType.None -> Unit
        is FilterDialogType.AddFilterRule -> AddFilterRuleDialog(
            groups = dialogType.groups,
            draft = dialogType.draft,
            onDomainChange = onDomainChange,
            onGroupsChange = onGroupsChange,
            onCommentChange = onCommentChange,
            onRegexChange = onRegexChange,
            onDismissRequest = onDismiss,
            onConfirmClick = { onEvent(FiltersContract.Event.OnAddFilterRuleConfirmed) }
        )

        is FilterDialogType.EditFilterRule -> EditFilterRuleDialog(
            draft = dialogType.draft,
            groups = dialogType.groups,
            onDomainChange = onDomainChange,
            onGroupsChange = onGroupsChange,
            onCommentChange = onCommentChange,
            onEnabledChange = { onEvent(FiltersContract.Event.OnFilterRuleEnabledChanged(it)) },
            onRegexChange = onRegexChange,
            onDismissRequest = onDismiss,
            onConfirmClick = { onEvent(FiltersContract.Event.OnUpdateFilterRuleConfirmed) }
        )

        is FilterDialogType.ShowFilterRuleInfo -> DisplayFilterRuleDetailsDialog(
            filterRule = dialogType.filterRule,
            onEdit = { onEvent(FiltersContract.Event.OnEditFilterRuleClick(it)) },
            onDelete = { onEvent(FiltersContract.Event.OnDeleteFilterRuleClick(it)) },
            onDismissRequest = onDismiss
        )

        is FilterDialogType.OnConfirmFilterDelete -> AlertMessageDialog(
            titleText = stringResource(id = R.string.delete_filter_dialog_title),
            messageText = stringResource(
                id = R.string.delete_filter_dialog_message,
                dialogType.filterRule.domain
            ),
            confirmText = stringResource(id = R.string.delete_filter_dialog_confirm_btn),
            dismissText = stringResource(id = R.string.delete_filter_dialog_cancel_btn),
            onConfirm = { onEvent(FiltersContract.Event.OnDeleteFilterRuleConfirmed) },
            onDismiss = onDismiss
        )

        is FilterDialogType.OnConfirmSelectedFiltersDelete -> AlertMessageDialog(
            titleText = stringResource(id = R.string.delete_selected_filters_dialog_title),
            messageText = stringResource(
                id = R.string.delete_selected_filters_dialog_message,
                dialogType.count
            ),
            confirmText = stringResource(id = R.string.delete_selected_filters_dialog_confirm_btn),
            dismissText = stringResource(id = R.string.delete_filter_dialog_cancel_btn),
            onConfirm = { onEvent(FiltersContract.Event.OnDeleteSelectedFilterRulesConfirmed) },
            onDismiss = onDismiss
        )
    }
}
