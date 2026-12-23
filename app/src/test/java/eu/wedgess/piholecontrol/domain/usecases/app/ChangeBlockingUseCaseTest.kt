package eu.wedgess.piholecontrol.domain.usecases.app

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingChangeOutcome
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class ChangeBlockingUseCaseTest {

    private val statusRepository = mockk<StatusRepository>()
    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private val changeBlocking = ChangeBlockingUseCase(statusRepository, authRepository)
    private val targets = listOf("First", "Middle", "Last").map {
        ConnectionEntity.default.copy(id = UUID.randomUUID(), name = it)
    }

    @Test
    fun `all are changed and reported as applied`() = runTest {
        coEvery { statusRepository.enableAdBlocking(any()) } returns Result.success(StatusEntity.ENABLED)

        val results = changeBlocking(targets, BlockingChange.Enable).last()

        assertThat(results.map { it.connection }).isEqualTo(targets)
        assertThat(results.map { it.outcome }).containsExactly(*Array(3) { BlockingChangeOutcome.Applied })
        targets.forEach { coVerify(exactly = 1) { statusRepository.enableAdBlocking(it) } }
    }

    @Test
    fun `one failure, wherever it is, does not stop or hide the others`() = runTest {
        targets.indices.forEach { failingIndex ->
            coEvery { statusRepository.enableAdBlocking(any()) } returns Result.success(StatusEntity.ENABLED)
            coEvery { statusRepository.enableAdBlocking(targets[failingIndex]) } returns
                Result.failure(PiHoleRequestException.Unreachable(IOException()))

            val outcomes = changeBlocking(targets, BlockingChange.Enable).last().map { it.outcome }

            assertThat(outcomes).isEqualTo(
                targets.indices.map {
                    if (it == failingIndex) BlockingChangeOutcome.Failed else BlockingChangeOutcome.Applied
                }
            )
        }
    }

    @Test
    fun `every kind of failure is reported as what it is`() = runTest {
        mapOf(
            PiHoleRequestException.SignInRefused("") to BlockingChangeOutcome.SignInRefused,
            PiHoleRequestException.ConnectionChanged() to BlockingChangeOutcome.NotAttempted,
            PiHoleRequestException.OutcomeUnknown(IOException()) to BlockingChangeOutcome.Unknown,
            PiHoleRequestException.UnexpectedAnswer("") to BlockingChangeOutcome.Unknown,
            PiHoleRequestException.Unreachable(IOException()) to BlockingChangeOutcome.Failed
        ).forEach { (error, expectedOutcome) ->
            coEvery { statusRepository.enableAdBlocking(any()) } returns Result.failure(error)

            assertThat(changeBlocking(targets, BlockingChange.Enable).last().map { it.outcome }.distinct())
                .containsExactly(expectedOutcome)
        }
    }

    @Test
    fun `an answer that shows another state is not success`() = runTest {
        coEvery { statusRepository.disableAdBlocking(targets[0], any()) } returns Result.success(StatusEntity.ENABLED)
        coEvery { statusRepository.disableAdBlocking(targets[1], any()) } returns Result.success(StatusEntity.UNKNOWN)
        coEvery { statusRepository.disableAdBlocking(targets[2], any()) } returns Result.success(StatusEntity.DISABLED)

        val outcomes = changeBlocking(targets, BlockingChange.Disable(5.minutes)).last().map { it.outcome }

        assertThat(outcomes).containsExactly(
            BlockingChangeOutcome.Failed,
            BlockingChangeOutcome.Unknown,
            BlockingChangeOutcome.Applied
        ).inOrder()
    }

    @Test
    fun `a slow Pi-hole does not hold up the results of the others`() = runTest {
        val slowAnswer = CompletableDeferred<Result<StatusEntity>>()
        coEvery { statusRepository.enableAdBlocking(any()) } returns Result.success(StatusEntity.ENABLED)
        coEvery { statusRepository.enableAdBlocking(targets[0]) } coAnswers { slowAnswer.await() }
        var outcomes = emptyList<BlockingChangeOutcome>()
        val job = launch {
            changeBlocking(targets, BlockingChange.Enable).collect { results -> outcomes = results.map { it.outcome } }
        }

        runCurrent()
        assertThat(outcomes).containsExactly(
            BlockingChangeOutcome.InProgress,
            BlockingChangeOutcome.Applied,
            BlockingChangeOutcome.Applied
        ).inOrder()
        slowAnswer.complete(Result.success(StatusEntity.ENABLED))
        job.join()

        assertThat(outcomes.distinct()).containsExactly(BlockingChangeOutcome.Applied)
    }

    @Test
    fun `no more than four requests run at once`() = runTest {
        var running = 0
        coEvery { statusRepository.enableAdBlocking(any()) } coAnswers {
            running++
            awaitCancellation()
        }
        val manyTargets = List(10) { ConnectionEntity.default.copy(id = UUID.randomUUID()) }

        val job = launch { changeBlocking(manyTargets, BlockingChange.Enable).toList() }
        runCurrent()

        assertThat(running).isEqualTo(4)
        job.cancel()
    }

    @Test
    fun `asking for a change allows a refused sign-in again on its targets only`() = runTest {
        coEvery { statusRepository.enableAdBlocking(any()) } returns Result.success(StatusEntity.ENABLED)

        changeBlocking(targets.take(1), BlockingChange.Enable).last()

        verify(exactly = 1) { authRepository.allowSignInAgain(targets[0].id) }
        verify(exactly = 0) { authRepository.allowSignInAgain(targets[1].id) }
    }

    @Test
    fun `an unconfirmed change that is in effect is not made again`() = runTest {
        val disabling = BlockingChange.Disable(5.minutes)
        coEvery { statusRepository.isInEffect(targets[0], disabling) } returns Result.success(true)

        val results = changeBlocking(targets.take(1), disabling, unconfirmed = setOf(targets[0].id)).last()

        assertThat(results.single().outcome).isEqualTo(BlockingChangeOutcome.Applied)
        coVerify(exactly = 0) { statusRepository.disableAdBlocking(any(), any()) }
    }

    @Test
    fun `an unconfirmed change that is not in effect is made`() = runTest {
        val disabling = BlockingChange.Disable(5.minutes)
        coEvery { statusRepository.isInEffect(targets[0], disabling) } returns Result.success(false)
        coEvery { statusRepository.disableAdBlocking(any(), any()) } returns Result.success(StatusEntity.DISABLED)

        val results = changeBlocking(targets, disabling, unconfirmed = setOf(targets[0].id)).last()

        assertThat(results.map { it.outcome }.distinct()).containsExactly(BlockingChangeOutcome.Applied)
        targets.forEach { coVerify(exactly = 1) { statusRepository.disableAdBlocking(it, 5.minutes) } }
        coVerify(exactly = 1) { statusRepository.isInEffect(any(), any()) }
    }

    @Test
    fun `an unconfirmed change stays unconfirmed, and is not made again, while the state cannot be read`() = runTest {
        coEvery { statusRepository.isInEffect(any(), any()) } returns
            Result.failure(PiHoleRequestException.Unreachable(IOException()))

        val results = changeBlocking(targets.take(1), BlockingChange.Enable, unconfirmed = setOf(targets[0].id)).last()

        assertThat(results.single().outcome).isEqualTo(BlockingChangeOutcome.Unknown)
        coVerify(exactly = 0) { statusRepository.enableAdBlocking(any()) }
    }

    @Test
    fun `durations the Pi-hole would read as endless cannot be asked for`() {
        listOf(Duration.ZERO, 999.milliseconds, (-30).minutes, Long.MIN_VALUE.milliseconds).forEach {
            assertThrows(IllegalArgumentException::class.java) { BlockingChange.Disable(it) }
        }
    }
}
