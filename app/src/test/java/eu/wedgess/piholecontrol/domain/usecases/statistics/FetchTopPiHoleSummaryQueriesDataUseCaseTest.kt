package eu.wedgess.piholecontrol.domain.usecases.statistics

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.TopDomainEntity
import eu.wedgess.piholecontrol.domain.model.TopQueriesEntity
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.fakes.TestPolling
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FetchTopPiHoleSummaryQueriesDataUseCaseTest {

    private val connection = ConnectionEntity.default
    private val repository = mockk<StatisticsRepository>()

    @Test
    fun `invoke - emits what the repository returns`() = runTest {
        val topQueries = TopQueriesEntity(
            allowed = listOf(TopDomainEntity(domain = "example.com", hits = 120, 60f)),
            blocked = listOf(TopDomainEntity(domain = "ads.com", hits = 95, 60f))
        )
        coEvery { repository.fetchTopQueries(connection) } returns Result.success(topQueries)
        val target = FetchTopQueriesUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.lastSuccess != null }

        assertThat(refreshed.lastSuccess?.value).isEqualTo(topQueries)
    }

    @Test
    fun `invoke - emits a failure of the repository, and reads again when asked to`() = runTest {
        coEvery { repository.fetchTopQueries(connection) } returns Result.failure(Exception())
        val target = FetchTopQueriesUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.failure != null }
        target.retry()

        assertThat(refreshed.failure?.reason).isEqualTo(Reason.Unknown)
        assertThat(refreshed.lastSuccess).isNull()
        assertThat(target().first { it.isRetrying }.lastSuccess).isNull()
    }
}
