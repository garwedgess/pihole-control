package eu.wedgess.piholecontrol.domain.usecases.dashboard

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ClientOverTimeEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DashboardInfoEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.QueriesOverTimeEntity
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.SummaryEntity
import eu.wedgess.piholecontrol.fakes.TestPolling
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class FetchDashboardInfoUseCaseTest {

    private val connection = ConnectionEntity.default
    private val fetchSummary = mockk<FetchStatusSummaryUseCase>()
    private val fetchQueries = mockk<FetchOverallTimeDataUseCase>()
    private val fetchClientQueries = mockk<FetchClientsOverallTimeDataUseCase>()
    private val summary = SummaryEntity(
        dnsQueries = 1234,
        domainsBlocked = 1232,
        adsPercentage = 30f,
        adsBlocked = 623,
        uniqueClients = 21
    )
    private val queries = QueriesOverTimeEntity(permitted = emptyList(), blocked = emptyList())
    private val clientQueries = listOf(ClientOverTimeEntity("client", "192.168.1.1", clientActivity = emptyList()))
    private lateinit var target: FetchDashboardInfoUseCase
    private lateinit var latest: DashboardInfoEntity

    @Before
    fun setUp() {
        coEvery { fetchSummary(connection) } returns Result.success(summary)
        coEvery { fetchQueries(connection) } returns Result.success(queries)
        coEvery { fetchClientQueries(connection) } returns Result.success(clientQueries)
    }

    private fun TestScope.start() {
        val polling = TestPolling(testScheduler)
        target = FetchDashboardInfoUseCase(
            fetchSummary,
            fetchQueries,
            fetchClientQueries,
            polling.loop(),
            polling.loop(),
            polling.loop()
        )
        backgroundScope.launch { target().collect { latest = it } }
        runCurrent()
    }

    @Test
    fun `emits every part`() = runTest {
        start()

        assertThat(latest.summary.lastSuccess?.value).isEqualTo(summary)
        assertThat(latest.queriesOverTime.lastSuccess?.value).isEqualTo(queries)
        assertThat(latest.clientQueriesOverTime.lastSuccess?.value).isEqualTo(clientQueries)
    }

    @Test
    fun `a part that fails keeps its own age and does not hold up the others`() = runTest {
        start()
        coEvery { fetchQueries(connection) } returns Result.failure(PiHoleRequestException.SignInRefused(""))

        advanceTimeBy(1.minutes)
        runCurrent()

        assertThat(latest.queriesOverTime.failure?.reason).isEqualTo(Reason.SignInRefused)
        assertThat(latest.queriesOverTime.lastSuccess?.freshness?.age).isEqualTo(1.minutes)
        assertThat(latest.summary.failure).isNull()
        assertThat(latest.summary.lastSuccess?.freshness?.age).isEqualTo(0.seconds)
        coVerify(exactly = 2) { fetchQueries(connection) }
        coVerify(exactly = 13) { fetchSummary(connection) }
    }

    @Test
    fun `retry reads every part that failed once`() = runTest {
        coEvery { fetchSummary(connection) } returns Result.failure(IOException())
        coEvery { fetchQueries(connection) } returns Result.failure(IOException())
        coEvery { fetchClientQueries(connection) } returns Result.failure(PiHoleRequestException.SignInRefused(""))
        start()

        target.retry()
        runCurrent()

        coVerify(exactly = 2) { fetchSummary(connection) }
        coVerify(exactly = 2) { fetchQueries(connection) }
        coVerify(exactly = 2) { fetchClientQueries(connection) }
    }
}
