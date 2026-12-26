package eu.wedgess.piholecontrol.data.db

import TestDispatcherProvider
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.PiHoleControlDatabase
import eu.wedgess.piholecontrol.data.security.SecretCipher
import eu.wedgess.piholecontrol.data.security.SecretKeys
import eu.wedgess.piholecontrol.data.utils.sqldelight.portAdapter
import eu.wedgess.piholecontrol.data.utils.sqldelight.protocolAdapter
import eu.wedgess.piholecontrol.data.utils.sqldelight.uuidAdapter
import eu.wedgess.piholecontrol.di.DatabaseModule
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.CredentialProblem
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CredentialsNotStored
import eu.wedgess.piholecontrol.fakes.InMemoryKeys
import io.ktor.http.URLProtocol
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import timber.log.Timber
import java.io.File
import java.security.KeyStoreException
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKey

/**
 * PHC-016. A database file as the published version leaves it, opened with the driver of the app. The searches read the
 * stored bytes, so they do not rely on what the app says about itself.
 */
@RunWith(AndroidJUnit4::class)
class StoredPasswordUpgradeTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = context.getDatabasePath("piholecontrol.db")
    private val keys = InMemoryKeys()
    private val openDrivers = mutableListOf<SqlDriver>()

    private val home = connection("home", password = "marker-home-password", isActive = true)
    private val office = connection(
        "office",
        password = "marker-office-pässwörd-密码",
        authUsername = "proxy-user",
        authPassword = "marker-office-proxy"
    )
    private val open = connection("open", password = "")
    private val removed = connection("removed", password = "marker-removed-password").copy(isDeleted = true)
    private val secrets = listOf(
        "marker-home-password",
        "marker-office-pässwörd-密码",
        "marker-office-proxy",
        "marker-removed-password",
        "marker-old-session",
        "marker-earlier-row"
    )

    @After
    fun tearDown() {
        openDrivers.forEach { it.close() }
    }

    @Test
    fun `an upgrade keeps every connection and leaves no clear text in any database file`() {
        createPublishedDatabase()
        assertThat(secretsInFiles()).containsExactlyElementsIn(secrets)

        val app = start()

        assertThat(app.dao.fetchAll()).containsExactly(home, office, open, removed)
        assertThat(app.dao.fetchActive()).isEqualTo(home)
        assertThat(app.dao.sessionId(home)).isEmpty()
        assertThat(secretsInFiles()).isEmpty()
        assertThat(app.pendingCleanup()).isFalse()
        assertThat(keys.keysMade).isEqualTo(1)
    }

    @Test
    fun `deleted and replaced values are overwritten in the file`() {
        assertThat(start().number("PRAGMA secure_delete")).isEqualTo(1)
    }

    @Test
    fun `later starts change nothing`() {
        createPublishedDatabase()
        val first = start()
        first.dao.fetchAll()
        val stored = first.storedSecrets()
        first.driver.close()

        val later = start()

        assertThat(later.dao.fetchAll()).containsExactly(home, office, open, removed)
        assertThat(later.storedSecrets()).isEqualTo(stored)
        assertThat(keys.keysMade).isEqualTo(1)
    }

    @Test
    fun `reads that arrive together during an upgrade all get the secured connections`() {
        createPublishedDatabase()
        val app = start()
        val pool = Executors.newFixedThreadPool(4)

        val reads = pool.invokeAll(List(12) { java.util.concurrent.Callable { app.dao.fetchAll() } })
            .map { it.get(30, TimeUnit.SECONDS) }
        pool.shutdown()

        reads.forEach { assertThat(it).containsExactly(home, office, open, removed) }
        assertThat(keys.keysMade).isEqualTo(1)
    }

    @Test
    fun `without a key store nothing is lost and nothing is used, until it works again`() {
        createPublishedDatabase()
        keys.isBroken = true
        val app = start()

        val stored = app.dao.fetchAll().associateBy { it.id }

        assertThat(stored.getValue(home.id).credentialProblem).isEqualTo(CredentialProblem.NotYetSecured)
        assertThat(stored.getValue(home.id).password).isEmpty()
        assertThat(stored.getValue(office.id).authPassword).isEmpty()
        assertThat(stored.getValue(open.id)).isEqualTo(open)
        assertThat(app.pendingCleanup()).isTrue()
        assertThat(secretsInFiles()).contains("marker-home-password")
        assertThat(app.dao.recover(home.id)).isFalse()

        keys.isBroken = false
        listOf(home, office, removed).forEach { assertThat(app.dao.recover(it.id)).isTrue() }

        assertThat(app.dao.fetchAll()).containsExactly(home, office, open, removed)
        assertThat(secretsInFiles()).isEmpty()
        assertThat(app.pendingCleanup()).isFalse()
    }

    @Test
    fun `a failed upgrade is logged without any password`() {
        createPublishedDatabase()
        ShadowLog.clear()
        Timber.plant(Timber.DebugTree())
        keys.isBroken = true

        start().dao.fetchAll()

        val logged = ShadowLog.getLogs().joinToString { "${it.msg} ${it.throwable?.stackTraceToString()}" }
        Timber.uprootAll()
        assertThat(logged).contains("A saved password could not be encrypted")
        secrets.forEach { assertThat(logged).doesNotContain(it) }
    }

    @Test
    fun `the next start finishes what a failed one left`() {
        createPublishedDatabase()
        keys.isBroken = true
        start().also { it.dao.fetchAll() }.driver.close()
        keys.isBroken = false

        assertThat(start().dao.fetchAll()).containsExactly(home, office, open, removed)
        assertThat(secretsInFiles()).isEmpty()
    }

    @Test
    fun `one connection that cannot be encrypted does not hold back the others`() {
        createPublishedDatabase()
        // The first encryption of the second connection fails.
        var calls = 0
        val failingOnce = object : SecretKeys by keys {
            override fun findOrCreate(): SecretKey {
                if (++calls == 2) throw KeyStoreException("synthetic failure")
                return keys.findOrCreate()
            }
        }

        val problems = start(failingOnce).dao.fetchAll().associate { it.name to it.credentialProblem }

        assertThat(problems).containsExactly(
            "home",
            null,
            "office",
            CredentialProblem.NotYetSecured,
            "open",
            null,
            "removed",
            null
        )
        assertThat(secretsInFiles()).containsAtLeast("marker-office-pässwörd-密码", "marker-office-proxy")
        assertThat(secretsInFiles()).doesNotContain("marker-home-password")
    }

    @Test
    fun `a row that cannot be decoded does not take the other connections with it`() {
        createPublishedDatabase()
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                "INSERT INTO Connection (Id, Name, Protocol, Host, Port, Password) " +
                    "VALUES ('damaged', 'x', 'http', 'h', 80, 'p')"
            )
            db.execSQL("UPDATE Connection SET Active = 1 WHERE Id = '${home.id}'")
        }
        val app = start()

        assertThat(app.dao.fetchActive()).isEqualTo(home)
        assertThat(app.dao.fetchById(office.id)).isEqualTo(office)
        assertThat(secretsInFiles()).isEmpty()
        // The damaged row keeps what it had, so the file is not reported as clean.
        assertThat(app.pendingCleanup()).isTrue()
    }

    @Test
    fun `a row that cannot be decoded is left out of every list, also when it was the selected one`(): Unit =
        runBlocking {
            createPublishedDatabase()
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("UPDATE Connection SET Active = 0")
                db.execSQL(
                    "INSERT INTO Connection (Id, Name, Protocol, Host, Port, Password, Active) " +
                        "VALUES ('damaged', 'x', 'http', 'h', 80, 'p', 1)"
                )
            }
            val dao = start().dao

            val names = listOf("home", "office", "open", "removed")
            assertThat(dao.fetchAll().map { it.name }).containsExactlyElementsIn(names)
            assertThat(dao.fetchAllAsFlow().first().map { it.name }).containsExactlyElementsIn(names)
            assertThat(dao.fetchActive()).isNull()
            assertThat(dao.fetchActiveFlow().first()).isNull()

            dao.setActive(office.id)
            assertThat(dao.fetchActiveFlow().first()).isEqualTo(office.copy(isActive = true))
            dao.markAsDeleted(home.id)
            dao.deleteMarkedForDeletion()
            assertThat(dao.fetchAll().map { it.name }).containsExactly("office", "open")
        }

    @Test
    fun `a value of the wrong kind in one row does not take the other connections with it`() {
        createPublishedDatabase()
        val app = start()
        app.dao.fetchAll()

        app.driver.execute(null, "UPDATE Connection SET Name = X'00' WHERE Id = '${office.id}'", 0)
        app.driver.execute(null, "UPDATE Connection SET Port = 'eighty' WHERE Id = '${open.id}'", 0)

        assertThat(app.dao.fetchAll().map { it.name }).containsAtLeast("home", "removed")
        assertThat(app.dao.fetchAll().map { it.id }).doesNotContain(office.id)
    }

    @Test
    fun `a value that does not read back keeps the clear text`() {
        createPublishedDatabase()
        // Reading uses another key than writing did.
        val wrongKeyForReading = object : SecretKeys by keys {
            override fun find(): SecretKey = InMemoryKeys.newKey()
            override fun findOrCreate(): SecretKey = keys.findOrCreate()
        }
        val app = start(wrongKeyForReading)

        app.dao.fetchAll()

        val row = app.database.connectionQueries.selectById(home.id).executeAsOne()
        assertThat(row.Password).isEqualTo(home.password)
        assertThat(row.EncryptedPassword).isNull()
    }

    @Test
    fun `a database that refuses the write keeps the connection as it was`() {
        createPublishedDatabase()
        val app = start()
        app.driver.execute(
            null,
            "CREATE TRIGGER refuse BEFORE UPDATE OF Password ON Connection WHEN old.Id = '${office.id}' " +
                "BEGIN SELECT RAISE(ABORT, 'synthetic'); END",
            0
        )

        assertThat(app.dao.fetchByIdOrNull(office.id)?.credentialProblem).isEqualTo(CredentialProblem.NotYetSecured)
        app.driver.execute(null, "DROP TRIGGER refuse", 0)
        assertThat(app.dao.recover(office.id)).isTrue()

        assertThat(app.dao.fetchByIdOrNull(office.id)).isEqualTo(office)
        assertThat(secretsInFiles()).isEmpty()
    }

    @Test
    fun `an upgrade that stopped after one connection continues with the rest`() {
        createPublishedDatabase()
        val stopped = start()
        assertThat(stopped.security.secure(home.id)).isTrue()
        stopped.driver.close()

        assertThat(start().dao.fetchAll()).containsExactly(home, office, open, removed)
        assertThat(secretsInFiles()).isEmpty()
    }

    @Test
    fun `an encrypted value is never replaced by clear text beside it`() {
        val app = start()
        app.dao.insert(home.copy(password = "newer"), sessionId = "")
        app.driver.execute(null, "UPDATE Connection SET Password = 'marker-home-password'", 0)

        assertThat(app.security.secure(home.id)).isTrue()

        assertThat(app.dao.fetchById(home.id).password).isEqualTo("newer")
    }

    @Test
    fun `a proxy password that does not read back keeps both passwords in clear text`() {
        createPublishedDatabase()
        // The key read with the second time is another one.
        var reads = 0
        val failingSecondRead = object : SecretKeys by keys {
            override fun find(): SecretKey? = if (++reads == 2) InMemoryKeys.newKey() else keys.find()
            override fun findOrCreate(): SecretKey = keys.findOrCreate()
        }
        val app = start(failingSecondRead)

        assertThat(app.security.secure(office.id)).isFalse()

        val row = app.database.connectionQueries.selectById(office.id).executeAsOne()
        assertThat(row.Password).isEqualTo(office.password)
        assertThat(row.AuthPassword).isEqualTo(office.authPassword)
        assertThat(row.EncryptedPassword).isNull()
        assertThat(row.EncryptedAuthPassword).isNull()
    }

    @Test
    fun `an encrypted proxy password is kept as well`() {
        val app = start()
        app.dao.insert(office.copy(authPassword = "newer"), sessionId = "")
        app.driver.execute(null, "UPDATE Connection SET AuthPassword = 'marker-office-proxy'", 0)

        assertThat(app.security.secure(office.id)).isTrue()

        assertThat(app.dao.fetchById(office.id).authPassword).isEqualTo("newer")
    }

    @Test
    fun `a journal that would be kept between transactions is not`() {
        createPublishedDatabase()
        val app = start()
        app.driver.executeQuery(null, "PRAGMA journal_mode = PERSIST", { QueryResult.Value(it.next().value) }, 0)

        app.dao.fetchAll()

        assertThat(app.pendingCleanup()).isFalse()
        assertThat(secretsInFiles()).isEmpty()
    }

    @Test
    fun `without connections there is nothing to read, to remove or to recover`() {
        val app = start()

        assertThat(app.dao.fetchActive()).isNull()
        assertThat(app.dao.recover(home.id)).isFalse()
        assertThat(app.security.secure(home.id)).isFalse()
        app.dao.deleteMarkedForDeletion()
        assertThat(keys.keysMade).isEqualTo(0)
    }

    @Test
    fun `the cleanup stays pending when the file cannot be rewritten, and a later start does it`() {
        createPublishedDatabase()
        val full = start(wrap = { driver ->
            object : SqlDriver by driver {
                override fun execute(
                    identifier: Int?,
                    sql: String,
                    parameters: Int,
                    binders: (SqlPreparedStatement.() -> Unit)?
                ): QueryResult<Long> {
                    check(sql != "VACUUM") { "synthetic: disk full" }
                    return driver.execute(identifier, sql, parameters, binders)
                }
            }
        })

        assertThat(full.dao.fetchAll()).containsExactly(home, office, open, removed)
        assertThat(full.pendingCleanup()).isTrue()
        full.driver.close()

        val later = start()
        later.dao.fetchAll()

        assertThat(later.pendingCleanup()).isFalse()
        assertThat(secretsInFiles()).isEmpty()
    }

    @Test
    fun `the cleanup is not done while a transaction is open`() {
        createPublishedDatabase()
        val app = start()
        app.dao.fetchAll()
        app.database.connectionQueries.requireCleanup()

        app.database.transaction { app.security.removeLeftovers() }

        assertThat(app.pendingCleanup()).isTrue()
    }

    @Test
    fun `an old password can be removed without a key store`() {
        createPublishedDatabase()
        keys.isBroken = true
        val app = start()
        app.dao.fetchAll()

        listOf(home, office, removed).forEach { app.dao.deleteClearTextPasswords(it.id) }

        val stored = app.dao.fetchById(office.id)
        assertThat(stored).isEqualTo(office.copy(password = "", authPassword = ""))
        assertThat(secretsInFiles()).isEmpty()
        assertThat(app.pendingCleanup()).isFalse()
    }

    @Test
    fun `removing a connection that still has clear text removes it from the file`() {
        createPublishedDatabase()
        keys.isBroken = true
        val app = start()
        app.dao.fetchAll()

        app.dao.delete(office.id)
        app.dao.deleteMarkedForDeletion()

        assertThat(secretsInFiles()).containsNoneOf(
            "marker-office-pässwörd-密码",
            "marker-office-proxy",
            "marker-removed-password"
        )
        assertThat(app.pendingCleanup()).isTrue()
    }

    @Test
    fun `entering the password again replaces the clear text`() {
        createPublishedDatabase()
        keys.isBroken = true
        val app = start()
        val unsecured = app.dao.fetchById(home.id)
        keys.isBroken = false

        val entered = unsecured.copy(password = "marker-entered", credentialProblem = null)
        assertThat(app.dao.replace(unsecured, entered, sessionId = "marker-new-session")).isTrue()

        assertThat(app.dao.fetchById(home.id)).isEqualTo(entered)
        assertThat(secretsInFiles()).containsNoneOf("marker-home-password", "marker-entered", "marker-new-session")
    }

    @Test
    fun `a lost key leaves the connection and asks for the passwords again`() {
        createPublishedDatabase()
        val before = start()
        before.dao.fetchAll()
        before.driver.close()
        keys.key = null

        val app = start()
        val lost = app.dao.fetchById(office.id)

        assertThat(lost).isEqualTo(
            office.copy(password = "", authPassword = "", credentialProblem = CredentialProblem.Unreadable)
        )
        assertThat(app.dao.recover(office.id)).isFalse()
        assertThat(keys.keysMade).isEqualTo(1)

        assertThat(app.dao.replace(lost, office, sessionId = "session")).isTrue()
        assertThat(app.dao.fetchById(office.id)).isEqualTo(office)
        assertThat(keys.keysMade).isEqualTo(2)
    }

    @Test
    fun `a damaged value affects its own connection only`() {
        val app = start()
        app.dao.insert(home, sessionId = "session")
        app.dao.insert(office, sessionId = "session")
        app.driver.execute(
            null,
            "UPDATE Connection SET EncryptedPassword = x'01AA', EncryptedSid = x'01AA' WHERE Id = '${home.id}'",
            0
        )

        assertThat(app.dao.fetchById(home.id).credentialProblem).isEqualTo(CredentialProblem.Unreadable)
        assertThat(app.dao.fetchById(office.id).credentialProblem).isNull()
        assertThat(app.dao.sessionId(app.dao.fetchById(home.id))).isEmpty()
    }

    @Test
    fun `nothing that is saved now is in the files in clear text`() {
        val app = start()
        app.dao.insert(office, sessionId = "marker-session")
        val renamed = office.copy(password = "marker-changed-password")
        assertThat(app.dao.replace(office, renamed, sessionId = "marker-replaced-session")).isTrue()
        assertThat(app.dao.storeSession(renamed, "marker-renewed-session")).isTrue()

        assertThat(app.dao.sessionId(renamed)).isEqualTo("marker-renewed-session")
        assertThat(
            markersInFiles(
                "marker-office",
                "marker-session",
                "marker-changed",
                "marker-replaced",
                "marker-renewed"
            )
        ).isEmpty()
    }

    @Test
    fun `a connection is not saved when its password cannot be encrypted`() {
        val app = start()
        app.dao.insert(home, sessionId = "session")
        keys.isBroken = true

        assertThrows(CredentialsNotStored::class.java) { app.dao.insert(office, sessionId = "session") }
        assertThrows(CredentialsNotStored::class.java) {
            app.dao.replace(home, home.copy(password = "other"), sessionId = "session")
        }
        assertThrows(CredentialsNotStored::class.java) { app.dao.storeSession(home, "other") }

        keys.isBroken = false
        assertThat(app.dao.fetchAll()).containsExactly(home)
        assertThat(app.dao.sessionId(home)).isEqualTo("session")
    }

    /** Over HTTP there is no certificate, so there is nothing to look at. */
    @Test
    fun `an upgrade drops the old setting of a connection without encryption`() {
        createPublishedDatabase()
        val plain = connection("plain", password = "").copy(protocol = URLProtocol.HTTP, needsCertificateReview = true)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            insert(db, plain, sid = "")
        }

        val app = start()

        assertThat(app.dao.fetchById(plain.id)).isEqualTo(plain.copy(needsCertificateReview = false))
        assertThat(app.database.connectionQueries.selectById(plain.id).executeAsOne().TrustAllCerts).isFalse()
        assertThat(app.dao.fetchById(office.id).needsCertificateReview).isTrue()
        assertThat(app.dao.fetchById(office.id).certificateTrust).isEqualTo(CertificateTrust.Standard)
    }

    private fun connection(
        name: String,
        password: String,
        authUsername: String = "",
        authPassword: String = "",
        isActive: Boolean = false
    ) = ConnectionEntity(
        id = UUID.randomUUID(),
        name = name,
        protocol = URLProtocol.HTTPS,
        host = "$name.invalid",
        port = 8443,
        password = password,
        apiPath = "/pihole/api",
        authUsername = authUsername,
        authPassword = authPassword,
        certificateTrust = CertificateTrust.Standard,
        needsCertificateReview = name == "office",
        isDeleted = false,
        isActive = isActive
    )

    /** The schema the published version creates, with rows as it writes them. */
    private fun createPublishedDatabase() {
        checkNotNull(file.parentFile).mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        val schema = checkNotNull(javaClass.classLoader?.getResource("published-schema-v1.sql")).readText()
        statements(schema).forEach(db::execSQL)
        db.version = 1
        // As on a device whose SQLite leaves deleted rows readable, which the upgrade must not depend on.
        db.rawQuery("PRAGMA secure_delete = OFF", null).use { it.moveToFirst() }
        // Rows that were removed earlier, enough to fill pages that stay in the file as free pages.
        repeat(EARLIER_ROWS) { insert(db, connection("earlier", password = "marker-earlier-row"), sid = "") }
        listOf(home, office, open, removed).forEach { insert(db, it, sid = "marker-old-session") }
        db.execSQL("UPDATE Connection SET Active = 1 WHERE Id = '${home.id}'")
        db.execSQL("DELETE FROM Connection WHERE Name = 'earlier'")
        db.close()
    }

    private companion object {
        const val EARLIER_ROWS = 200
    }

    /** A trigger ends at its END, anything else at a semicolon. */
    private fun statements(sql: String): List<String> {
        val found = mutableListOf<String>()
        val statement = StringBuilder()
        sql.lines().filterNot { it.startsWith("--") || it.startsWith("import ") }.forEach { line ->
            statement.appendLine(line)
            val isTrigger = statement.contains("CREATE TRIGGER")
            val ended = if (isTrigger) line.trim() == "END;" else line.trim().endsWith(";")
            if (ended) {
                found += statement.toString()
                statement.clear()
            }
        }
        return found
    }

    private fun insert(db: SQLiteDatabase, connection: ConnectionEntity, sid: String) = with(connection) {
        db.execSQL(
            "INSERT INTO Connection VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '', ?, ?, ?)",
            arrayOf<Any>(
                id.toString(),
                name,
                protocol.name,
                host,
                port,
                password,
                apiPath,
                sid,
                authUsername,
                authPassword,
                if (needsCertificateReview) 1 else 0,
                if (isDeleted) 1 else 0,
                if (isActive) 1 else 0
            )
        )
    }

    private fun start(
        secretKeys: SecretKeys = keys,
        wrap: (AndroidSqliteDriver) -> SqlDriver = { it }
    ): App {
        val driver = wrap(DatabaseModule.dbDriver(context))
        openDrivers += driver
        return App(driver, secretKeys)
    }

    private class App(val driver: SqlDriver, keys: SecretKeys) {
        val database = PiHoleControlDatabase(
            driver,
            ConnectionAdapter = Connection.Adapter(
                IdAdapter = uuidAdapter,
                ProtocolAdapter = protocolAdapter,
                PortAdapter = portAdapter
            )
        )
        private val cipher = SecretCipher(keys)
        val security = ConnectionSecurity(database, driver, cipher)
        val dao = ConnectionDao(database, cipher, security, TestDispatcherProvider())

        fun pendingCleanup() = database.connectionQueries.isCleanupRequired().executeAsOne()

        fun storedSecrets() = database.connectionQueries.selectIds().executeAsList()
            .map { database.connectionQueries.selectById(UUID.fromString(it)).executeAsOne() }
            .map { listOf(it.EncryptedPassword?.toList(), it.EncryptedAuthPassword?.toList()) }

        fun number(sql: String): Long? = driver.executeQuery(
            identifier = null,
            sql = sql,
            mapper = { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null) },
            parameters = 0
        ).value
    }

    private fun secretsInFiles() = markersInFiles(*secrets.toTypedArray())

    /** Every file of the app, so also journals and the write-ahead log. */
    private fun markersInFiles(vararg markers: String): List<String> {
        val contents = listOf(context.dataDir, context.filesDir, context.cacheDir, checkNotNull(file.parentFile))
            .flatMap { directory -> directory.walk().filter(File::isFile).toList() }
            .map { it.readBytes().toString(Charsets.ISO_8859_1) }
        check(contents.isNotEmpty())
        return markers.filter { marker ->
            val bytes = marker.toByteArray().toString(Charsets.ISO_8859_1)
            contents.any { bytes in it }
        }
    }
}
