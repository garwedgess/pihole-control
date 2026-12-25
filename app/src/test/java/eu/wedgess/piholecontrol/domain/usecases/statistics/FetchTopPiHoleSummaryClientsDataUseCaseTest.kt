package eu.wedgess.piholecontrol.domain.usecases.statistics

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.TopClientEntity
import eu.wedgess.piholecontrol.domain.model.TopClientQueriesEntity
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.fakes.TestPolling
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FetchTopPiHoleSummaryClientsDataUseCaseTest {

    private val connection = ConnectionEntity.default
    private val repository = mockk<StatisticsRepository>()

    @Test
    fun `invoke - emits what the repository returns`() = runTest {
        val topClients = TopClientQueriesEntity(
            all = listOf(TopClientEntity("192.168.1.2", 120, 50f), TopClientEntity("192.168.1.3", 95, 35f)),
            blocked = listOf(TopClientEntity("192.168.1.4", 78, 15f))
        )
        coEvery { repository.fetchTopClients(connection) } returns Result.success(topClients)
        val target = FetchTopClientsUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.lastSuccess != null }

        assertThat(refreshed.lastSuccess?.value).isEqualTo(topClients)
    }

    @Test
    fun `invoke - emits a failure of the repository, and reads again when asked to`() = runTest {
        coEvery { repository.fetchTopClients(connection) } returns Result.failure(Exception())
        val target = FetchTopClientsUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.failure != null }
        target.retry()

        assertThat(refreshed.failure?.reason).isEqualTo(Reason.Unknown)
        assertThat(refreshed.lastSuccess).isNull()
        assertThat(target().first { it.isRetrying }.lastSuccess).isNull()
    }
}
