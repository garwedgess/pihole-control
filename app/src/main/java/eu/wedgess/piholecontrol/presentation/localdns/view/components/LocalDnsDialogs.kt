package eu.wedgess.piholecontrol.presentation.localdns.view.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.common.components.AlertMessageDialog
import eu.wedgess.piholecontrol.presentation.common.components.NotDeletedDialog
import eu.wedgess.piholecontrol.presentation.common.components.ProblemText
import eu.wedgess.piholecontrol.presentation.localdns.LocalDnsContract
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsDialogType
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsRecordInfo
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@Composable
fun LocalDnsDialogs(
    dialogType: LocalDnsDialogType,
    onEvent: (LocalDnsContract.Event) -> Unit
) {
    val onDismiss = { onEvent(LocalDnsContract.Event.OnDismissDialog) }

    when (dialogType) {
        is LocalDnsDialogType.RecordForm -> LocalDnsRecordFormDialog(
            form = dialogType,
            onIpAddressChange = { onEvent(LocalDnsContract.Event.OnLocalDnsRecordIpAddressChanged(it)) },
            onDomainChange = { onEvent(LocalDnsContract.Event.OnLocalDnsRecordDomainChanged(it)) },
            onConfirmClick = { onEvent(LocalDnsContract.Event.OnRecordFormConfirmed) },
            onDismissRequest = onDismiss
        )
        is LocalDnsDialogType.ShowLocalDnsRecordInfo -> LocalDnsRecordDetailsDialog(
            record = dialogType.record,
            onEditClick = { onEvent(LocalDnsContract.Event.OnEditLocalDnsRecordClick(it)) },
            onDeleteClick = { onEvent(LocalDnsContract.Event.OnDeleteLocalDnsRecordClick(it)) },
            onDismissRequest = onDismiss
        )
        is LocalDnsDialogType.ConfirmDeleteLocalDnsRecord -> AlertMessageDialog(
            titleText = stringResource(R.string.local_dns_delete_dialog_title),
            messageText = stringResource(
                R.string.local_dns_delete_dialog_message,
                dialogType.record.domain,
                dialogType.record.connection.name
            ),
            dismissText = stringResource(R.string.all_btn_cancel),
            confirmText = stringResource(R.string.local_dns_details_dialog_btn_delete),
            onDismiss = onDismiss,
            onConfirm = { onEvent(LocalDnsContract.Event.OnDeleteLocalDnsRecordConfirmed) }
        )
        is LocalDnsDialogType.ConfirmDeleteSelectedLocalDnsRecords -> AlertMessageDialog(
            titleText = stringResource(R.string.local_dns_delete_selected_dialog_title),
            messageText = stringResource(
                R.string.local_dns_delete_selected_dialog_message,
                dialogType.records.size,
                dialogType.records.first().connection.name
            ),
            dismissText = stringResource(R.string.all_btn_cancel),
            confirmText = stringResource(R.string.local_dns_details_dialog_btn_delete),
            onDismiss = onDismiss,
            onConfirm = { onEvent(LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsConfirmed) }
        )
        is LocalDnsDialogType.SelectedRecordsNotDeleted ->
            NotDeletedDialog(dialogType.piHole, dialogType.records) { onEvent(LocalDnsContract.Event.OnDismissDialog) }

        LocalDnsDialogType.None -> Unit
    }
}

@Composable
private fun LocalDnsRecordFormDialog(
    form: LocalDnsDialogType.RecordForm,
    onIpAddressChange: (String) -> Unit,
    onDomainChange: (String) -> Unit,
    onConfirmClick: () -> Unit,
    onDismissRequest: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                stringResource(
                    if (form.original == null) {
                        R.string.local_dns_add_dialog_title
                    } else {
                        R.string.local_dns_edit_dialog_title
                    }
                )
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(
                    PiHoleControlTheme.dimens.padding.itemContent
                )
            ) {
                Text(stringResource(R.string.all_on_pi_hole, form.connection.name))
                OutlinedTextField(
                    value = form.draft.ipAddress,
                    enabled = !form.isSaving,
                    onValueChange = onIpAddressChange,
                    label = { Text(stringResource(R.string.local_dns_label_ip_address)) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Uri
                    )
                )
                OutlinedTextField(
                    value = form.draft.domain,
                    enabled = !form.isSaving,
                    onValueChange = onDomainChange,
                    label = { Text(stringResource(R.string.local_dns_label_domain)) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Uri
                    )
                )
                form.problem?.let { ProblemText(it.asString()) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmClick,
                enabled = form.canConfirm
            ) {
                Text(
                    stringResource(
                        when {
                            form.isSaving -> R.string.all_msg_saving
                            form.original == null -> R.string.local_dns_add_dialog_btn_add
                            else -> R.string.local_dns_edit_dialog_btn_update
                        }
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.all_btn_cancel))
            }
        }
    )
}

@Composable
private fun LocalDnsRecordDetailsDialog(
    record: LocalDnsRecordInfo,
    onEditClick: (LocalDnsRecordInfo) -> Unit,
    onDeleteClick: (LocalDnsRecordInfo) -> Unit,
    onDismissRequest: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.local_dns_details_dialog_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(
                    PiHoleControlTheme.dimens.padding.itemContentSmall
                )
            ) {
                DetailText(
                    label = stringResource(R.string.all_label_pi_hole),
                    value = record.connection.name
                )
                DetailText(
                    label = stringResource(R.string.local_dns_label_domain),
                    value = record.domain
                )
                DetailText(
                    label = stringResource(R.string.local_dns_label_ip_address),
                    value = record.ipAddress
                )
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(
                    PiHoleControlTheme.dimens.padding.itemContentXSmall
                )
            ) {
                TextButton(onClick = { onDeleteClick(record) }) {
                    Text(
                        text = stringResource(R.string.local_dns_details_dialog_btn_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                TextButton(onClick = { onEditClick(record) }) {
                    Text(stringResource(R.string.local_dns_details_dialog_btn_edit))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.all_btn_cancel))
            }
        }
    )
}

@Composable
private fun DetailText(label: String, value: String) {
    Column(
        verticalArrangement = Arrangement.spacedBy(
            PiHoleControlTheme.dimens.padding.itemContentXXSmall
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = LocalContentColor.current.copy(
                    alpha = PiHoleControlTheme.dimens.weight.secondaryTextAlpha
                )
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium
            )
        )
    }
}
