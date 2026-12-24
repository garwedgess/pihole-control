package eu.wedgess.piholecontrol.domain.repository

import eu.wedgess.piholecontrol.domain.model.AuthSessionStatusEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

interface AuthRepository {
    suspend fun generateSessionId(connection: ConnectionEntity): Result<AuthSessionStatusEntity>

    /** After a refused password the app stops signing in. Call this when the user asks to try again. */
    fun allowSignInAgain(connectionId: UUID)

    /** How often [allowSignInAgain] was called or the connection was edited. Whoever waits for that sees it change. */
    fun signInPermissions(connectionId: UUID): Flow<Int>
}
