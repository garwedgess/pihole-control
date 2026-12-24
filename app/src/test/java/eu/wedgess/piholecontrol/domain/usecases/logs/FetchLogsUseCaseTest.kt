package eu.wedgess.piholecontrol.domain.usecases.logs

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LogsRequest
import eu.wedgess.piholecontrol.domain.model.PiHoleLogsEntity
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.repository.LogsRepository
import eu.wedgess.piholecontrol.fakes.TestPolling
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryStatus
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class FetchLogsUseCaseTest {

    private val logsRepository = mockk<LogsRepository>()
    private val request = LogsRequest(
        limit = 50,
        status = LogEntryStatus.ALL,
        query = "example",
        clientIp = "192.0.2.1",
        clientName = "phone",
        queryType = "AAAA",
        advancedStatus = "GRAVITY",
        from = 1,
        until = 2
    )
    private var reads = 0

    private fun answerWith(result: Result<List<PiHoleLogsEntity>>) = coEvery {
        logsRepository.fetchLogs(
            ConnectionEntity.default, 50, LogEntryStatus.ALL, "example", "192.0.2.1", "phone", "AAAA", "GRAVITY", 1, 2
        )
    } answers {
        reads++
        result
    }

    private fun TestScope.readsDuring(duration: Duration): Int {
        val before = reads
        advanceTimeBy(duration)
        runCurrent()
        return reads - before
    }

    @Test
    fun `invoke - asks for exactly the requested entries`() = runTest {
        val entries = listOf<PiHoleLogsEntity>(mockk())
        answerWith(Result.success(entries))
        val target = FetchLogsUseCase(logsRepository, TestPolling(testScheduler).loop())

        val refreshed = target(request, isLive = flowOf(false)).first { it.lastSuccess != null }

        assertThat(refreshed.lastSuccess?.value).isEqualTo(entries)
    }

    @Test
    fun `invoke - emits a failure of the repository`() = runTest {
        answerWith(Result.failure(Exception()))
        val target = FetchLogsUseCase(logsRepository, TestPolling(testScheduler).loop())

        val refreshed = target(request, isLive = flowOf(false)).first { it.failure != null }

        assertThat(refreshed.failure?.reason).isEqualTo(Reason.Unknown)
    }

    @Test
    fun `live means every second, also after a failure and until it is switched off`() = runTest {
        answerWith(Result.success(emptyList()))
        val target = FetchLogsUseCase(logsRepository, TestPolling(testScheduler).loop())
        val isLive = MutableStateFlow(false)
        backgroundScope.launch { target(request, isLive).collect {} }
        runCurrent()

        assertThat(readsDuring(10.seconds)).isEqualTo(2)
        isLive.value = true
        assertThat(readsDuring(10.seconds)).isEqualTo(11)

        answerWith(Result.failure(Exception()))
        readsDuring(1.seconds)
        answerWith(Result.success(emptyList()))
        assertThat(readsDuring(10.seconds)).isEqualTo(10)

        isLive.value = false
        assertThat(readsDuring(10.seconds)).isEqualTo(3)
        target.retry()
        assertThat(readsDuring(1.seconds)).isEqualTo(1)
    }
}
