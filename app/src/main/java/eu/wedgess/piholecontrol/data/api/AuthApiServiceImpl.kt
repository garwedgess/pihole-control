package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.extensions.fetchBaseRequestInfo
import eu.wedgess.piholecontrol.data.model.requests.PiHoleAuthPasswordRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleApiResult
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAuthSessionStatusResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleStatusResponseData
import eu.wedgess.piholecontrol.data.utils.apiResult
import eu.wedgess.piholecontrol.di.annotations.DefaultHttpClient
import eu.wedgess.piholecontrol.di.annotations.TrustAllCertificatesHttpClient
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.UnexpectedAnswer
import io.ktor.client.HttpClient
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import javax.inject.Inject

/** Signs in and out. It uses no stored session, so it does not go through `PiHoleRequestExecutor`. */
class AuthApiServiceImpl @Inject constructor(
    @DefaultHttpClient private val defaultHttpClient: HttpClient,
    @TrustAllCertificatesHttpClient private val trustAllCertsHttpClient: HttpClient
) : AuthApiService {

    override suspend fun generateSessionId(
        connection: ConnectionEntity
    ): PiHoleApiResult<PiHoleAuthSessionStatusResponseData> {
        return apiResult<PiHoleAuthSessionStatusResponseData> {
            clientFor(connection).request {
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

    private fun clientFor(connection: ConnectionEntity) =
        if (connection.trustAllCerts) trustAllCertsHttpClient else defaultHttpClient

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
