package eu.wedgess.piholecontrol.domain.usecases.app

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import eu.wedgess.piholecontrol.fakes.notRefreshed
import eu.wedgess.piholecontrol.fakes.refreshed
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID

class FetchAppInfoUseCaseTest {

    private val connection = ConnectionEntity.default.copy(id = UUID.randomUUID())
    private val otherConnection = connection.copy(id = UUID.randomUUID())
    private val isOn = BlockingStatus(StatusEntity.ENABLED)
    private val connections = MutableStateFlow(Result.success(listOf(connection, otherConnection)))
    private val activeConnection = MutableStateFlow(Result.success(connection))
    private val blocking = MutableStateFlow<Refreshed<BlockingStatus>>(Refreshed(connection))

    private val fetchStatusUseCase = mockk<FetchStatusUseCase>(relaxed = true) {
        every { this@mockk() } returns blocking
    }
    private val target = FetchAppInfoUseCase(
        mockk<FetchAllConnectionsUseCase> { every { this@mockk() } returns connections },
        mockk<ObserveActiveUserUseCase> { every { this@mockk() } returns activeConnection },
        fetchStatusUseCase
    )

    @Test
    fun `the connections are there before the first answer`() = runTest {
        val appInfo = target().first()

        assertThat(appInfo.connections).containsExactly(connection, otherConnection)
        assertThat(appInfo.currentConnection).isEqualTo(connection)
        assertThat(appInfo.blocking).isEqualTo(Refreshed<BlockingStatus>(connection))
    }

    @Test
    fun `successes and failures are passed on as they are`() = runTest {
        for (news in listOf(refreshed(isOn, connection), notRefreshed(connection = connection))) {
            blocking.value = news

            assertThat(target().first().blocking).isEqualTo(news)
        }
    }

    @Test
    fun `the status of the previous Pi-hole is never shown for another one`() = runTest {
        blocking.value = refreshed(isOn, otherConnection)

        target().test {
            assertThat(awaitItem().blocking).isEqualTo(Refreshed<BlockingStatus>(connection))
            blocking.value = refreshed(isOn, connection)
            assertThat(awaitItem().blocking.lastSuccess?.value).isEqualTo(isOn)
        }
    }

    @Test
    fun `without connections the app does not fail`() = runTest {
        connections.value = Result.failure(Exception())
        activeConnection.value = Result.failure(Exception())

        val appInfo = target().first()

        assertThat(appInfo.connections).isEmpty()
        assertThat(appInfo.currentConnection).isEqualTo(ConnectionEntity.default)
        assertThat(appInfo.blocking.lastSuccess).isNull()
    }

    @Test
    fun `refresh and retry go to the status`() {
        target.refresh()
        verify(exactly = 1) { fetchStatusUseCase.refresh() }

        target.retry()
        verify(exactly = 1) { fetchStatusUseCase.retry() }
    }
}
