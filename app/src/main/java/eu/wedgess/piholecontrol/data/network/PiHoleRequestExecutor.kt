package eu.wedgess.piholecontrol.data.network

import eu.wedgess.piholecontrol.data.extensions.fetchBaseRequestInfo
import eu.wedgess.piholecontrol.data.network.tls.HttpClientProvider
import eu.wedgess.piholecontrol.data.utils.apiResult
import eu.wedgess.piholecontrol.data.utils.errorBodyOrNull
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OutcomeUnknown
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.Redirected
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.Unreachable
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.request
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

/** Sends requests with the session of the connection they are for, and renews that session when it has expired. */
@Singleton
class PiHoleRequestExecutor @Inject constructor(
    private val httpClients: HttpClientProvider,
    private val connectionSessions: ConnectionSessions
) {

    internal suspend inline fun <reified T> execute(
        connection: ConnectionEntity,
        path: String,
        noinline configureRequest: HttpRequestBuilder.() -> Unit = {}
    ): Result<T> = apiResult { sendWithSession(connection, path, configureRequest) }

    /**
     * Repeats the request once if the Pi-hole refused its session. That is safe for changes too: a Pi-hole checks the
     * session before it does anything. A request is never repeated for another reason, or for another connection.
     */
    @PublishedApi
    internal suspend fun sendWithSession(
        connection: ConnectionEntity,
        path: String,
        configureRequest: HttpRequestBuilder.() -> Unit
    ): HttpResponse {
        // The client first: if trust is taken away from here on, either the check of the connection that follows
        // fails, or the client is revoked before it sends.
        val client = httpClients.clientFor(connection)
        val sessionId = connectionSessions.currentSessionId(connection)
        val response = send(client, connection, sessionId, path, configureRequest)
        if (!response.isSessionRefused()) return response

        val clientAfterRenewal = httpClients.clientFor(connection)
        val renewedSessionId = connectionSessions.renewSession(connection, rejectedSessionId = sessionId)
        return send(clientAfterRenewal, connection, renewedSessionId, path, configureRequest)
    }

    private suspend fun send(
        client: HttpClient,
        connection: ConnectionEntity,
        sessionId: String,
        path: String,
        configureRequest: HttpRequestBuilder.() -> Unit
    ): HttpResponse {
        val request = HttpRequestBuilder().apply {
            fetchBaseRequestInfo(connection, path, sessionId)
            configureRequest()
        }
        return try {
            client.request(request)
        } catch (e: RedirectRefused) {
            // Whoever answered may have carried out a change before sending the app elsewhere.
            throw if (request.method == HttpMethod.Get) Redirected(e) else OutcomeUnknown(e)
        } catch (e: IOException) {
            val nothingWasChanged = request.method == HttpMethod.Get || e.happenedBeforeSending()
            throw if (nothingWasChanged) Unreachable(e) else OutcomeUnknown(e)
        }
    }

    /** A proxy can answer 401 as well. Only Pi-hole's own answer says that the session is the problem. */
    private suspend fun HttpResponse.isSessionRefused(): Boolean =
        status == HttpStatusCode.Unauthorized && errorBodyOrNull()?.error?.key == UNAUTHORIZED_KEY

    private fun IOException.happenedBeforeSending(): Boolean = this is ConnectException ||
        this is ConnectTimeoutException ||
        this is UnknownHostException ||
        this is NoRouteToHostException ||
        this is SSLHandshakeException ||
        this is SSLPeerUnverifiedException

    private companion object {
        const val UNAUTHORIZED_KEY = "unauthorized"
    }
}
