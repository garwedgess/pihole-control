package eu.wedgess.piholecontrol.domain.usecases.app

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class DisableAdBlockingConditionalUseCaseTest {

    @MockK
    private lateinit var fetchShouldChangeStatusOnAllConnectionsUseCase: FetchShouldChangeStatusOnAllConnectionsUseCase

    @MockK
    private lateinit var fetchAllConnectionsUseCase: FetchAllConnectionsUseCase

    @MockK
    private lateinit var connectionRepository: ConnectionRepository

    @MockK
    private lateinit var disableAdBlockingUseCase: DisableAdBlockingUseCase

    private lateinit var disableAdBlockingConditionalUseCase: DisableAdBlockingConditionalUseCase

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        disableAdBlockingConditionalUseCase = DisableAdBlockingConditionalUseCase(
            fetchShouldChangeStatusOnAllConnectionsUseCase,
            fetchAllConnectionsUseCase,
            connectionRepository,
            disableAdBlockingUseCase
        )
    }

    @Test
    fun `invoke - disables ad blocking for all connections when changeForAll is true`() = runTest {
        val connection1 = ConnectionEntity.default
        val connection2 = ConnectionEntity.default
        val connections = listOf(connection1, connection2)
        val duration = 5.seconds
        val status = StatusEntity.DISABLED

        coEvery { fetchShouldChangeStatusOnAllConnectionsUseCase() } returns true
        coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(connections))
        coEvery { disableAdBlockingUseCase(any(), any()) } returns Result.success(status)

        val result = disableAdBlockingConditionalUseCase(connection1.id, duration).getOrNull()

        assertThat(result).isEqualTo(status)

        coVerify(exactly = 2) { disableAdBlockingUseCase(any(), duration) }
    }

    @Test
    fun `invoke - disables ad blocking on the given connection when changeForAll is false`() =
        runTest {
            val connection = ConnectionEntity.default
            val duration = 5.seconds
            val status = StatusEntity.DISABLED

            coEvery { fetchShouldChangeStatusOnAllConnectionsUseCase() } returns false
            coEvery { connectionRepository.fetchById(connection.id) } returns Result.success(connection)
            coEvery { disableAdBlockingUseCase(any(), any()) } returns Result.success(status)

            val result = disableAdBlockingConditionalUseCase(connection.id, duration).getOrNull()

            assertThat(result).isEqualTo(status)

            coVerify(exactly = 1) { disableAdBlockingUseCase(connection, duration) }
        }

    @Test
    fun `invoke - returns failure when fetching all connections fails`() = runTest {
        val duration = 5.seconds
        val exception = Exception("Failed to fetch connections")

        coEvery { fetchShouldChangeStatusOnAllConnectionsUseCase() } returns true
        coEvery { fetchAllConnectionsUseCase() } returns flowOf(
            Result.failure(exception)
        )

        val result = disableAdBlockingConditionalUseCase(ConnectionEntity.default.id, duration)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)

        coVerify(exactly = 0) { disableAdBlockingUseCase(any(), any()) }
    }

    @Test
    fun `invoke - returns failure when the connection cannot be read`() = runTest {
        val duration = 5.seconds
        val exception = Exception("Connection was deleted")

        coEvery { fetchShouldChangeStatusOnAllConnectionsUseCase() } returns false
        coEvery { connectionRepository.fetchById(any()) } returns Result.failure(exception)

        val result = disableAdBlockingConditionalUseCase(ConnectionEntity.default.id, duration)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)

        coVerify(exactly = 0) { disableAdBlockingUseCase(any(), any()) }
    }
}
