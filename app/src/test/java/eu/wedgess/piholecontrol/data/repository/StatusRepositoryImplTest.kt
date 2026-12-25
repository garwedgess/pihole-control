package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.StatusApiService
import eu.wedgess.piholecontrol.data.model.enums.PiHoleStatus
import eu.wedgess.piholecontrol.data.model.responses.PiHoleStatusResponseData
import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class StatusRepositoryImplTest {

    @MockK
    private lateinit var apiServiceV6: StatusApiService

    private lateinit var dispatcherProvider: DispatcherProvider
    private lateinit var target: StatusRepository

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        dispatcherProvider = TestDispatcherProvider()
        target = StatusRepositoryImpl(apiServiceV6, dispatcherProvider)
    }

    @Test
    fun `fetchStatus - api fetchStatus is invoked AND result is success`() = runTest {
        val activeConnection = mockk<ConnectionEntity>(relaxed = true)
        val answers = mapOf(
            PiHoleStatusResponseData(PiHoleStatus.ENABLED, timer = null) to BlockingStatus(StatusEntity.ENABLED),
            PiHoleStatusResponseData(PiHoleStatus.DISABLED, timer = 90.5) to
                BlockingStatus(StatusEntity.DISABLED, timeLeft = 90.5.seconds),
            PiHoleStatusResponseData(PiHoleStatus.DISABLED, timer = 0.0) to BlockingStatus(StatusEntity.DISABLED),
            PiHoleStatusResponseData(PiHoleStatus.FAILED, timer = null) to BlockingStatus(StatusEntity.FAILED),
            PiHoleStatusResponseData(PiHoleStatus.UNKNOWN, timer = null) to BlockingStatus(StatusEntity.UNKNOWN)
        )
        answers.forEach { (answer, status) ->
            coEvery { apiServiceV6.fetchStatus(activeConnection) } returns Result.success(answer)

            assertThat(target.fetchStatus(activeConnection)).isEqualTo(Result.success(status))
        }
    }

    @Test
    fun `fetchStatus - api should return failure on API error`() = runTest {
        val activeConnection = mockk<ConnectionEntity>(relaxed = true)
        val exception = RuntimeException("API error")
        coEvery { apiServiceV6.fetchStatus(activeConnection) } returns Result.failure(exception)

        val result = target.fetchStatus(activeConnection)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)
        coVerify { apiServiceV6.fetchStatus(activeConnection) }
    }

    @Test
    fun `enableAdBlocking - api enableAdBlocking is invoked AND result is success`() = runTest {
        val activeConnection = mockk<ConnectionEntity>(relaxed = true)
        coEvery { apiServiceV6.enableAdBlocking(activeConnection) } returns Result.success(
            mockk(
                relaxed = true
            )
        )

        val result = target.enableAdBlocking(activeConnection)

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).isNotNull()
        assertThat(result.getOrNull()).isInstanceOf(StatusEntity::class.java)
        coVerify { apiServiceV6.enableAdBlocking(activeConnection) }
    }

    @Test
    fun `enableAdBlocking - api enableAdBlocking is invoked AND result is failure`() = runTest {
        val activeConnection = mockk<ConnectionEntity>(relaxed = true)
        val exception = RuntimeException("API error")
        coEvery { apiServiceV6.enableAdBlocking(activeConnection) } returns Result.failure(exception)

        val result = target.enableAdBlocking(activeConnection)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)
        coVerify { apiServiceV6.enableAdBlocking(activeConnection) }
    }

    @Test
    fun `disableAdBlocking - api enableAdBlocking is invoked AND result is success`() = runTest {
        val activeConnection = mockk<ConnectionEntity>(relaxed = true)
        coEvery { apiServiceV6.disableAdBlocking(activeConnection, any()) } returns Result.success(
            mockk(
                relaxed = true
            )
        )

        val result = target.disableAdBlocking(activeConnection, Duration.INFINITE)

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).isNotNull()
        assertThat(result.getOrNull()).isInstanceOf(StatusEntity::class.java)
        coVerify { apiServiceV6.disableAdBlocking(activeConnection, any()) }
    }

    @Test
    fun `disableAdBlocking - api enableAdBlocking is invoked AND result is failure`() = runTest {
        val activeConnection = mockk<ConnectionEntity>(relaxed = true)
        val exception = RuntimeException("API error")
        coEvery { apiServiceV6.disableAdBlocking(activeConnection, any()) } returns Result.failure(
            exception
        )

        val result = target.disableAdBlocking(activeConnection, Duration.INFINITE)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)
        coVerify { apiServiceV6.disableAdBlocking(activeConnection, any()) }
    }

    @Test
    fun `isInEffect - compares the state and the time that is left`() = runTest {
        val connection = ConnectionEntity.default
        val fiveMinutes = BlockingChange.Disable(5.minutes)
        val untilEnabled = BlockingChange.Disable(Duration.INFINITE)
        listOf(
            Triple(BlockingChange.Enable, PiHoleStatusResponseData(PiHoleStatus.ENABLED, timer = null), true),
            Triple(BlockingChange.Enable, PiHoleStatusResponseData(PiHoleStatus.DISABLED, timer = null), false),
            Triple(fiveMinutes, PiHoleStatusResponseData(PiHoleStatus.DISABLED, timer = 280.5), true),
            Triple(fiveMinutes, PiHoleStatusResponseData(PiHoleStatus.DISABLED, timer = 900.0), false),
            Triple(fiveMinutes, PiHoleStatusResponseData(PiHoleStatus.DISABLED, timer = null), false),
            Triple(fiveMinutes, PiHoleStatusResponseData(PiHoleStatus.ENABLED, timer = null), false),
            Triple(untilEnabled, PiHoleStatusResponseData(PiHoleStatus.DISABLED, timer = null), true),
            Triple(untilEnabled, PiHoleStatusResponseData(PiHoleStatus.DISABLED, timer = 280.5), false)
        ).forEach { (change, status, isInEffect) ->
            coEvery { apiServiceV6.fetchStatus(connection) } returns Result.success(status)

            assertThat(target.isInEffect(connection, change)).isEqualTo(Result.success(isInEffect))
        }
    }

    /** With `false` the change would be sent again, although nothing is known. */
    @Test
    fun `isInEffect - fails when the Pi-hole does not know whether it blocks`() = runTest {
        for (status in listOf(PiHoleStatus.UNKNOWN, PiHoleStatus.FAILED)) {
            coEvery { apiServiceV6.fetchStatus(any()) } returns
                Result.success(PiHoleStatusResponseData(status, timer = null))

            assertThat(target.isInEffect(ConnectionEntity.default, BlockingChange.Enable).isFailure).isTrue()
        }
    }
}
