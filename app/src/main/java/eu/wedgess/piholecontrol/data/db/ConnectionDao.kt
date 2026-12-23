package eu.wedgess.piholecontrol.data.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.PiHoleControlDatabase
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import java.util.UUID
import javax.inject.Inject

class ConnectionDao @Inject constructor(
    db: PiHoleControlDatabase,
    private val dispatcherProvider: DispatcherProvider
) {
    private val queries = db.connectionQueries

    fun insert(miHole: Connection) = with(miHole) {
        queries.insert(
            Id = Id,
            Name = Name,
            Protocol = Protocol,
            Host = Host,
            Port = Port,
            Password = Password,
            ApiPath = ApiPath,
            Sid = Sid,
            AuthUserName = AuthUserName,
            AuthPassword = AuthPassword,
            AuthRealm = AuthRealm,
            TrustAllCerts = TrustAllCerts,
            IsDeleted = false,
            Active = true
        )
    }

    fun fetchAll() = queries.selectAll().executeAsList()

    fun fetchAllAsFlow() = queries.selectAll().asFlow().mapToList(dispatcherProvider.io)

    fun fetchById(id: UUID) = queries.selectById(id).executeAsOne()

    fun fetchByIdOrNull(id: UUID): Connection? = queries.selectById(id).executeAsOneOrNull()

    fun fetchActive() = queries.selectActive().executeAsOneOrNull()

    fun fetchActiveFlow() = queries.selectActive().asFlow().mapToOneOrNull(dispatcherProvider.io)

    fun checkNotEmpty(): Boolean = queries.checkNotEmpty().executeAsOne()

    fun exists(id: UUID) = queries.exists(id).executeAsOne()

    fun setActive(id: UUID) = queries.updateAsActive(id)

    /** Saves an edited connection. Its session is kept only while it still belongs to the same server and login. */
    fun update(connection: Connection) = queries.transaction {
        val storedConnection = queries.selectById(connection.Id).executeAsOneOrNull()
        val sessionId = storedConnection?.takeIf { it.hasSameAccessAs(connection) }?.Sid.orEmpty()
        with(connection) {
            queries.update(
                id = Id,
                name = Name,
                protocol = Protocol,
                host = Host,
                port = Port,
                password = Password,
                apiPath = ApiPath,
                sid = sessionId,
                authUsername = AuthUserName,
                authPassword = AuthPassword,
                trustAllCerts = TrustAllCerts,
                realm = AuthRealm
            )
        }
    }

    /**
     * Stores a new session and nothing else.
     *
     * @param connection the connection that was used to sign in.
     * @return false when that connection was edited or removed since, in which case nothing is stored.
     */
    fun storeSession(connection: Connection, sessionId: String): Boolean = queries.transactionWithResult {
        val storedConnection = queries.selectById(connection.Id).executeAsOneOrNull()
        val isUnchanged = storedConnection?.hasSameAccessAs(connection) == true
        if (isUnchanged) queries.updateSession(sid = sessionId, id = connection.Id)
        isUnchanged
    }

    fun markAsDeleted(id: UUID) = queries.markAsDeleted(id)

    fun unmarkAsDeleted(id: UUID) = queries.unmarkAsDeleted(id)

    fun delete(id: UUID) = queries.delete(id)

    fun deleteMarkedForDeletion() = queries.deleteAllMarkedAsDeleted()
}

/** The same connection with everything removed that does not affect how the Pi-hole is reached. */
internal fun Connection.withAccessDetailsOnly() = copy(Name = "", Sid = "", IsDeleted = false, Active = false)

internal fun Connection.hasSameAccessAs(other: Connection) = withAccessDetailsOnly() == other.withAccessDetailsOnly()
