package eu.wedgess.piholecontrol.domain.usecases.app

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.fakes.TestPolling
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class FetchPiHoleSummaryStatusDataUseCaseTest {

    private val connection = ConnectionEntity.default
    private val repository = mockk<StatusRepository>()

    @Test
    fun `invoke - emits success when repository returns status`() = runTest {
        val status = BlockingStatus(StatusEntity.ENABLED)
        coEvery { repository.fetchStatus(connection) } returns Result.success(status)
        val target = FetchStatusUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.lastSuccess != null }

        assertThat(refreshed.connection).isEqualTo(connection)
        assertThat(refreshed.lastSuccess?.value).isEqualTo(status)
    }

    @Test
    fun `invoke - emits error when repository returns failure`() = runTest {
        coEvery { repository.fetchStatus(connection) } returns Result.failure(Exception())
        val target = FetchStatusUseCase(repository, TestPolling(testScheduler).loop())

        val refreshed = target().first { it.failure != null }

        assertThat(refreshed.failure?.reason).isEqualTo(Reason.Unknown)
        assertThat(refreshed.lastSuccess).isNull()
    }

    @Test
    fun `the Pi-hole is asked again as soon as its timer has ended`() = runTest {
        coEvery { repository.fetchStatus(connection) } returnsMany listOf(
            Result.success(BlockingStatus(StatusEntity.DISABLED, timeLeft = 2.seconds)),
            Result.success(BlockingStatus(StatusEntity.ENABLED))
        )
        val target = FetchStatusUseCase(repository, TestPolling(testScheduler).loop())
        backgroundScope.launch { target().collect {} }

        advanceTimeBy(2_999.milliseconds)
        coVerify(exactly = 1) { repository.fetchStatus(connection) }
        advanceTimeBy(1.milliseconds)
        runCurrent()
        coVerify(exactly = 2) { repository.fetchStatus(connection) }

        target.refresh()
        runCurrent()
        target.retry()
        runCurrent()
        coVerify(exactly = 4) { repository.fetchStatus(connection) }
    }
}
