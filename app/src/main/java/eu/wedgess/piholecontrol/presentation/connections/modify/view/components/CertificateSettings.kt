package eu.wedgess.piholecontrol.presentation.connections.modify.view.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.connections.modify.ModifyConnectionsContract
import eu.wedgess.piholecontrol.presentation.connections.modify.model.toFingerprintLines
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

/** Which certificates this connection accepts. */
@Composable
fun CertificateSettings(
    uiState: ModifyConnectionsContract.UiState,
    onEvent: (ModifyConnectionsContract.Event) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)) {
        val approved = uiState.input.approvedFingerprint
        if (approved == null) {
            UserAuthoritiesSwitch(uiState.input.trustUserAuthorities) {
                onEvent(ModifyConnectionsContract.Event.OnTrustUserAuthoritiesChanged(it))
            }
        } else {
            Text(stringResource(R.string.certificate_only_approved))
            Text(approved.toFingerprintLines(), fontFamily = FontFamily.Monospace)
            TextButton(onClick = { onEvent(ModifyConnectionsContract.Event.OnCertificateForgotten) }) {
                Text(stringResource(R.string.certificate_btn_forget))
            }
        }
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            enabled = uiState.canInspectCertificate,
            onClick = { onEvent(ModifyConnectionsContract.Event.InspectCertificate) }
        ) {
            Text(stringResource(R.string.certificate_btn_view))
        }
    }
}

@Composable
private fun UserAuthoritiesSwitch(isChecked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isChecked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(PiHoleControlTheme.dimens.weight.full)) {
            Text(stringResource(R.string.certificate_label_user_authorities))
            Text(
                stringResource(R.string.certificate_hint_user_authorities),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = isChecked, onCheckedChange = null)
    }
}
