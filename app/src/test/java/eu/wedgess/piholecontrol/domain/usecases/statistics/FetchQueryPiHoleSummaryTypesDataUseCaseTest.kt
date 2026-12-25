package eu.wedgess.piholecontrol.domain.usecases.statistics

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.QueryTypeEntity
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.fakes.TestPolling
import eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model.QueryTypeChartData
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FetchQueryPiHoleSummaryTypesDataUseCaseTest {

    private val connection = ConnectionEntity.default
    private val repository = mockk<StatisticsRepository>()

    @Test
    fun `invoke - emits what the repository returns`() = runTest {
        val queryTypes = mapOf("A" to 50f, "AAAA" to 30f, "CNAME" to 20f)
        coEvery {
            repository.fetchQueryTypes(connection)
        } returns Result.success(queryTypes.map { QueryTypeEntity(it.key, it.value) })
        val target = FetchQueryTypesUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.lastSuccess != null }

        assertThat(refreshed.lastSuccess?.value).isEqualTo(queryTypes.map { QueryTypeChartData(it.key, it.value) })
    }

    @Test
    fun `invoke - emits a failure of the repository, and reads again when asked to`() = runTest {
        coEvery { repository.fetchQueryTypes(connection) } returns Result.failure(Exception())
        val target = FetchQueryTypesUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.failure != null }
        target.retry()

        assertThat(refreshed.failure?.reason).isEqualTo(Reason.Unknown)
        assertThat(refreshed.lastSuccess).isNull()
        assertThat(target().first { it.isRetrying }.lastSuccess).isNull()
    }
}
