package eu.wedgess.piholecontrol.domain.repository

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

interface AuthRepository {
    /**
     * Signs in to a connection that is not saved yet, and checks that a Pi-hole answers there. Nothing that is saved is
     * read or changed for that.
     *
     * @param save gets the new session once that worked. If anything fails or is cancelled before it succeeded, the
     * session is ended, so that repeated tests do not use up the sessions a Pi-hole has.
     */
    suspend fun signInToCandidate(
        candidate: ConnectionEntity,
        save: suspend (sessionId: String) -> Result<Unit>
    ): Result<Unit>

    /** After a refused password the app stops signing in. Call this when the user asks to try again. */
    fun allowSignInAgain(connectionId: UUID)

    /** How often [allowSignInAgain] was called or the connection was edited. Whoever waits for that sees it change. */
    fun signInPermissions(connectionId: UUID): Flow<Int>
}
