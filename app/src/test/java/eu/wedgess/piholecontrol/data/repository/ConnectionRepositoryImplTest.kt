package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import app.cash.sqldelight.db.QueryResult
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.toConnection
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.mappers.toData
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ConnectionChanged
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.util.UUID

class ConnectionRepositoryImplTest {

    @MockK
    private lateinit var connectionVersion6Dao: ConnectionDao

    @RelaxedMockK
    private lateinit var connectionSessions: ConnectionSessions

    private lateinit var dispatcherProvider: TestDispatcherProvider
    private lateinit var target: ConnectionRepository

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        dispatcherProvider = TestDispatcherProvider()
        target = spyk(
            ConnectionRepositoryImpl(
                connectionDao = connectionVersion6Dao,
                connectionSessions = connectionSessions,
                dispatcherProvider = dispatcherProvider
            )
        )
    }

    @Test
    fun `insert connection should succeed when dao operation is successful`() = runTest {
        val connectionEntity = ConnectionEntity.default
        val connectionData = ConnectionEntity.default.toData(sessionId = "session-id")
        coEvery { connectionVersion6Dao.insert(connectionData) } returns QueryResult.Value(1L)

        val result = target.insert(connectionEntity, "session-id")

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.insert(connectionData) }
    }

    @Test
    fun `insert connection should return failure when dao operation throws exception`() =
        runTest {
            val connectionEntity = ConnectionEntity.default
            val connectionData = connectionEntity.toData(sessionId = "session-id")
            coEvery { connectionVersion6Dao.insert(connectionData) } throws RuntimeException(
                "Insertion failed"
            )

            val result = target.insert(connectionEntity, "session-id")

            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
            verify { connectionVersion6Dao.insert(connectionData) }
        }

    @Test
    fun `checkHasConnections should return true when database has connections`() = runTest {
        every { connectionVersion6Dao.checkNotEmpty() } returns true

        val result = target.checkHasConnections()

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).isTrue()
        verify { connectionVersion6Dao.checkNotEmpty() }
    }

    @Test
    fun `checkHasConnections should return failure when dao operation throws exception`() =
        runTest {
            coEvery { connectionVersion6Dao.checkNotEmpty() } throws RuntimeException("Check failed")

            val result = target.checkHasConnections()

            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
            verify { connectionVersion6Dao.checkNotEmpty() }
        }

    @Test
    fun `fetchAll should emit list of connections when dao operation succeeds`() = runTest {
        val connections =
            listOf(ConnectionEntity.default, ConnectionEntity.default)
        every { connectionVersion6Dao.fetchAllAsFlow() } returns flowOf(
            connections.map { it.toConnection() }
        )

        target.fetchAll().test {
            val result = awaitItem()
            assertThat(result.isSuccess).isTrue()
            assertThat(result.getOrNull()).isEqualTo(connections)
            awaitComplete()
        }

        verify { connectionVersion6Dao.fetchAllAsFlow() }
    }

    @Test
    fun `fetchActiveFlow should emit active connection when dao operation succeeds`() = runTest {
        val connection = ConnectionEntity.default
        every { connectionVersion6Dao.fetchActiveFlow() } returns flowOf(connection.toConnection())

        target.fetchActiveFlow().test {
            val result = awaitItem()
            assertThat(result.isSuccess).isTrue()
            assertThat(result.getOrNull()).isEqualTo(connection)
            awaitComplete()
        }

        verify { connectionVersion6Dao.fetchActiveFlow() }
    }

    @Test
    fun `fetchById should return connection when dao operation succeeds`() = runTest {
        val connection = ConnectionEntity.default
        coEvery { connectionVersion6Dao.fetchById(any()) } returns connection.toConnection()

        val result = target.fetchById(UUID.randomUUID())

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).isEqualTo(connection)
        verify { connectionVersion6Dao.fetchById(any()) }
    }

    @Test
    fun `fetchById should return failure when dao operation throws exception`() = runTest {
        coEvery { connectionVersion6Dao.fetchById(any()) } throws RuntimeException("Fetch failed")

        val result = target.fetchById(UUID.randomUUID())

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.fetchById(any()) }
    }

    @Test
    fun `replace and rename - success`() = runTest {
        val connection = ConnectionEntity.default
        val replacement = connection.copy(host = "new.host")
        every { connectionVersion6Dao.replace(any(), any()) } returns true
        every { connectionVersion6Dao.rename(any(), any()) } returns true

        assertThat(target.replace(connection, replacement, "session-id").isSuccess).isTrue()
        assertThat(target.rename(connection, "New name").isSuccess).isTrue()

        verify { connectionVersion6Dao.replace(connection.toData(), replacement.toData("session-id")) }
        verify { connectionVersion6Dao.rename(connection.toData(), "New name") }
    }

    @Test
    fun `replace and rename - say that the connection was changed in the meantime`() = runTest {
        val connection = ConnectionEntity.default
        every { connectionVersion6Dao.replace(any(), any()) } returns false
        every { connectionVersion6Dao.rename(any(), any()) } returns false

        listOf(target.replace(connection, connection, ""), target.rename(connection, "New name")).forEach {
            assertThat(it.exceptionOrNull()).isInstanceOf(ConnectionChanged::class.java)
        }
        verify(exactly = 0) { connectionSessions.forgetRefusedSignIn(any()) }
    }

    @Test
    fun `deleteById - success`() = runTest {
        coEvery { connectionVersion6Dao.exists(any()) } returns true
        coEvery { connectionVersion6Dao.delete(any()) } returns QueryResult.Value(1L)

        val result = target.deleteById(UUID.randomUUID())

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.delete(any()) }
    }

    @Test
    fun `deleteById - failure`() = runTest {
        coEvery { connectionVersion6Dao.exists(any()) } returns true
        coEvery { connectionVersion6Dao.delete(any()) } throws RuntimeException("Deletion failed")

        val result = target.deleteById(UUID.randomUUID())

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.delete(any()) }
    }

    @Test
    fun `deleteAllMarkedForDeletion - success`() = runTest {
        coEvery { connectionVersion6Dao.fetchAll() } returns emptyList()
        coEvery { connectionVersion6Dao.deleteMarkedForDeletion() } returns QueryResult.Value(1L)

        val result = target.deleteAllMarkedForDeletion()

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.deleteMarkedForDeletion() }
    }

    @Test
    fun `deleteAllMarkedForDeletion - failure`() = runTest {
        coEvery { connectionVersion6Dao.fetchAll() } returns emptyList()
        coEvery { connectionVersion6Dao.deleteMarkedForDeletion() } throws RuntimeException("Deletion failed")

        val result = target.deleteAllMarkedForDeletion()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.deleteMarkedForDeletion() }
    }

    @Test
    fun `fetchActive - success`() = runTest {
        val connection = ConnectionEntity.default
        coEvery { connectionVersion6Dao.fetchActive() } returns connection.toConnection()

        val result = target.fetchActive()

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).isEqualTo(connection)
        verify { connectionVersion6Dao.fetchActive() }
    }

    @Test
    fun `fetchActive - failure`() = runTest {
        coEvery { connectionVersion6Dao.fetchActive() } throws RuntimeException("Fetch active connection failed")

        val result = target.fetchActive()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.fetchActive() }
    }

    @Test
    fun `setActiveById - success`() = runTest {
        val id = UUID.randomUUID()
        coEvery { connectionVersion6Dao.exists(any()) } returns true
        coEvery { connectionVersion6Dao.setActive(id) } returns QueryResult.Value(1L)

        val result = target.setActiveById(id)

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.setActive(id) }
    }

    @Test
    fun `setActiveById - failure`() = runTest {
        val id = UUID.randomUUID()
        coEvery { connectionVersion6Dao.exists(any()) } returns true
        coEvery { connectionVersion6Dao.setActive(id) } throws RuntimeException("Set active connection failed")

        val result = target.setActiveById(id)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.setActive(id) }
    }

    @Test
    fun `markForDeletion - success`() = runTest {
        val id = UUID.randomUUID()
        coEvery { connectionVersion6Dao.exists(id) } returns true
        coEvery { connectionVersion6Dao.markAsDeleted(id) } returns QueryResult.Value(1L)

        val result = target.markForDeletion(id)

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.markAsDeleted(id) }
    }

    @Test
    fun `markForDeletion - failure`() = runTest {
        val id = UUID.randomUUID()
        coEvery { connectionVersion6Dao.exists(id) } returns true
        coEvery {
            connectionVersion6Dao.markAsDeleted(id)
        } throws RuntimeException("Marking connection failed")

        val result = target.markForDeletion(id)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.markAsDeleted(id) }
    }

    @Test
    fun `unmarkAsDeleted - success`() = runTest {
        val id = UUID.randomUUID()
        coEvery { connectionVersion6Dao.exists(any()) } returns true
        coEvery { connectionVersion6Dao.unmarkAsDeleted(id) } returns QueryResult.Value(1L)

        val result = target.unmarkForDeletion(id)

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.unmarkAsDeleted(id) }
    }

    @Test
    fun `unmarkAsDeleted - failure`() = runTest {
        val id = UUID.randomUUID()
        coEvery { connectionVersion6Dao.exists(any()) } returns true
        coEvery {
            connectionVersion6Dao.unmarkAsDeleted(id)
        } throws RuntimeException("Marking connection failed")

        val result = target.unmarkForDeletion(id)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.unmarkAsDeleted(id) }
    }

    @Test
    fun `a renewed session does not look like a changed connection`() = runTest {
        val row = ConnectionEntity.default.toConnection()
        val rowsWithRenewedSession = flowOf(row.copy(Sid = "old"), row.copy(Sid = "new"))
        every { connectionVersion6Dao.fetchActiveFlow() } returns rowsWithRenewedSession
        every { connectionVersion6Dao.fetchAllAsFlow() } returns rowsWithRenewedSession.map { listOf(it) }

        assertThat(target.fetchActiveFlow().toList()).hasSize(1)
        assertThat(target.fetchAll().toList()).hasSize(1)
    }

    @Test
    fun `editing or removing a connection forgets its refused sign-in`() = runTest {
        val edited = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val removed = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val markedForDeletion = ConnectionEntity.default.copy(id = UUID.randomUUID(), isDeleted = true)
        every { connectionVersion6Dao.replace(any(), any()) } returns true
        every { connectionVersion6Dao.delete(any()) } returns QueryResult.Value(1L)
        every { connectionVersion6Dao.fetchAll() } returns listOf(edited, markedForDeletion).map { it.toConnection() }
        every { connectionVersion6Dao.deleteMarkedForDeletion() } returns QueryResult.Value(1L)

        target.replace(edited, edited.copy(password = "new"), "session-id")
        target.deleteById(removed.id)
        target.deleteAllMarkedForDeletion()

        listOf(edited, removed, markedForDeletion).forEach {
            verify(exactly = 1) { connectionSessions.forgetRefusedSignIn(it.id) }
        }
    }
}
