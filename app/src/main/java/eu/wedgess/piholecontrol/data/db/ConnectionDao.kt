package eu.wedgess.piholecontrol.data.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.PiHoleControlDatabase
import eu.wedgess.piholecontrol.data.mappers.storedFingerprint
import eu.wedgess.piholecontrol.data.mappers.storedPolicy
import eu.wedgess.piholecontrol.data.mappers.toEntity
import eu.wedgess.piholecontrol.data.security.SecretCipher
import eu.wedgess.piholecontrol.data.security.SecretException
import eu.wedgess.piholecontrol.data.security.SecretField
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.CredentialProblem
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CredentialsNotStored
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CredentialsUnavailable
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.util.UUID

/**
 * The only way to the stored connections. It takes and gives connections with readable passwords, and stores them
 * encrypted. Every read first makes sure that passwords of an earlier version were dealt with.
 */
class ConnectionDao(
    db: PiHoleControlDatabase,
    private val cipher: SecretCipher,
    private val security: ConnectionSecurity,
    private val dispatcherProvider: DispatcherProvider
) {
    private val queries = db.connectionQueries

    /** Stores a new connection and makes it the active one. */
    fun insert(connection: ConnectionEntity, sessionId: String) = with(connection) {
        val secrets = encrypt(connection, sessionId)
        queries.insert(
            id = id,
            name = name,
            protocol = protocol,
            host = host,
            port = port,
            apiPath = apiPath,
            authUsername = authUsername,
            needsCertificateReview = needsCertificateReview,
            encryptedPassword = secrets.password,
            encryptedAuthPassword = secrets.authPassword,
            encryptedSid = secrets.sessionId,
            certificatePolicy = certificateTrust.storedPolicy,
            certificateFingerprint = certificateTrust.storedFingerprint
        )
    }

    fun fetchAll(): List<ConnectionEntity> = read { entities(queries.selectIds().executeAsList()) }

    /** Every stored connection, or a failure when one of them cannot be read: for changes that must reach all. */
    fun fetchEvery(): List<ConnectionEntity> = read {
        queries.selectIds().executeAsList().map { checkNotNull(storedRow(UUID.fromString(it))).toEntity(cipher) }
    }

    fun fetchAllAsFlow(): Flow<List<ConnectionEntity>> = observe {
        queries.selectIds().asFlow().mapToList(dispatcherProvider.io).map(::entities)
    }

    /** How many stored connections cannot be read. The other functions leave them out. */
    fun countUnreadableAsFlow(): Flow<Int> = observe {
        queries.selectIds().asFlow().mapToList(dispatcherProvider.io).map { unreadable(it).size }
    }

    /** Removes them, with whatever clear text they held. Nothing else can be done with them. */
    fun deleteUnreadable() {
        queries.transaction {
            unreadable(queries.selectIds().executeAsList()).forEach(queries::deleteByStoredId)
            queries.requireCleanup()
        }
        security.removeLeftovers()
    }

    private fun unreadable(ids: List<String>): List<String> =
        ids.filter { id -> runCatching { storedRow(UUID.fromString(id)) }.isFailure }

    fun fetchById(id: UUID): ConnectionEntity = read { queries.selectById(id).executeAsOne().toEntity(cipher) }

    fun fetchByIdOrNull(id: UUID): ConnectionEntity? = read { storedRow(id)?.toEntity(cipher) }

    fun fetchActive(): ConnectionEntity? = read { entities(queries.selectActiveIds().executeAsList()).firstOrNull() }

    fun fetchActiveFlow(): Flow<ConnectionEntity?> = observe {
        queries.selectActiveIds().asFlow().mapToList(dispatcherProvider.io).map { entities(it).firstOrNull() }
    }

    fun checkNotEmpty(): Boolean = queries.checkNotEmpty().executeAsOne()

    fun setActive(id: UUID) = queries.updateAsActive(id)

    /**
     * Saves an edited connection together with its new session.
     *
     * @return false when the stored connection is not [original] any more, in which case nothing is changed.
     */
    fun replace(original: ConnectionEntity, replacement: ConnectionEntity, sessionId: String): Boolean {
        val secrets = encrypt(replacement.copy(id = original.id), sessionId)
        val isReplaced = ifUnchanged(original) { row ->
            with(replacement) {
                queries.update(
                    id = original.id,
                    name = name,
                    protocol = protocol,
                    host = host,
                    port = port,
                    apiPath = apiPath,
                    authUsername = authUsername,
                    needsCertificateReview = needsCertificateReview,
                    encryptedPassword = secrets.password,
                    encryptedAuthPassword = secrets.authPassword,
                    encryptedSid = secrets.sessionId,
                    certificatePolicy = certificateTrust.storedPolicy,
                    certificateFingerprint = certificateTrust.storedFingerprint
                )
            }
            if (row.hasClearText) queries.requireCleanup()
        }
        security.removeLeftovers()
        return isReplaced
    }

    fun needsCertificateReview(connection: ConnectionEntity): Boolean =
        storedRow(connection.id)?.toEntity(cipher)?.needsCertificateReview == true

    /** The certificate passed the normal check, so the connection is like any other from now on. */
    fun completeCertificateReview(connection: ConnectionEntity) = queries.transaction {
        if (storedRow(connection.id)?.toEntity(cipher)?.hasSameAccessAs(connection) == true) {
            queries.completeCertificateReview(connection.id)
        }
    }

    /** Changes the name and nothing else, under the same condition as [replace]. */
    fun rename(original: ConnectionEntity, name: String): Boolean = ifUnchanged(original) {
        queries.updateName(name = name, id = original.id)
    }

    /** A connection that the user removed counts as changed, although it stays stored until Undo is gone. */
    private fun ifUnchanged(original: ConnectionEntity, change: (Connection) -> Unit): Boolean =
        queries.transactionWithResult {
            val row = storedRow(original.id)
            val stored = row?.toEntity(cipher)?.also { requireComparable(it, expected = original) }
            val isUnchanged = stored != null &&
                stored.hasSameAccessAs(original) && stored.name == original.name && !stored.isDeleted
            if (isUnchanged) change(checkNotNull(row))
            isUnchanged
        }

    /**
     * The stored session of [connection], empty when there is none that can be read.
     *
     * @return null when that connection was edited or removed since.
     */
    fun sessionId(connection: ConnectionEntity): String? = read {
        val row = storedRow(connection.id)
        val stored = row?.toEntity(cipher)?.also { requireComparable(it, expected = connection) }
        if (stored == null || stored.isDeleted || !stored.hasSameAccessAs(connection)) return@read null
        try {
            cipher.decrypt(row.EncryptedSid, connection.id, SecretField.Session)
        } catch (_: SecretException) {
            // A session that cannot be read is replaced by signing in again.
            ""
        }
    }

    /**
     * Stores a new session and nothing else.
     *
     * @param connection the connection that was used to sign in.
     * @return false when that connection was edited or removed since, in which case nothing is stored.
     */
    fun storeSession(connection: ConnectionEntity, sessionId: String): Boolean {
        val encrypted = storing { cipher.encrypt(sessionId, connection.id, SecretField.Session) }
        return queries.transactionWithResult {
            val isUnchanged = storedRow(connection.id)?.toEntity(cipher)?.hasSameAccessAs(connection) == true
            if (isUnchanged) queries.updateSession(encryptedSid = encrypted, id = connection.id)
            isUnchanged
        }
    }

    /**
     * Tries again to make the passwords of a connection usable, and has everything that watches it read it again.
     *
     * @return false when they still cannot be used.
     */
    fun recover(id: UUID): Boolean {
        val row = storedRow(id) ?: return false
        if (row.hasClearText) return security.secure(id).also { if (it) security.removeLeftovers() }
        val isReadable = row.toEntity(cipher).credentialProblem == null
        if (isReadable) queries.touch(id)
        return isReadable
    }

    /** Gives up passwords that could not be encrypted. The rest of the connection stays. */
    fun deleteClearTextPasswords(id: UUID) = security.deleteClearText(id)

    fun markAsDeleted(id: UUID) = queries.markAsDeleted(id)

    fun unmarkAsDeleted(id: UUID) = queries.unmarkAsDeleted(id)

    fun idsMarkedForDeletion(): List<UUID> = readableRows(queries.selectIds().executeAsList())
        .filter { it.IsDeleted }
        .map { it.Id }

    fun delete(id: UUID) = remove(listOf(id)) { queries.delete(id) }

    fun deleteMarkedForDeletion() = remove(idsMarkedForDeletion()) { queries.deleteAllMarkedAsDeleted() }

    /** A removed row can leave clear text behind like a changed one. */
    private fun remove(ids: List<UUID>, delete: () -> Unit) {
        queries.transaction {
            if (ids.any { storedRow(it)?.hasClearText == true }) queries.requireCleanup()
            delete()
        }
        security.removeLeftovers()
    }

    private fun storedRow(id: UUID): Connection? = queries.selectById(id).executeAsOneOrNull()

    private fun entities(ids: List<String>): List<ConnectionEntity> = readableRows(ids).map { it.toEntity(cipher) }

    /** A damaged row is left out, and stays as it is. */
    private fun readableRows(ids: List<String>): List<Connection> = ids.mapNotNull { id ->
        runCatching { storedRow(UUID.fromString(id)) }
            .onFailure { Timber.e(it, "A stored connection cannot be read") }
            .getOrNull()
    }

    /**
     * While the key store does not answer, the stored passwords cannot be compared with [expected].
     *
     * @throws CredentialsUnavailable then, so that nobody is told that the connection was changed.
     */
    private fun requireComparable(stored: ConnectionEntity, expected: ConnectionEntity) {
        val problem = stored.credentialProblem
        if (problem == CredentialProblem.TemporarilyUnavailable && expected.credentialProblem != problem) {
            throw CredentialsUnavailable(problem)
        }
    }

    private fun <T> read(query: () -> T): T {
        security.secureStoredPasswordsOnce()
        return query()
    }

    private fun <T> observe(query: () -> Flow<T>): Flow<T> = flow {
        security.secureStoredPasswordsOnce()
        emitAll(query())
    }.flowOn(dispatcherProvider.io)

    private fun encrypt(connection: ConnectionEntity, sessionId: String) = storing {
        EncryptedSecrets(
            password = cipher.encrypt(connection.password, connection.id, SecretField.Password),
            authPassword = cipher.encrypt(connection.authPassword, connection.id, SecretField.ProxyPassword),
            sessionId = cipher.encrypt(sessionId, connection.id, SecretField.Session)
        )
    }

    private fun <T> storing(encryption: () -> T): T = try {
        encryption()
    } catch (failure: SecretException) {
        throw CredentialsNotStored(failure)
    }

    private class EncryptedSecrets(val password: ByteArray?, val authPassword: ByteArray?, val sessionId: ByteArray?)
}
