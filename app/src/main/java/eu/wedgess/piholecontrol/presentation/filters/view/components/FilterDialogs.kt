package eu.wedgess.piholecontrol.presentation.filters.view.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.common.components.AlertMessageDialog
import eu.wedgess.piholecontrol.presentation.common.components.NotDeletedDialog
import eu.wedgess.piholecontrol.presentation.filters.FiltersContract
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.filters.view.components.dialogs.DisplayFilterRuleDetailsDialog
import eu.wedgess.piholecontrol.presentation.filters.view.components.dialogs.FilterRuleFormDialog

@Composable
fun FilterDialogs(
    dialogType: FilterDialogType,
    onEvent: (FiltersContract.Event) -> Unit
) {
    val onDismiss = { onEvent(FiltersContract.Event.OnDismissDialog) }

    when (dialogType) {
        FilterDialogType.None -> Unit
        is FilterDialogType.RuleForm -> FilterRuleFormDialog(form = dialogType, onEvent = onEvent)

        is FilterDialogType.ShowFilterRuleInfo -> DisplayFilterRuleDetailsDialog(
            filterRule = dialogType.filterRule,
            groups = dialogType.groups,
            onEdit = { onEvent(FiltersContract.Event.OnEditFilterRuleClick(it)) },
            onDelete = { onEvent(FiltersContract.Event.OnDeleteFilterRuleClick(it)) },
            onDismissRequest = onDismiss
        )

        is FilterDialogType.OnConfirmFilterDelete -> AlertMessageDialog(
            titleText = stringResource(id = R.string.delete_filter_dialog_title),
            messageText = stringResource(
                id = R.string.delete_filter_dialog_message,
                dialogType.filterRule.domain,
                dialogType.filterRule.connection.name
            ),
            confirmText = stringResource(id = R.string.delete_filter_dialog_confirm_btn),
            dismissText = stringResource(id = R.string.delete_filter_dialog_cancel_btn),
            onConfirm = { onEvent(FiltersContract.Event.OnDeleteFilterRuleConfirmed) },
            onDismiss = onDismiss
        )

        is FilterDialogType.SelectedRulesNotDeleted ->
            NotDeletedDialog(dialogType.piHole, dialogType.domains, onDismiss)

        is FilterDialogType.OnConfirmSelectedFiltersDelete -> AlertMessageDialog(
            titleText = stringResource(id = R.string.delete_selected_filters_dialog_title),
            messageText = stringResource(
                id = R.string.delete_selected_filters_dialog_message,
                dialogType.rules.size,
                dialogType.rules.first().connection.name
            ),
            confirmText = stringResource(id = R.string.delete_selected_filters_dialog_confirm_btn),
            dismissText = stringResource(id = R.string.delete_filter_dialog_cancel_btn),
            onConfirm = { onEvent(FiltersContract.Event.OnDeleteSelectedFilterRulesConfirmed) },
            onDismiss = onDismiss
        )
    }
}
