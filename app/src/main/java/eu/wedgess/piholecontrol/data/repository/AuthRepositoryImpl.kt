package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.api.AuthApiService
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.data.network.toSignInRefusalOrNull
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

class AuthRepositoryImpl @Inject constructor(
    private val api: AuthApiService,
    private val connectionSessions: ConnectionSessions,
    private val dispatcherProvider: DispatcherProvider
) : AuthRepository {

    override suspend fun signInToCandidate(
        candidate: ConnectionEntity,
        save: suspend (sessionId: String) -> Result<Unit>
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            // Not interrupted: a session that was made but whose id never arrived could not be ended.
            val sessionId = withContext(NonCancellable) { api.generateSessionId(candidate) }
                .getOrElse { throw it.toSignInRefusalOrNull() ?: it }
                .session.sid.orEmpty()
            var isSaved = false
            try {
                api.fetchStatusWithSession(candidate, sessionId).getOrThrow()
                ensureActive()
                withContext(NonCancellable) {
                    save(sessionId).getOrThrow()
                    isSaved = true
                }
            } finally {
                if (!isSaved) endUnusedSession(candidate, sessionId)
            }
        }
    }

    /** As well as possible. A Pi-hole ends a session that is not used after half an hour by itself. */
    private suspend fun endUnusedSession(candidate: ConnectionEntity, sessionId: String) {
        if (sessionId.isEmpty()) return
        withContext(NonCancellable) {
            withTimeoutOrNull(MAX_TIME_TO_END_SESSION) { api.endSession(candidate, sessionId) }
        }
    }

    override fun allowSignInAgain(connectionId: UUID) = connectionSessions.forgetRefusedSignIn(connectionId)

    override fun signInPermissions(connectionId: UUID): Flow<Int> =
        connectionSessions.signInPermissions.map { it.getOrDefault(connectionId, 0) }.distinctUntilChanged()

    private companion object {
        val MAX_TIME_TO_END_SESSION = 5.seconds
    }
}
