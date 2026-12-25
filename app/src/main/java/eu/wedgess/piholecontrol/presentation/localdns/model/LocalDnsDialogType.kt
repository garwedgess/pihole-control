package eu.wedgess.piholecontrol.presentation.localdns.model

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.utils.UiText

/** Every dialog keeps the Pi-hole it was opened for, so selecting another one does not redirect it. */
sealed interface LocalDnsDialogType {
    data object None : LocalDnsDialogType

    /**
     * The form to add a record, or to change [original] when there is one.
     *
     * @property problem why the last attempt to save it did not succeed.
     */
    data class RecordForm(
        val connection: ConnectionEntity,
        val draft: LocalDnsRecordDraft = LocalDnsRecordDraft(),
        val original: LocalDnsRecordInfo? = null,
        val isSaving: Boolean = false,
        val problem: UiText? = null
    ) : LocalDnsDialogType {
        val canConfirm get() = !isSaving && draft.ipAddress.isNotBlank() && draft.domain.isNotBlank()
    }

    data class ShowLocalDnsRecordInfo(val record: LocalDnsRecordInfo) : LocalDnsDialogType
    data class ConfirmDeleteLocalDnsRecord(val record: LocalDnsRecordInfo) : LocalDnsDialogType
    data class ConfirmDeleteSelectedLocalDnsRecords(val records: Set<LocalDnsRecordInfo>) : LocalDnsDialogType
    data class SelectedRecordsNotDeleted(val piHole: String, val records: List<String>) : LocalDnsDialogType
}
