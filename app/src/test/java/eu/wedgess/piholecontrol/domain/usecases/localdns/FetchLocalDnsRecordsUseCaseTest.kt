package eu.wedgess.piholecontrol.domain.usecases.localdns

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.LocalDnsRepository
import eu.wedgess.piholecontrol.domain.usecases.RefreshSignals
import io.mockk.coEvery
import io.mockk.coVerifyOrder
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FetchLocalDnsRecordsUseCaseTest {

    private val connection = ConnectionEntity.default
    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private val signals = RefreshSignals()

    /** PHC-071. This screen does not poll, so only the user can end a refused sign-in. */
    @Test
    fun `Retry signs in again before reading, and tells the other screens`() = runTest {
        val repository = mockk<LocalDnsRepository>()
        coEvery { repository.fetchLocalDnsRecords(connection) } returns Result.success(emptyList())
        val fetch = FetchLocalDnsRecordsUseCase(repository, authRepository, signals)

        assertThat(fetch(connection, isRetry = true).isSuccess).isTrue()

        coVerifyOrder {
            authRepository.allowSignInAgain(connection.id)
            repository.fetchLocalDnsRecords(connection)
        }
        assertThat(signals.userRetries.value).isEqualTo(1)
    }

    @Test
    fun `opening the screen does not send a refused password again`() = runTest {
        val repository = mockk<LocalDnsRepository>()
        coEvery { repository.fetchLocalDnsRecords(connection) } returns Result.success(emptyList())

        FetchLocalDnsRecordsUseCase(repository, authRepository, signals)(connection, isRetry = false)

        verify(exactly = 0) { authRepository.allowSignInAgain(any()) }
        assertThat(signals.userRetries.value).isEqualTo(0)
    }
}
