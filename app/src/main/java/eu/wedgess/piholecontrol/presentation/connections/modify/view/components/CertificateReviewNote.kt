package eu.wedgess.piholecontrol.presentation.connections.modify.view.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.presentation.connections.modify.ModifyConnectionsContract
import eu.wedgess.piholecontrol.presentation.connections.modify.model.toFingerprintLines

/**
 * What is about to change with the certificate, or what still has to. An approval that is not saved yet is shown here,
 * so that it can be seen without opening the advanced settings.
 */
@Composable
fun CertificateNotes(
    uiState: ModifyConnectionsContract.UiState,
    onEvent: (ModifyConnectionsContract.Event) -> Unit
) {
    val approved = uiState.input.approvedFingerprint
    val savedTrust = uiState.currentConnection?.certificateTrust
    when {
        approved != null && savedTrust != CertificateTrust.Approved(approved) -> Column {
            Text(stringResource(R.string.certificate_only_approved), style = MaterialTheme.typography.bodyMedium)
            Text(approved.toFingerprintLines(), fontFamily = FontFamily.Monospace)
        }

        approved == null && uiState.currentConnection?.needsCertificateReview == true -> CertificateReviewNote(
            canInspect = uiState.canInspectCertificate,
            onInspect = { onEvent(ModifyConnectionsContract.Event.InspectCertificate) }
        )
    }
}

/** For a connection that used to accept any certificate. */
@Composable
private fun CertificateReviewNote(canInspect: Boolean, onInspect: () -> Unit) {
    Column {
        Text(stringResource(R.string.certificate_note_trust_all_removed), style = MaterialTheme.typography.bodyMedium)
        TextButton(enabled = canInspect, onClick = onInspect) {
            Text(stringResource(R.string.certificate_btn_view))
        }
    }
}
