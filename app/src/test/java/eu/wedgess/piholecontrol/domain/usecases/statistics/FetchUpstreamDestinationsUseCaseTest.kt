package eu.wedgess.piholecontrol.domain.usecases.statistics

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.UpstreamDestinationEntity
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.fakes.TestPolling
import eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model.UpstreamDestinationsChartData
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FetchUpstreamDestinationsUseCaseTest {

    private val connection = ConnectionEntity.default
    private val repository = mockk<StatisticsRepository>()

    @Test
    fun `invoke - emits what the repository returns`() = runTest {
        val destinations = mapOf("destination1" to 23f, "destination2" to 45f)
        coEvery {
            repository.fetchUpstreamDestinations(connection)
        } returns Result.success(destinations.map { UpstreamDestinationEntity(it.key, it.value) })
        val target = FetchUpstreamDestinationsUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.lastSuccess != null }

        assertThat(
            refreshed.lastSuccess?.value
        ).isEqualTo(destinations.map { UpstreamDestinationsChartData(it.key, it.value) })
    }

    @Test
    fun `invoke - emits a failure of the repository, and reads again when asked to`() = runTest {
        coEvery { repository.fetchUpstreamDestinations(connection) } returns Result.failure(Exception())
        val target = FetchUpstreamDestinationsUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.failure != null }
        target.retry()

        assertThat(refreshed.failure?.reason).isEqualTo(Reason.Unknown)
        assertThat(refreshed.lastSuccess).isNull()
        assertThat(target().first { it.isRetrying }.lastSuccess).isNull()
    }
}
