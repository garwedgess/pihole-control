package eu.wedgess.piholecontrol.presentation.filters.view.components.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.presentation.compose.ThemePreviewWithBackground
import eu.wedgess.piholecontrol.presentation.filters.extensions.displayName
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.filters.tab.model.FilterRuleInfo
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@Composable
fun DisplayFilterRuleDetailsDialog(
    filterRule: FilterRuleInfo,
    groups: RuleGroups,
    onEdit: (FilterRuleInfo) -> Unit,
    onDelete: (FilterRuleInfo) -> Unit,
    onDismissRequest: () -> Unit
) {
    Dialog(onDismissRequest = onDismissRequest) {
        DisplayFilterRuleDetailsDialogContent(
            filterRule = filterRule,
            groups = groups,
            onEditClick = onEdit,
            onDeleteClick = onDelete,
            onCloseClick = onDismissRequest
        )
    }
}

@Composable
private fun DisplayFilterRuleDetailsDialogContent(
    filterRule: FilterRuleInfo,
    groups: RuleGroups,
    onEditClick: (FilterRuleInfo) -> Unit,
    onDeleteClick: (FilterRuleInfo) -> Unit,
    onCloseClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(PiHoleControlTheme.dimens.size.cornerRadiusLarge)
    ) {
        Column(
            Modifier.padding(PiHoleControlTheme.dimens.padding.dialogContent),
            verticalArrangement = Arrangement.spacedBy(
                PiHoleControlTheme.dimens.padding.itemContent
            )
        ) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurface
            ) {
                Text(
                    modifier = Modifier.padding(
                        bottom = PiHoleControlTheme.dimens.padding.screenContent
                    ),
                    text = stringResource(R.string.filters_details_dialog_title),
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            FilterDetailsRow(
                icon = Icons.Default.Dns,
                title = stringResource(R.string.all_label_pi_hole),
                value = filterRule.connection.name
            )
            FilterDetailsRow(
                icon = Icons.Default.Domain,
                title = stringResource(R.string.filters_details_dialog_label_domain),
                value = filterRule.domain
            )
            FilterDetailsRow(
                icon = Icons.AutoMirrored.Default.Rule,
                title = stringResource(R.string.filters_details_dialog_label_type),
                value = filterRule.typeTitle
            )
            FilterDetailsRow(
                icon = Icons.Default.Schedule,
                title = stringResource(R.string.filters_details_dialog_label_date_added),
                value = filterRule.dateAdded
            )
            FilterDetailsRow(
                icon = Icons.Default.Update,
                title = stringResource(R.string.filters_details_dialog_label_date_modified),
                value = filterRule.dateModified
            )
            FilterDetailsRow(
                icon = if (filterRule.enabled) Icons.Default.Check else Icons.Default.Close,
                title = stringResource(R.string.filters_details_dialog_label_status),
                value = if (filterRule.enabled) {
                    stringResource(R.string.filters_details_dialog_value_enabled)
                } else {
                    stringResource(R.string.filters_details_dialog_value_disabled)
                }
            )
            FilterDetailsRow(
                icon = Icons.Default.Groups,
                title = stringResource(R.string.filters_dialog_label_group),
                value = filterRule.groupNames(groups)
            )
            FilterDetailsRow(
                icon = Icons.AutoMirrored.Default.Comment,
                title = stringResource(R.string.filters_details_dialog_label_comment),
                value = filterRule.comment.takeIf { it?.isNotBlank() == true }
                    ?: stringResource(R.string.filters_details_dialog_value_no_comment)
            )

            Row(
                Modifier.fillMaxWidth().padding(
                    top = PiHoleControlTheme.dimens.padding.dialogContent
                ),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onCloseClick) { Text(stringResource(id = R.string.all_btn_close)) }
                TextButton(onClick = { onEditClick(filterRule) }) {
                    Text(stringResource(id = R.string.filters_details_dialog_btn_edit))
                }
                TextButton(
                    onClick = { onDeleteClick(filterRule) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(id = R.string.delete_filter_dialog_confirm_btn))
                }
            }
        }
    }
}

@Composable
private fun FilterRuleInfo.groupNames(available: RuleGroups): String = when {
    groups.isEmpty() -> stringResource(R.string.filters_msg_no_group)

    available is RuleGroups.Loaded ->
        available.groups
            .filter { it.id in groups }
            .map { it.displayName() }
            .joinToString()
            .ifEmpty { stringResource(R.string.filters_msg_groups_removed) }

    available is RuleGroups.Unavailable -> stringResource(R.string.filters_groups_unavailable)

    else -> stringResource(R.string.filters_groups_loading)
}

@Composable
private fun FilterDetailsRow(
    icon: ImageVector,
    title: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            PiHoleControlTheme.dimens.padding.screenContent
        )
    ) {
        Icon(
            modifier = Modifier.size(PiHoleControlTheme.dimens.size.defaultIcon),
            imageVector = icon,
            contentDescription = title
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface.copy(
                        alpha = PiHoleControlTheme.dimens.weight.secondaryTextAlpha
                    )
                )
            )
        }
    }
}

@ThemePreviewWithBackground
@Composable
private fun DisplayFilterRuleDetailsDialogPreview() {
    PiHoleControlTheme {
        DisplayFilterRuleDetailsDialog(
            filterRule = FilterRuleInfo(
                connection = ConnectionEntity.default,
                id = 1,
                enabled = true,
                comment = "Some random comment",
                dateAdded = "14-01-2022",
                dateModified = "14-01-2023",
                domain = "google.com",
                groups = emptyList(),
                type = FilterRuleTypeEntity.ALLOW
            ),
            groups = RuleGroups.Loading,
            onEdit = {},
            onDelete = {},
            onDismissRequest = {}
        )
    }
}
