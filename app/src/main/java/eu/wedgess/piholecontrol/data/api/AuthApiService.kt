package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.responses.PiHoleAuthSessionStatusResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleStatusResponseData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity

/** Requests that need no saved connection. They use only the address, credentials and session they are given. */
interface AuthApiService {
    /** @param beforeSending runs once the client is chosen, and can stop the sign-in by throwing. */
    suspend fun generateSessionId(
        connection: ConnectionEntity,
        beforeSending: () -> Unit = {}
    ): Result<PiHoleAuthSessionStatusResponseData>

    /** Reads whether blocking is on, which only a Pi-hole can answer. */
    suspend fun fetchStatusWithSession(
        connection: ConnectionEntity,
        sessionId: String
    ): Result<PiHoleStatusResponseData>

    /** Ends [sessionId], and no other session. */
    suspend fun endSession(connection: ConnectionEntity, sessionId: String): Result<Unit>
}
