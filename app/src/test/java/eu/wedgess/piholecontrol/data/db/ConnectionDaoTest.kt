package eu.wedgess.piholecontrol.data.db

import TestDispatcherProvider
import android.database.sqlite.SQLiteException
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.PiHoleControlDatabase
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CredentialsUnavailable
import eu.wedgess.piholecontrol.fakes.InMemoryDatabase
import eu.wedgess.piholecontrol.fakes.InMemoryKeys
import io.ktor.http.URLProtocol
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class ConnectionDaoTest {

    private lateinit var driver: SqlDriver
    private lateinit var keys: InMemoryKeys
    private var isCleanupUnreadable = false
    private lateinit var database: PiHoleControlDatabase
    private lateinit var dao: ConnectionDao

    @Before
    fun setUp() {
        val inMemoryDatabase = InMemoryDatabase(::failingOnRequest)
        keys = inMemoryDatabase.keys
        driver = inMemoryDatabase.driver
        database = inMemoryDatabase.database
        dao = inMemoryDatabase.connectionDao(TestDispatcherProvider())
    }

    @After
    fun tearDown() {
        driver.close()
    }

    @Test
    fun `insert creates new connection`() {
        // Given a connection
        val connection = ConnectionEntity.default

        // When inserting the connection
        dao.insert(connection, sessionId = "")

        // Then the connection is stored in the database
        val storedConnection = dao.fetchAll().first()

        assertThat(storedConnection.name).isEqualTo(connection.name)
        assertThat(storedConnection.host).isEqualTo(connection.host)
    }

    @Test
    fun `delete removes connection`() {
        // Given a connection in the database
        val connection = ConnectionEntity.default
        dao.insert(connection, sessionId = "")

        // When deleting the connection
        dao.delete(connection.id)

        // Then the connection is removed
        val count = dao.fetchAll()
        assertThat(count).isEmpty()
    }

    @Test
    fun `update modifies existing connection`() {
        // Given a connection in the database
        val connection = ConnectionEntity.default
        dao.insert(connection, sessionId = "")

        // When updating the connection
        val updatedConnection = connection.copy(
            name = "Updated Name",
            host = "updated.host"
        )
        assertThat(dao.replace(connection, updatedConnection, "")).isTrue()

        // Then the connection is updated
        val storedConnection = dao.fetchAll().first { it.id == connection.id }

        assertThat(storedConnection.name).isEqualTo("Updated Name")
        assertThat(storedConnection.host).isEqualTo("updated.host")
    }

    @Test
    fun `setActive marks connection as active`() {
        // Given two connections in the database
        val connection1 = ConnectionEntity.default
        val connection2 =
            ConnectionEntity.default.copy(id = UUID.randomUUID())
        dao.insert(connection1, sessionId = "")
        dao.insert(connection2, sessionId = "")

        // When setting connection2 as active
        dao.setActive(connection2.id)

        // Then only connection2 is active
        val activeConnections = dao.fetchAll().filter { it.isActive }

        assertThat(activeConnections).hasSize(1)
        assertThat(activeConnections.first().id).isEqualTo(connection2.id)
    }

    @Test
    fun `markAsDeleted marks connection for deletion`() {
        // Given a connection in the database
        val connection = ConnectionEntity.default
        dao.insert(connection, sessionId = "")

        // When marking for deletion
        dao.markAsDeleted(connection.id)

        // Then the connection is marked as deleted
        val isDeleted = dao.fetchAll().first { it.id == connection.id }.isDeleted

        assertThat(isDeleted).isTrue()
    }

    @Test
    fun `unmarkAsDeleted unmarks connection for deletion`() {
        // Given a deleted connection
        val connection = ConnectionEntity.default
        dao.insert(connection, sessionId = "")
        dao.markAsDeleted(connection.id)

        // When unmarking for deletion
        dao.unmarkAsDeleted(connection.id)

        // Then the connection is not marked as deleted
        val isDeleted = dao.fetchAll().first { it.id == connection.id }.isDeleted

        assertThat(isDeleted).isFalse()
    }

    @Test
    fun `fetchAllAsFlow returns all connections`() = runTest {
        // Given a connection in the database
        val id = UUID.randomUUID()
        insertTestConnection(id)

        // When fetching all connections
        val connections = dao.fetchAllAsFlow().first()

        // Then the connection is returned
        assertThat(connections).hasSize(1)
        assertThat(connections.first().id).isEqualTo(id)
    }

    @Test
    fun `fetchById returns correct connection`() = runTest {
        // Given a connection in the database
        val id = UUID.randomUUID()
        insertTestConnection(id)

        // When fetching by ID
        val connection = dao.fetchById(id)

        // Then the correct connection is returned
        assertThat(connection.id).isEqualTo(id)
    }

    @Test
    fun `fetchActive returns active connection`() = runTest {
        // Given an active connection in the database
        val id = UUID.randomUUID()
        insertTestConnection(id)

        // When fetching active connection
        val connection = dao.fetchActive()

        // Then the active connection is returned
        assertThat(connection?.id).isEqualTo(id)
        assertThat(connection?.isActive).isTrue()
    }

    @Test
    fun `fetchActiveFlow emits active connection`() = runTest {
        // Given an active connection in the database
        val id = UUID.randomUUID()
        insertTestConnection(id)

        // When observing active connection
        val connection = dao.fetchActiveFlow().first()

        // Then the active connection is emitted
        assertThat(connection?.id).isEqualTo(id)
        assertThat(connection?.isActive).isTrue()
    }

    @Test
    fun `checkNotEmpty returns true when database has connections`() = runTest {
        // Given a connection in the database
        insertTestConnection(UUID.randomUUID())

        // When checking if database is not empty
        val isNotEmpty = dao.checkNotEmpty()

        // Then returns true
        assertThat(isNotEmpty).isTrue()
    }

    @Test
    fun `checkNotEmpty returns false when database is empty`() = runTest {
        // When checking if empty database is not empty
        val isNotEmpty = dao.checkNotEmpty()

        // Then returns false
        assertThat(isNotEmpty).isFalse()
    }

    @Test
    fun `renaming a connection keeps its session`() {
        val connection = ConnectionEntity.default
        dao.insert(connection, sessionId = "session-id")

        assertThat(dao.rename(connection, "New name")).isTrue()

        assertThat(dao.fetchById(connection.id).name).isEqualTo("New name")
        assertThat(dao.sessionId(dao.fetchById(connection.id))).isEqualTo("session-id")
    }

    @Test
    fun `changing the server or a password replaces the session`() {
        listOf<ConnectionEntity.() -> ConnectionEntity>(
            { copy(host = "other.host") },
            { copy(port = port + 1) },
            { copy(password = "other-password") },
            { copy(apiPath = "/other") },
            { copy(authPassword = "other-proxy-password") },
            { copy(certificateTrust = CertificateTrust.UserAuthorities) }
        ).forEach { change ->
            val connection = ConnectionEntity.default.copy(id = UUID.randomUUID())
            dao.insert(connection, sessionId = "session-id")

            val replacement = connection.change()
            assertThat(dao.replace(connection, replacement, "new-session")).isTrue()

            assertThat(dao.fetchById(connection.id)).isEqualTo(replacement)
            assertThat(dao.sessionId(replacement)).isEqualTo("new-session")
        }
    }

    @Test
    fun `an edit changes nothing when the connection was edited or removed since it was read`() {
        val connection = ConnectionEntity.default
        val replacement = connection.copy(host = "new.host")
        fun assertRefused() {
            val stored = dao.fetchByIdOrNull(connection.id)
            assertThat(dao.replace(connection, replacement, "new-session")).isFalse()
            assertThat(dao.rename(connection, "New name")).isFalse()
            assertThat(dao.fetchByIdOrNull(connection.id)).isEqualTo(stored)
        }

        assertRefused()
        listOf(
            connection.copy(host = "other.host"),
            connection.copy(name = "Other name")
        ).forEach { stored ->
            dao.insert(stored, sessionId = "session")
            assertRefused()
            dao.delete(connection.id)
        }
        dao.insert(connection, sessionId = "session")
        dao.markAsDeleted(connection.id)
        assertRefused()
    }

    @Test
    fun `storing a session changes nothing else and only this connection`() {
        val connection = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val otherConnection = ConnectionEntity.default.copy(id = UUID.randomUUID())
        listOf(connection, otherConnection).forEach { dao.insert(it, sessionId = "old") }
        val before = dao.fetchById(connection.id)

        val isStored = dao.storeSession(connection, "new")

        assertThat(isStored).isTrue()
        assertThat(dao.fetchById(connection.id)).isEqualTo(before)
        assertThat(dao.sessionId(before)).isEqualTo("new")
        assertThat(dao.sessionId(dao.fetchById(otherConnection.id))).isEqualTo("old")
    }

    @Test
    fun `a session is not stored for a connection that was edited or removed`() {
        val connection = ConnectionEntity.default
        assertThat(dao.storeSession(connection, "new")).isFalse()
        dao.insert(connection, sessionId = "old")
        dao.replace(connection, connection.copy(host = "other.host"), "")

        assertThat(dao.storeSession(connection, "new")).isFalse()

        assertThat(dao.sessionId(dao.fetchById(connection.id))).isEmpty()
    }

    private fun insertTestConnection(id: UUID) {
        database.connectionQueries.insert(
            id = id,
            name = "Test Connection",
            protocol = URLProtocol.HTTP,
            host = "localhost",
            port = 80,
            apiPath = "/api",
            authUsername = "",
            needsCertificateReview = false,
            certificatePolicy = 0,
            certificateFingerprint = null,
            encryptedPassword = null,
            encryptedAuthPassword = null,
            encryptedSid = null
        )
    }

    @Test
    fun `while the key store does not answer, nothing says that the connection was changed`() {
        val connection = ConnectionEntity.default.copy(password = "synthetic-password")
        dao.insert(connection, sessionId = "synthetic-session")
        keys.isBroken = true

        assertThrows(CredentialsUnavailable::class.java) { dao.sessionId(connection) }
        assertThrows(CredentialsUnavailable::class.java) { dao.rename(connection, "Attic") }

        keys.isBroken = false
        assertThat(dao.fetchById(connection.id).name).isEqualTo(connection.name)
    }

    @Test
    fun `a save that was written is not reported as failed when the clean-up cannot be checked`() {
        val connection = ConnectionEntity.default
        dao.insert(connection, sessionId = "")
        isCleanupUnreadable = true

        assertThat(dao.replace(connection, connection.copy(host = "updated.host"), "")).isTrue()
    }

    @Test
    fun `a refused write is reported and leaves what was saved`() {
        val connection = ConnectionEntity.default.copy(password = "synthetic-password")
        dao.insert(connection, sessionId = "synthetic-session")
        listOf("UPDATE", "INSERT").forEach {
            driver.execute(
                null,
                "CREATE TRIGGER refuse_$it BEFORE $it ON Connection BEGIN SELECT RAISE(ABORT, 'disk full'); END",
                0
            )
        }

        assertThrows(SQLiteException::class.java) {
            dao.replace(connection, connection.copy(host = "updated.host"), "other-session")
        }
        assertThrows(SQLiteException::class.java) { dao.rename(connection, "Attic") }
        assertThrows(SQLiteException::class.java) {
            dao.insert(connection.copy(id = UUID.randomUUID()), sessionId = "other-session")
        }

        assertThat(dao.fetchAll()).containsExactly(connection)
        assertThat(dao.sessionId(connection)).isEqualTo("synthetic-session")
    }

    private fun failingOnRequest(driver: SqlDriver): SqlDriver = object : SqlDriver by driver {
        override fun <R> executeQuery(
            identifier: Int?,
            sql: String,
            mapper: (SqlCursor) -> QueryResult<R>,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?
        ): QueryResult<R> {
            check(!isCleanupUnreadable || "PendingCleanup" !in sql) { "synthetic failure" }
            return driver.executeQuery(identifier, sql, mapper, parameters, binders)
        }
    }

    @Test
    fun `how certificates are trusted is stored as it is`() {
        listOf(
            CertificateTrust.Standard,
            CertificateTrust.UserAuthorities,
            CertificateTrust.Approved("synthetic-fingerprint")
        ).forEach {
            val connection = ConnectionEntity.default.copy(
                id = UUID.randomUUID(),
                protocol = URLProtocol.HTTPS,
                certificateTrust = it
            )
            dao.insert(connection, sessionId = "")

            assertThat(dao.fetchById(connection.id).certificateTrust).isEqualTo(it)
        }
    }

    /** The result of a check belongs to the address that was checked. */
    @Test
    fun `a check does not count for a connection that was changed or removed meanwhile`() {
        val checked = ConnectionEntity.default.copy(protocol = URLProtocol.HTTPS, needsCertificateReview = true)
        dao.insert(checked, sessionId = "")
        dao.replace(checked, checked.copy(host = "other.invalid"), sessionId = "")

        dao.completeCertificateReview(checked)

        assertThat(dao.fetchById(checked.id).needsCertificateReview).isTrue()
        dao.delete(checked.id)
        assertThat(dao.needsCertificateReview(checked)).isFalse()
        dao.completeCertificateReview(checked)
    }

    @Test
    fun `a damaged row is left out, counted, and can be removed`() = runTest {
        val sound = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Sound")
        val damaged = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Damaged")
        dao.insert(sound, sessionId = "")
        dao.insert(damaged, sessionId = "")
        driver.execute(null, "UPDATE Connection SET Id = 'not an id' WHERE Id = '${damaged.id}'", 0)

        assertThat(dao.fetchAllAsFlow().first().map { it.name }).containsExactly("Sound")
        assertThat(dao.countUnreadableAsFlow().first()).isEqualTo(1)

        dao.deleteUnreadable()

        assertThat(dao.countUnreadableAsFlow().first()).isEqualTo(0)
        assertThat(dao.fetchEvery().map { it.name }).containsExactly("Sound")
        // It was the selected one, so another is selected now.
        assertThat(dao.fetchActive()?.name).isEqualTo("Sound")
    }
}
