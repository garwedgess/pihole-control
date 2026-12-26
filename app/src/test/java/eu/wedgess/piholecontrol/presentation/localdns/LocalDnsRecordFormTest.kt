package eu.wedgess.piholecontrol.presentation.localdns

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsDialogType.RecordForm
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsRecordDraft
import org.junit.Test

class LocalDnsRecordFormTest {

    private val form = RecordForm(ConnectionEntity.default, LocalDnsRecordDraft("10.0.0.1", "nas.home"))

    @Test
    fun `a complete form can be confirmed`() = assertThat(form.canConfirm).isTrue()

    @Test
    fun `a form without an address or a domain cannot be confirmed`() {
        assertThat(form.copy(draft = form.draft.copy(ipAddress = " ")).canConfirm).isFalse()
        assertThat(form.copy(draft = form.draft.copy(domain = "")).canConfirm).isFalse()
    }

    @Test
    fun `while saving the form cannot be confirmed again`() {
        assertThat(form.copy(isSaving = true).canConfirm).isFalse()
    }
}
