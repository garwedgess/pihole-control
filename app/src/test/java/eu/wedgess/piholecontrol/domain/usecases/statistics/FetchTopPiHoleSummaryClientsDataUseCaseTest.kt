package eu.wedgess.piholecontrol.domain.usecases.statistics

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.TopClientEntity
import eu.wedgess.piholecontrol.domain.model.TopClientQueriesEntity
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class FetchTopPiHoleSummaryClientsDataUseCaseTest {

    @MockK
    private lateinit var repository: StatisticsRepository

    @MockK
    private lateinit var periodicRefreshUseCase: PeriodicRefreshUseCase

    private lateinit var target: FetchTopClientsUseCase

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        target = FetchTopClientsUseCase(repository, periodicRefreshUseCase)
    }

    @Test
    fun `invoke - emits success when repository returns data`() = runTest {
        val topClients = TopClientQueriesEntity(
            all = listOf(
                TopClientEntity("192.168.1.2", 120, 50f),
                TopClientEntity("192.168.1.3", 95, 35f),
                TopClientEntity("192.168.1.4", 78, 15f)
            ),
            blocked = listOf(
                TopClientEntity("192.168.1.2", 120, 50f),
                TopClientEntity("192.168.1.3", 95, 35f),
                TopClientEntity("192.168.1.4", 78, 15f)
            )
        )
        val connection = ConnectionEntity.default

        coEvery {
            periodicRefreshUseCase<TopClientQueriesEntity>(any())
        } answers {
            flow {
                val fetchData = arg<suspend (ConnectionEntity) -> Result<TopClientQueriesEntity>>(0)
                emit(fetchData(connection))
            }
        }
        coEvery {
            repository.fetchTopClients(connection)
        } returns Result.success(topClients)

        target().test {
            val result = requireNotNull(awaitItem())
            assertThat(result.isSuccess).isTrue()
            assertThat(result.getOrNull()).isEqualTo(topClients)
            awaitComplete()
        }
    }

    @Test
    fun `invoke - emits error when repository returns failure`() = runTest {
        val connection = ConnectionEntity.default
        val exception = Exception("Failed to fetch top clients")

        coEvery {
            periodicRefreshUseCase<List<TopClientEntity>>(any())
        } answers {
            flow {
                val fetchData = arg<suspend (ConnectionEntity) -> Result<List<TopClientEntity>>>(0)
                emit(fetchData(connection))
            }
        }
        coEvery {
            repository.fetchTopClients(connection)
        } returns Result.failure(exception)

        target().test {
            val result = requireNotNull(awaitItem())
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isEqualTo(exception)
            awaitComplete()
        }
    }
}
