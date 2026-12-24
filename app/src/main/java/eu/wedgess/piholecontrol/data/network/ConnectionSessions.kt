package eu.wedgess.piholecontrol.data.network

import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.api.AuthApiService
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.db.hasSameAccessAs
import eu.wedgess.piholecontrol.data.db.withAccessDetailsOnly
import eu.wedgess.piholecontrol.data.mappers.toData
import eu.wedgess.piholecontrol.data.mappers.toEntity
import eu.wedgess.piholecontrol.data.model.responses.PiHoleErrorResponseData
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ConnectionChanged
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.SignInRefused
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads and renews the session of the connection it is given. It never looks at which connection is selected.
 *
 * Sessions are stored in the database only. This class holds the renewals that are running, and the connections whose
 * sign-in was refused, so that polling does not keep sending a wrong password.
 */
@Singleton
class ConnectionSessions @Inject constructor(
    private val connectionDao: ConnectionDao,
    private val authApiService: AuthApiService,
    private val dispatcherProvider: DispatcherProvider
) {

    /** A renewal outlives the request that started it, so its session is stored even if that request is cancelled. */
    private val renewalScope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)

    private val lock = Any()
    private val runningRenewals = mutableMapOf<Renewal, Deferred<Result<String>>>()
    private val refusedSignIns = mutableMapOf<UUID, RefusedSignIn>()
    private val signInPermissionCounts = MutableStateFlow(emptyMap<UUID, Int>())

    /** How often [forgetRefusedSignIn] was called for each connection. */
    val signInPermissions: Flow<Map<UUID, Int>> = signInPermissionCounts

    /** @throws ConnectionChanged when [connection] is not what is stored any more. */
    suspend fun currentSessionId(connection: ConnectionEntity): String = withContext(dispatcherProvider.io) {
        throwIfSignInWasRefused(connection.toData())
        storedSessionId(connection.toData())
    }

    /**
     * Signs in once for all requests that were refused with the same session, and returns the new session.
     *
     * @param rejectedSessionId the session the Pi-hole refused. If another one is stored by now, that one is returned.
     */
    suspend fun renewSession(connection: ConnectionEntity, rejectedSessionId: String): String {
        val renewal = Renewal(connection.toData().withAccessDetailsOnly(), rejectedSessionId)
        return joinOrStart(renewal).await().getOrThrow()
    }

    /** Lets the next request sign in again. For when the user retries, or edits or removes the connection. */
    fun forgetRefusedSignIn(connectionId: UUID) {
        synchronized(lock) { refusedSignIns.remove(connectionId) }
        signInPermissionCounts.update { it + (connectionId to it.getOrDefault(connectionId, 0) + 1) }
    }

    private fun joinOrStart(renewal: Renewal): Deferred<Result<String>> = synchronized(lock) {
        runningRenewals.getOrPut(renewal) {
            // Lazy, so that it is in the map before it can finish and remove itself.
            renewalScope.async(start = CoroutineStart.LAZY) {
                try {
                    resultOf { signInUnlessRenewed(renewal) }
                } finally {
                    synchronized(lock) { runningRenewals.remove(renewal) }
                }
            }
        }.also { it.start() }
    }

    private suspend fun signInUnlessRenewed(renewal: Renewal): String {
        val connection = renewal.connection
        val storedSessionId = storedSessionId(connection)
        if (storedSessionId != renewal.rejectedSessionId) return storedSessionId

        throwIfSignInWasRefused(connection)
        val newSessionId = authApiService.generateSessionId(connection.toEntity())
            .getOrElse { throw rememberIfRefused(connection, it) }
            .session.sid.orEmpty()
        if (!connectionDao.storeSession(connection, newSessionId)) throw ConnectionChanged()
        return newSessionId
    }

    private fun storedSessionId(connection: Connection): String =
        (storedConnectionOrNull(connection) ?: throw ConnectionChanged()).Sid

    /** A connection that the user removed is not used any more, although it stays stored until Undo is gone. */
    private fun storedConnectionOrNull(connection: Connection): Connection? =
        connectionDao.fetchByIdOrNull(connection.Id)?.takeIf { it.hasSameAccessAs(connection) && !it.IsDeleted }

    private fun rememberIfRefused(connection: Connection, error: Throwable): Throwable {
        val refusal = (error as? ApiErrorThrowable)?.apiErrorResponse?.serverError?.signInRefusal() ?: return error
        synchronized(lock) { refusedSignIns[connection.Id] = RefusedSignIn(connection, refusal) }
        // Looked up afterwards: whoever edits or removes the connection from now on forgets the refusal as well.
        if (storedConnectionOrNull(connection) == null) {
            forgetRefusedSignIn(connection.Id)
            throw ConnectionChanged()
        }
        return SignInRefused(refusal)
    }

    private fun throwIfSignInWasRefused(connection: Connection) {
        val refusedSignIn = synchronized(lock) { refusedSignIns[connection.Id] } ?: return
        if (refusedSignIn.connection.hasSameAccessAs(connection)) throw SignInRefused(refusedSignIn.reason)
    }

    /** Why the Pi-hole refused to sign in, or null when the same sign-in may work later. */
    private fun PiHoleErrorResponseData.signInRefusal(): String? = when {
        session?.valid == false -> "The Pi-hole refused the password. Edit this connection and enter it again."
        error?.message.orEmpty().contains(TWO_FACTOR_MARKER) ->
            "This Pi-hole asks for a two-factor code, which the app does not support. Use an app password instead."
        else -> null
    }

    private data class Renewal(val connection: Connection, val rejectedSessionId: String)

    private class RefusedSignIn(val connection: Connection, val reason: String)

    private companion object {
        const val TWO_FACTOR_MARKER = "2FA"
    }
}
