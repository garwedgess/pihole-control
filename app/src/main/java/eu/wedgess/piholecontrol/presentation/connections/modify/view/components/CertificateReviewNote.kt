package eu.wedgess.piholecontrol.presentation.connections.modify.view.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R

/** For a connection that used to accept any certificate. */
@Composable
fun CertificateReviewNote(canInspect: Boolean, onInspect: () -> Unit) {
    Column {
        Text(stringResource(R.string.certificate_note_trust_all_removed), style = MaterialTheme.typography.bodyMedium)
        TextButton(enabled = canInspect, onClick = onInspect) {
            Text(stringResource(R.string.certificate_btn_view))
        }
    }
}
