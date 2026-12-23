package eu.wedgess.piholecontrol.domain.usecases.app

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionStatus
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class FetchPiHoleSummaryStatusDataUseCaseTest {

    @MockK
    private lateinit var repository: StatusRepository

    @MockK
    private lateinit var periodicRefreshUseCase: PeriodicRefreshUseCase
    private lateinit var fetchStatusUseCase: FetchStatusUseCase

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        fetchStatusUseCase = FetchStatusUseCase(repository, periodicRefreshUseCase)
    }

    @Test
    fun `invoke - emits success when repository returns status`() = runTest {
        val connection = ConnectionEntity.default
        val status = StatusEntity.ENABLED

        coEvery { periodicRefreshUseCase<ConnectionStatus>(any()) } answers {
            flow {
                val fetchBlock = arg<suspend (ConnectionEntity) -> Result<ConnectionStatus>>(0)
                emit(fetchBlock(connection))
            }
        }
        coEvery { repository.fetchStatus(connection) } returns Result.success(status)

        fetchStatusUseCase().test {
            val result = requireNotNull(awaitItem())
            assertThat(result.isSuccess).isTrue()
            assertThat(result.getOrNull()).isEqualTo(ConnectionStatus(connection.id, status))
            awaitComplete()
        }
        coVerify { periodicRefreshUseCase<ConnectionStatus>(any()) }
        coVerify { repository.fetchStatus(connection) }
    }

    @Test
    fun `invoke - emits error when repository returns failure`() = runTest {
        val connection = ConnectionEntity.default
        val exception = Exception("Failed to fetch status")

        coEvery { periodicRefreshUseCase<ConnectionStatus>(any()) } answers {
            flow {
                val fetchBlock = arg<suspend (ConnectionEntity) -> Result<ConnectionStatus>>(0)
                emit(fetchBlock(connection))
            }
        }
        coEvery { repository.fetchStatus(connection) } returns Result.failure(exception)

        fetchStatusUseCase().test {
            val result = requireNotNull(awaitItem())
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isEqualTo(exception)
            awaitComplete()
        }
        coVerify { periodicRefreshUseCase<ConnectionStatus>(any()) }
        coVerify { repository.fetchStatus(connection) }
    }
}
