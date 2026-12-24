package eu.wedgess.piholecontrol.data.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.PiHoleControlDatabase
import eu.wedgess.piholecontrol.data.security.SecretCipher
import eu.wedgess.piholecontrol.data.security.SecretField
import timber.log.Timber
import java.util.UUID

/**
 * Encrypts the passwords that an earlier version stored in clear text, and then removes what is left of the clear text
 * from the database file. Both can be interrupted anywhere and continue at the next start.
 *
 * A connection whose passwords could not be encrypted keeps them, unused, until that works or the user removes them.
 */
class ConnectionSecurity(
    database: PiHoleControlDatabase,
    private val driver: SqlDriver,
    private val cipher: SecretCipher
) {
    private val queries = database.connectionQueries
    private var hasRun = false

    /** Before the first connection is read, once for each start of the app. */
    @Synchronized
    fun secureStoredPasswordsOnce() {
        if (hasRun) return
        queries.selectIdsWithClearText().executeAsList()
            // Text that is no id stays as it is: nothing can be read from that row anyway.
            .mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
            .forEach(::secure)
        removeLeftovers()
        hasRun = true
    }

    /**
     * In one transaction: encrypt, write, read back, compare, and only then is the clear text gone.
     *
     * @return false when nothing was changed because it did not work.
     */
    fun secure(id: UUID): Boolean = runCatching {
        queries.transaction {
            val row = queries.selectById(id).executeAsOne()
            // A value that is already encrypted is newer than any clear text beside it.
            val password = row.EncryptedPassword ?: cipher.encrypt(row.Password, id, SecretField.Password)
            val authPassword = row.EncryptedAuthPassword
                ?: cipher.encrypt(row.AuthPassword, id, SecretField.ProxyPassword)
            queries.replaceClearText(encryptedPassword = password, encryptedAuthPassword = authPassword, id = id)
            val written = queries.selectById(id).executeAsOne()
            check(written.isEncryptionOf(row, id)) { "What was written does not decrypt to what was there" }
            queries.requireCleanup()
        }
    }.onFailure { Timber.e(it, "A saved password could not be encrypted") }.isSuccess

    fun deleteClearText(id: UUID) {
        queries.transaction {
            queries.deleteClearText(id)
            queries.requireCleanup()
        }
        removeLeftovers()
    }

    /** Stays required until the database file was rewritten with no clear text left in any row. */
    fun removeLeftovers() {
        // Also the question whether it is needed: the change before it was written, and must be reported as such.
        runCatching {
            if (!queries.isCleanupRequired().executeAsOne()) return
            // A journal that is kept between transactions would keep what was in it.
            if (pragma("journal_mode").equals("persist", ignoreCase = true)) pragma("journal_mode = TRUNCATE")
            checkpoint()
            driver.execute(null, "VACUUM", 0)
            checkpoint()
            if (!queries.hasClearText().executeAsOne()) queries.cleanupDone()
        }.onFailure { Timber.e(it, "The database could not be cleaned up, which is tried again") }
    }

    /** Empties the write-ahead log, if there is one. */
    private fun checkpoint() {
        check(pragma("wal_checkpoint(TRUNCATE)") != "1") { "The database is busy" }
    }

    /** The first column of the answer. */
    private fun pragma(statement: String): String? = driver.executeQuery(
        identifier = null,
        sql = "PRAGMA $statement",
        mapper = { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null) },
        parameters = 0
    ).value

    private fun Connection.isEncryptionOf(original: Connection, id: UUID): Boolean {
        fun reads(value: ByteArray?, field: SecretField, expected: String, newerValue: ByteArray?) =
            expected.isEmpty() || newerValue != null || cipher.decrypt(value, id, field) == expected
        return reads(EncryptedPassword, SecretField.Password, original.Password, original.EncryptedPassword) &&
            reads(
                EncryptedAuthPassword,
                SecretField.ProxyPassword,
                original.AuthPassword,
                original.EncryptedAuthPassword
            )
    }
}

internal val Connection.hasClearText: Boolean get() = Password.isNotEmpty() || AuthPassword.isNotEmpty()
