package eu.wedgess.piholecontrol.domain.usecases.app

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionStatus
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.util.UUID

class FetchAppInfoUseCaseTest {

    @MockK
    private lateinit var fetchAllConnectionsUseCase: FetchAllConnectionsUseCase

    @MockK
    private lateinit var observeActiveUserUseCase: ObserveActiveUserUseCase

    @MockK
    private lateinit var fetchStatusUseCase: FetchStatusUseCase

    private lateinit var target: FetchAppInfoUseCase

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        target = FetchAppInfoUseCase(
            fetchAllConnectionsUseCase,
            observeActiveUserUseCase,
            fetchStatusUseCase
        )
    }

    @Test
    fun `invoke - returns PiHoleAppInfo with combined results`() = runTest {
        val activeConnection = ConnectionEntity.default
        val connections = listOf(activeConnection, ConnectionEntity.default)
        val status = StatusEntity.ENABLED

        coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(connections))
        coEvery { observeActiveUserUseCase() } returns flowOf(Result.success(activeConnection))
        coEvery { fetchStatusUseCase() } returns flowOf(Result.success(ConnectionStatus(activeConnection.id, status)))

        target().test {
            val result = awaitItem()
            assertThat(result).isNotNull()
            assertThat(result.connections).isEqualTo(connections)
            assertThat(result.currentConnection).isEqualTo(activeConnection)
            assertThat(result.status).isEqualTo(status)
            cancelAndConsumeRemainingEvents()
        }

        coVerify { fetchAllConnectionsUseCase() }
        coVerify { observeActiveUserUseCase() }
        coVerify { fetchStatusUseCase() }
    }

    @Test
    fun `invoke - returns PiHoleAppInfo with default values when repository returns empty or null`() =
        runTest {
            val emptyConnections = emptyList<ConnectionEntity>()
            val activeConnection = ConnectionEntity.default
            val defaultStatus = StatusEntity.UNKNOWN

            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyConnections))
            coEvery { observeActiveUserUseCase() } returns flowOf(Result.success(activeConnection))
            coEvery { fetchStatusUseCase() } returns flowOf(
                Result.success(ConnectionStatus(activeConnection.id, defaultStatus))
            )

            target().test {
                val result = awaitItem()
                assertThat(result).isNotNull()
                assertThat(result.connections).isEqualTo(emptyConnections)
                assertThat(result.currentConnection).isEqualTo(activeConnection)
                assertThat(result.status).isEqualTo(defaultStatus)
                cancelAndConsumeRemainingEvents()
            }

            coVerify { fetchAllConnectionsUseCase() }
            coVerify { observeActiveUserUseCase() }
            coVerify { fetchStatusUseCase() }
        }

    @Test
    fun `invoke - returns PiHoleAppInfo with error status when fetching status fails`() = runTest {
        val connection1 = ConnectionEntity.default
        val connections = listOf(connection1)
        val activeConnection = connection1
        val exception = Exception("Failed to fetch status")

        coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(connections))
        coEvery { observeActiveUserUseCase() } returns flowOf(Result.success(activeConnection))
        coEvery { fetchStatusUseCase() } returns flowOf(Result.failure(exception))

        target().test {
            val result = awaitItem()
            assertThat(result).isNotNull()
            assertThat(result.connections).isEqualTo(connections)
            assertThat(result.currentConnection).isEqualTo(activeConnection)
            assertThat(result.status).isEqualTo(StatusEntity.UNKNOWN)
            cancelAndConsumeRemainingEvents()
        }

        coVerify { fetchAllConnectionsUseCase() }
        coVerify { observeActiveUserUseCase() }
        coVerify { fetchStatusUseCase() }
    }

    @Test
    fun `invoke - never shows the status of the previous Pi-hole after switching`() = runTest {
        val previousConnection = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val activeConnection = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val status = MutableStateFlow(Result.success(ConnectionStatus(previousConnection.id, StatusEntity.ENABLED)))
        coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(listOf(activeConnection)))
        coEvery { observeActiveUserUseCase() } returns flowOf(Result.success(activeConnection))
        coEvery { fetchStatusUseCase() } returns status

        target().test {
            assertThat(awaitItem().status).isEqualTo(StatusEntity.UNKNOWN)
            status.value = Result.success(ConnectionStatus(activeConnection.id, StatusEntity.DISABLED))
            assertThat(awaitItem().status).isEqualTo(StatusEntity.DISABLED)
            cancelAndConsumeRemainingEvents()
        }
    }
}
