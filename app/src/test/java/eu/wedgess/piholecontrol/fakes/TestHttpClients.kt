package eu.wedgess.piholecontrol.fakes

import TestDispatcherProvider
import eu.wedgess.piholecontrol.data.network.tls.HttpClientProvider
import eu.wedgess.piholecontrol.data.network.tls.TlsInspector
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.client.HttpClient
import okhttp3.OkHttpClient
import java.util.UUID

/** The same client for every connection, for tests that are not about certificates. */
class SingleClient(private val httpClient: HttpClient) : HttpClientProvider {
    override fun clientFor(connection: ConnectionEntity) = httpClient
    override fun forget(connectionId: UUID) = Unit
}

/** A connection with this name gets the answers of the second mock. */
const val FAILING_CONNECTION = "answers-with-errors"

class SuccessOrErrorClients(private val success: HttpClient, private val error: HttpClient) : HttpClientProvider {
    override fun clientFor(connection: ConnectionEntity) = if (connection.name == FAILING_CONNECTION) error else success
    override fun forget(connectionId: UUID) = Unit
}

fun testTlsInspector() = TlsInspector(OkHttpClient(), TestDispatcherProvider())
