package eu.wedgess.piholecontrol.domain.usecases.connections

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import io.ktor.http.URLProtocol
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SaveConnectionUseCaseTest {

    private val connections = mockk<ConnectionRepository> {
        coEvery { replace(any(), any(), any()) } returns Result.success(Unit)
    }

    /** A server whose certificate is not accepted any more cannot pass the test that saving needs. */
    private val authentication = mockk<AuthRepository> {
        coEvery { signInToCandidate(any(), any()) } returns Result.failure(IllegalStateException("not reachable"))
    }
    private val save = SaveConnectionUseCase(connections, authentication)

    private val approved = ConnectionEntity.default.copy(
        protocol = URLProtocol.HTTPS,
        certificateTrust = CertificateTrust.Approved("synthetic-fingerprint")
    )

    @Test
    fun `trust can be taken back without the server passing the test, and the session is dropped`() = runTest {
        listOf(approved.certificateTrust, CertificateTrust.UserAuthorities).forEach { before ->
            val original = approved.copy(certificateTrust = before)
            val candidate = original.copy(name = "Attic", certificateTrust = CertificateTrust.Standard)
            var isSaved = false

            assertThat(save(original, candidate) { isSaved = true }.isSuccess).isTrue()

            assertThat(isSaved).isTrue()
            coVerify { connections.replace(original, candidate, "") }
        }
        coVerify(exactly = 0) { authentication.signInToCandidate(any(), any()) }
    }

    @Test
    fun `anything else that changes is tested first`() = runTest {
        val standard = approved.copy(certificateTrust = CertificateTrust.Standard)
        listOf(
            standard to approved,
            standard to standard.copy(certificateTrust = CertificateTrust.UserAuthorities),
            approved to approved.copy(certificateTrust = CertificateTrust.Approved("another")),
            approved to approved.copy(certificateTrust = CertificateTrust.UserAuthorities),
            approved to standard.copy(password = "changed"),
            approved to standard.copy(host = "other.invalid")
        ).forEach { (original, candidate) ->
            assertThat(save(original, candidate) {}.isFailure).isTrue()
        }
        coVerify(exactly = 0) { connections.replace(any(), any(), any()) }
    }
}
