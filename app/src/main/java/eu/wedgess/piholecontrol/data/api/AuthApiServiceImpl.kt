package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.extensions.fetchBaseRequestInfo
import eu.wedgess.piholecontrol.data.model.requests.PiHoleAuthPasswordRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleApiResult
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAuthSessionStatusResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleStatusResponseData
import eu.wedgess.piholecontrol.data.network.tls.HttpClientProvider
import eu.wedgess.piholecontrol.data.utils.apiResult
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.UnexpectedAnswer
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import javax.inject.Inject

/** Signs in and out. It uses no stored session, so it does not go through `PiHoleRequestExecutor`. */
class AuthApiServiceImpl @Inject constructor(private val httpClients: HttpClientProvider) : AuthApiService {

    override suspend fun generateSessionId(
        connection: ConnectionEntity,
        beforeSending: () -> Unit
    ): PiHoleApiResult<PiHoleAuthSessionStatusResponseData> {
        return apiResult<PiHoleAuthSessionStatusResponseData> {
            val client = clientFor(connection)
            beforeSending()
            client.request {
                fetchBaseRequestInfo(connection, path = AUTH_ENDPOINT)
                method = HttpMethod.Post
                contentType(ContentType.Application.Json)
                setBody(PiHoleAuthPasswordRequestData(password = connection.password))
            }
        }.mapCatching { it.apply { requireUsable() } }
    }

    override suspend fun fetchStatusWithSession(
        connection: ConnectionEntity,
        sessionId: String
    ): PiHoleApiResult<PiHoleStatusResponseData> = apiResult {
        clientFor(connection).request { fetchBaseRequestInfo(connection, STATUS_ENDPOINT, sessionId) }
    }

    override suspend fun endSession(
        connection: ConnectionEntity,
        sessionId: String
    ): PiHoleApiResult<Unit> = apiResult {
        clientFor(connection).request {
            fetchBaseRequestInfo(connection, AUTH_ENDPOINT, sessionId)
            method = HttpMethod.Delete
        }
    }

    private fun clientFor(connection: ConnectionEntity) = httpClients.clientFor(connection)

    /** A Pi-hole without a password accepts every request and sends no session id. That is usable too. */
    private fun PiHoleAuthSessionStatusResponseData.requireUsable() {
        val canBeSentInHeader = session.sid.orEmpty().all { it in '!'..'~' }
        if (!session.valid || !canBeSentInHeader) throw UnexpectedAnswer("The Pi-hole sent no valid session.")
    }

    private companion object {
        const val AUTH_ENDPOINT = "/auth"
        const val STATUS_ENDPOINT = "/dns/blocking"
    }
}
