package eu.wedgess.piholecontrol.presentation.connections.modify.view.components.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.CertificateDetails
import eu.wedgess.piholecontrol.domain.model.CertificateProblem
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType
import eu.wedgess.piholecontrol.presentation.connections.modify.model.toFingerprintLines
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import java.text.DateFormat

/** The certificate, and the choice to accept exactly this one. Not accepting it is the prominent choice. */
@Composable
fun CertificateReviewDialog(
    review: ModifyConnectionDialogType.CertificateReview,
    onDismiss: () -> Unit,
    onTrust: (fingerprint: String) -> Unit
) {
    val certificate = review.inspection.certificate
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.certificate_dialog_title)) },
        text = {
            Column(
                modifier = androidx.compose.ui.Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)
            ) {
                Text(review.address, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(review.inspection.problem.explanation))
                review.approvedBefore?.let { previous ->
                    Text(stringResource(R.string.certificate_dialog_replaced))
                    Text(previous.toFingerprintLines(), fontFamily = FontFamily.Monospace)
                    Text(stringResource(R.string.certificate_dialog_shown_now))
                }
                SelectionContainer {
                    Text(certificate.fingerprint.toFingerprintLines(), fontFamily = FontFamily.Monospace)
                }
                if (review.inspection.canBeApproved) {
                    Text(
                        stringResource(R.string.certificate_dialog_compare),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                CertificateDetailsSection(certificate)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(stringResource(R.string.certificate_btn_not_now)) }
        },
        dismissButton = {
            if (review.inspection.canBeApproved) {
                TextButton(onClick = { onTrust(certificate.fingerprint) }) {
                    Text(stringResource(R.string.certificate_btn_trust))
                }
            }
        }
    )
}

@Composable
private fun CertificateDetailsSection(certificate: CertificateDetails) {
    var isShown by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { isShown = !isShown }) {
        Text(stringResource(R.string.certificate_btn_details))
    }
    if (isShown) {
        val dates = DateFormat.getDateInstance(DateFormat.MEDIUM)
        Text(stringResource(R.string.certificate_detail_subject, certificate.subject))
        Text(stringResource(R.string.certificate_detail_issuer, certificate.issuer))
        Text(
            stringResource(
                R.string.certificate_detail_validity,
                dates.format(certificate.validFrom),
                dates.format(certificate.validUntil)
            )
        )
        Text(stringResource(R.string.certificate_detail_names, certificate.names.joinToString()))
    }
}

private val CertificateProblem?.explanation: Int
    get() = when (this) {
        null -> R.string.certificate_dialog_accepted_anyway
        CertificateProblem.Expired -> R.string.certificate_failure_expired
        CertificateProblem.NotYetValid -> R.string.certificate_failure_not_yet_valid
        CertificateProblem.WrongName -> R.string.certificate_dialog_wrong_name
        CertificateProblem.UntrustedIssuer -> R.string.certificate_dialog_untrusted
        CertificateProblem.Changed -> R.string.certificate_failure_changed
        CertificateProblem.ReviewRequired -> R.string.certificate_failure_review_required
    }
