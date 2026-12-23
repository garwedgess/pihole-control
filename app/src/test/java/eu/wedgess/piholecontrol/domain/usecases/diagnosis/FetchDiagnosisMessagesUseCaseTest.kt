package eu.wedgess.piholecontrol.domain.usecases.diagnosis

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.DiagnosisRepository
import eu.wedgess.piholecontrol.fakes.FakeConnectionRepository
import io.mockk.coEvery
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FetchDiagnosisMessagesUseCaseTest {

    /** PHC-071. This screen does not poll, so every call is the user opening it or trying again. */
    @Test
    fun `a refused sign-in is tried again before reading`() = runTest {
        val connection = ConnectionEntity.default
        val authRepository = mockk<AuthRepository>(relaxed = true)
        val repository = mockk<DiagnosisRepository>()
        coEvery { repository.fetchDiagnosisMessages(connection) } returns Result.success(emptyList())
        val fetch = FetchDiagnosisMessagesUseCase(repository, FakeConnectionRepository(connection), authRepository)

        assertThat(fetch().isSuccess).isTrue()

        coVerifyOrder {
            authRepository.allowSignInAgain(connection.id)
            repository.fetchDiagnosisMessages(connection)
        }
    }
}
