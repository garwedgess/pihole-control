package eu.wedgess.piholecontrol.presentation.connections.modify.model

import eu.wedgess.piholecontrol.domain.model.CertificateInspection
import eu.wedgess.piholecontrol.utils.UiText

sealed interface ModifyConnectionDialogType {
    data object None : ModifyConnectionDialogType
    data object ConfirmDeleteClearTextPasswords : ModifyConnectionDialogType
    data object FailedToDeleteClearTextPasswords : ModifyConnectionDialogType
    data class FailedToSaveConnection(
        val message: UiText,
        val canRetry: Boolean,
        /** The certificate was the problem, so looking at it can help. */
        val offersCertificate: Boolean = false
    ) : ModifyConnectionDialogType

    /**
     * The certificate that the server shows, for the user to decide about.
     *
     * @property approvedBefore the fingerprint approved earlier, when the server now shows another one.
     */
    data class CertificateReview(
        val address: String,
        val inspection: CertificateInspection,
        val approvedBefore: String?
    ) : ModifyConnectionDialogType

    /** The connection is being tested or saved. */
    data class LoadingDialog(val message: UiText) : ModifyConnectionDialogType
}
