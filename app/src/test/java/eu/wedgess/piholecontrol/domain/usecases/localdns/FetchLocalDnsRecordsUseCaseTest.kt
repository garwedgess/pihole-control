package eu.wedgess.piholecontrol.domain.usecases.localdns

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.LocalDnsRepository
import io.mockk.coEvery
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FetchLocalDnsRecordsUseCaseTest {

    /** PHC-071. This screen does not poll, so every call is the user opening it or trying again. */
    @Test
    fun `a refused sign-in is tried again before reading`() = runTest {
        val connection = ConnectionEntity.default
        val authRepository = mockk<AuthRepository>(relaxed = true)
        val repository = mockk<LocalDnsRepository>()
        coEvery { repository.fetchLocalDnsRecords(connection) } returns Result.success(emptyList())
        val fetch = FetchLocalDnsRecordsUseCase(repository, authRepository)

        assertThat(fetch(connection).isSuccess).isTrue()

        coVerifyOrder {
            authRepository.allowSignInAgain(connection.id)
            repository.fetchLocalDnsRecords(connection)
        }
    }
}
