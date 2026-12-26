package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import app.cash.sqldelight.db.QueryResult
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ConnectionChanged
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import eu.wedgess.piholecontrol.fakes.InMemoryDatabase
import io.mockk.MockKAnnotations
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.just
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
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
                httpClients = mockk(relaxed = true),
                dispatcherProvider = dispatcherProvider
            )
        )
    }

    @Test
    fun `insert connection should succeed when dao operation is successful`() = runTest {
        val connectionEntity = ConnectionEntity.default
        coEvery { connectionVersion6Dao.insert(connectionEntity, "session-id") } returns QueryResult.Value(1L)

        val result = target.insert(connectionEntity, "session-id")

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.insert(connectionEntity, "session-id") }
    }

    @Test
    fun `insert connection should return failure when dao operation throws exception`() =
        runTest {
            val connectionEntity = ConnectionEntity.default
            coEvery { connectionVersion6Dao.insert(connectionEntity, "session-id") } throws RuntimeException(
                "Insertion failed"
            )

            val result = target.insert(connectionEntity, "session-id")

            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
            verify { connectionVersion6Dao.insert(connectionEntity, "session-id") }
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
            connections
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
        every { connectionVersion6Dao.fetchActiveFlow() } returns flowOf(connection)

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
        coEvery { connectionVersion6Dao.fetchById(any()) } returns connection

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
        every { connectionVersion6Dao.replace(any(), any(), any()) } returns true
        every { connectionVersion6Dao.rename(any(), any()) } returns true

        assertThat(target.replace(connection, replacement, "session-id").isSuccess).isTrue()
        assertThat(target.rename(connection, "New name").isSuccess).isTrue()

        verify { connectionVersion6Dao.replace(connection, replacement, "session-id") }
        verify { connectionVersion6Dao.rename(connection, "New name") }
    }

    @Test
    fun `replace and rename - say that the connection was changed in the meantime`() = runTest {
        val connection = ConnectionEntity.default
        every { connectionVersion6Dao.replace(any(), any(), any()) } returns false
        every { connectionVersion6Dao.rename(any(), any()) } returns false

        listOf(target.replace(connection, connection, ""), target.rename(connection, "New name")).forEach {
            assertThat(it.exceptionOrNull()).isInstanceOf(ConnectionChanged::class.java)
        }
        verify(exactly = 0) { connectionSessions.forgetRefusedSignIn(any()) }
    }

    @Test
    fun `deleteById - success`() = runTest {
        coEvery { connectionVersion6Dao.delete(any()) } just Runs

        val result = target.deleteById(UUID.randomUUID())

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.delete(any()) }
    }

    @Test
    fun `deleteById - failure`() = runTest {
        coEvery { connectionVersion6Dao.delete(any()) } throws RuntimeException("Deletion failed")

        val result = target.deleteById(UUID.randomUUID())

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.delete(any()) }
    }

    @Test
    fun `deleteAllMarkedForDeletion - success`() = runTest {
        coEvery { connectionVersion6Dao.idsMarkedForDeletion() } returns emptyList()
        coEvery { connectionVersion6Dao.deleteMarkedForDeletion() } just Runs

        val result = target.deleteAllMarkedForDeletion()

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.deleteMarkedForDeletion() }
    }

    @Test
    fun `deleteAllMarkedForDeletion - failure`() = runTest {
        coEvery { connectionVersion6Dao.idsMarkedForDeletion() } returns emptyList()
        coEvery { connectionVersion6Dao.deleteMarkedForDeletion() } throws RuntimeException("Deletion failed")

        val result = target.deleteAllMarkedForDeletion()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.deleteMarkedForDeletion() }
    }

    @Test
    fun `fetchActive - success`() = runTest {
        val connection = ConnectionEntity.default
        coEvery { connectionVersion6Dao.fetchActive() } returns connection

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
        coEvery { connectionVersion6Dao.setActive(id) } returns QueryResult.Value(1L)

        val result = target.setActiveById(id)

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.setActive(id) }
    }

    @Test
    fun `setActiveById - failure`() = runTest {
        val id = UUID.randomUUID()
        coEvery { connectionVersion6Dao.setActive(id) } throws RuntimeException("Set active connection failed")

        val result = target.setActiveById(id)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(RuntimeException::class.java)
        verify { connectionVersion6Dao.setActive(id) }
    }

    @Test
    fun `markForDeletion - success`() = runTest {
        val id = UUID.randomUUID()
        coEvery { connectionVersion6Dao.markAsDeleted(id) } returns QueryResult.Value(1L)

        val result = target.markForDeletion(id)

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.markAsDeleted(id) }
    }

    @Test
    fun `markForDeletion - failure`() = runTest {
        val id = UUID.randomUUID()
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
        coEvery { connectionVersion6Dao.unmarkAsDeleted(id) } returns QueryResult.Value(1L)

        val result = target.unmarkForDeletion(id)

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.unmarkAsDeleted(id) }
    }

    @Test
    fun `unmarkAsDeleted - failure`() = runTest {
        val id = UUID.randomUUID()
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
        val database = InMemoryDatabase()
        val dao = database.connectionDao(dispatcherProvider)
        val connection = ConnectionEntity.default.copy(password = "password")
        dao.insert(connection, sessionId = "old")
        val repository = ConnectionRepositoryImpl(dao, connectionSessions, mockk(relaxed = true), dispatcherProvider)

        repository.fetchActiveFlow().test {
            assertThat(awaitItem().getOrThrow()).isEqualTo(connection)
            assertThat(dao.storeSession(connection, "new")).isTrue()
            expectNoEvents()
        }
        repository.fetchAll().test {
            assertThat(awaitItem().getOrThrow()).containsExactly(connection)
            assertThat(dao.storeSession(connection, "newer")).isTrue()
            expectNoEvents()
        }
        database.driver.close()
    }

    @Test
    fun `editing or removing a connection forgets its refused sign-in`() = runTest {
        val edited = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val removed = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val markedForDeletion = ConnectionEntity.default.copy(id = UUID.randomUUID(), isDeleted = true)
        every { connectionVersion6Dao.replace(any(), any(), any()) } returns true
        every { connectionVersion6Dao.delete(any()) } just Runs
        every { connectionVersion6Dao.idsMarkedForDeletion() } returns listOf(markedForDeletion.id)
        every { connectionVersion6Dao.deleteMarkedForDeletion() } just Runs

        target.replace(edited, edited.copy(password = "new"), "session-id")
        target.deleteById(removed.id)
        target.deleteAllMarkedForDeletion()

        listOf(edited, removed, markedForDeletion).forEach {
            verify(exactly = 1) { connectionSessions.forgetRefusedSignIn(it.id) }
        }
    }

    @Test
    fun `deleting an old password also lets the connection sign in again`() = runTest {
        val id = UUID.randomUUID()
        every { connectionVersion6Dao.deleteClearTextPasswords(id) } just Runs

        val result = target.deleteClearTextPasswords(id)

        assertThat(result.isSuccess).isTrue()
        verify { connectionVersion6Dao.deleteClearTextPasswords(id) }
        verify { connectionSessions.forgetRefusedSignIn(id) }
    }
}
