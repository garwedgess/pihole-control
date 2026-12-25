package eu.wedgess.piholecontrol.domain.usecases.connections

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.CertificateInspection
import eu.wedgess.piholecontrol.domain.repository.CertificateRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class InspectCertificateUseCaseTest {

    @Test
    fun `the certificate of the address is asked for`() = runTest {
        val inspection = Result.success(mockk<CertificateInspection>())
        val repository = mockk<CertificateRepository> { coEvery { inspect("pihole.lan", 8443) } returns inspection }

        assertThat(InspectCertificateUseCase(repository)("pihole.lan", 8443)).isEqualTo(inspection)
    }
}
