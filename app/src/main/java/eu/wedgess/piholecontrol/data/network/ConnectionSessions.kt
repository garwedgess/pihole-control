package eu.wedgess.piholecontrol.data.network

import eu.wedgess.piholecontrol.data.api.AuthApiService
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.network.tls.TlsInspector
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ConnectionChanged
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CredentialsUnavailable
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
    private val tlsInspector: TlsInspector,
    private val dispatcherProvider: DispatcherProvider
) {

    private val certificateReview = LegacyCertificateReview(connectionDao, tlsInspector)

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
        requireUsablePasswords(connection)
        certificateReview.require(connection)
        throwIfSignInWasRefused(connection)
        storedSessionId(connection)
    }

    /**
     * Signs in once for all requests that were refused with the same session, and returns the new session.
     *
     * @param rejectedSessionId the session the Pi-hole refused. If another one is stored by now, that one is returned.
     */
    suspend fun renewSession(connection: ConnectionEntity, rejectedSessionId: String): String {
        val renewal = Renewal(connection.accessDetailsOnly(), rejectedSessionId)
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
        val newSessionId = authApiService.generateSessionId(connection) { storedSessionId(connection) }
            .getOrElse { throw rememberIfRefused(connection, it) }
            .session.sid.orEmpty()
        store(connection, newSessionId)
        return newSessionId
    }

    /**
     * A session that could not be written is never used again, so it must not keep one of the Pi-hole's places.
     *
     * When the connection was edited in the meantime, it is not ended if trust in a certificate was taken away or the
     * connection removed: ending it would send it under that trust once more.
     */
    private suspend fun store(connection: ConnectionEntity, sessionId: String) {
        suspend fun end() {
            if (sessionId.isNotEmpty()) authApiService.endSession(connection, sessionId)
        }
        val isStored = resultOf { connectionDao.storeSession(connection, sessionId) }
            .onFailure { end() }
            .getOrThrow()
        if (isStored) return
        if (connectionDao.fetchByIdOrNull(connection.id)?.certificateTrust == connection.certificateTrust) end()
        throw ConnectionChanged()
    }

    /** Nothing is sent with passwords that cannot be used, also not without them. */
    private fun requireUsablePasswords(connection: ConnectionEntity) {
        val problem = connection.credentialProblem ?: return
        // It works now: the connection is read again, and whoever asked starts over with its passwords.
        if (connectionDao.recover(connection.id)) throw ConnectionChanged()
        throw CredentialsUnavailable(problem)
    }

    /** A connection that the user removed is not used any more, although it stays stored until Undo is gone. */
    private fun storedSessionId(connection: ConnectionEntity): String =
        connectionDao.sessionId(connection) ?: throw ConnectionChanged()

    private fun rememberIfRefused(connection: ConnectionEntity, error: Throwable): Throwable {
        val refusal = error.toSignInRefusalOrNull() ?: return error
        synchronized(lock) { refusedSignIns[connection.id] = RefusedSignIn(connection, refusal.message.orEmpty()) }
        // Looked up afterwards: whoever edits or removes the connection from now on forgets the refusal as well.
        if (connectionDao.sessionId(connection) == null) {
            forgetRefusedSignIn(connection.id)
            throw ConnectionChanged()
        }
        return refusal
    }

    private fun throwIfSignInWasRefused(connection: ConnectionEntity) {
        val refusedSignIn = synchronized(lock) { refusedSignIns[connection.id] } ?: return
        if (refusedSignIn.connection.hasSameAccessAs(connection)) throw SignInRefused(refusedSignIn.reason)
    }

    private data class Renewal(val connection: ConnectionEntity, val rejectedSessionId: String)

    private class RefusedSignIn(val connection: ConnectionEntity, val reason: String)
}
