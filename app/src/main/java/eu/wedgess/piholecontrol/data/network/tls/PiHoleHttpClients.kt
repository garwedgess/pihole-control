package eu.wedgess.piholecontrol.data.network.tls

import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.client.HttpClient
import io.ktor.http.URLProtocol
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.UUID
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

/** The only way to get a client for a connection, so no request is made with another one's trust. */
interface HttpClientProvider {
    fun clientFor(connection: ConnectionEntity): HttpClient

    /** For when a connection is changed or removed: what was approved for it is not used any more. */
    fun forget(connectionId: UUID)
}

/**
 * Connections with normal checking share one client, those that also trust installed authorities share another, and
 * each approved certificate has a client of its own, with its own pool of connections and its own TLS sessions.
 *
 * @param buildClient wraps an OkHttp client in the client the app sends requests with.
 */
class PiHoleHttpClients(
    private val okHttpClient: OkHttpClient,
    userAuthorities: UserCertificateAuthorities,
    private val buildClient: (OkHttpClient) -> HttpClient
) : HttpClientProvider {

    private val standardClient by lazy { buildClient(okHttpClient) }

    private val userAuthorityClient by lazy {
        val platform = platformTrustManager() as X509ExtendedTrustManager
        buildClient(okHttpClient.trusting(UserAuthorityTrustManager(platform, userAuthorities)))
    }

    /** One entry for each address and certificate. Candidates of the form are among them until the next [forget]. */
    private val approvedClients = mutableMapOf<ApprovedKey, ApprovedClient>()

    override fun clientFor(connection: ConnectionEntity): HttpClient {
        if (connection.protocol != URLProtocol.HTTPS) return standardClient
        return when (val trust = connection.certificateTrust) {
            CertificateTrust.Standard -> standardClient
            CertificateTrust.UserAuthorities -> userAuthorityClient
            is CertificateTrust.Approved -> approvedClient(
                ApprovedKey(connection.id, connection.host, connection.port, trust.fingerprint)
            )
        }
    }

    override fun forget(connectionId: UUID) {
        val forgotten = synchronized(approvedClients) {
            approvedClients.keys.filter { it.connectionId == connectionId }.mapNotNull(approvedClients::remove)
        }
        forgotten.forEach { it.revoke() }
    }

    private fun approvedClient(key: ApprovedKey): HttpClient = synchronized(approvedClients) {
        approvedClients.getOrPut(key) { ApprovedClient(key.fingerprint) }.client
    }

    private inner class ApprovedClient(fingerprint: String) {
        @Volatile
        private var isRevoked = false

        private val pool = ConnectionPool()

        val client = buildClient(
            okHttpClient.trusting(
                trustManager = ApprovedCertificateTrustManager(fingerprint),
                nameVerifier = approvedCertificateNameVerifier(fingerprint),
                pool = pool,
                check = CertificateCheckInterceptor { !isRevoked }
            )
        )

        /** A request that still holds this client is refused before anything is sent. */
        fun revoke() {
            isRevoked = true
            pool.evictAll()
            client.close()
        }
    }

    private fun OkHttpClient.trusting(
        trustManager: X509TrustManager,
        nameVerifier: HostnameVerifier? = null,
        pool: ConnectionPool = ConnectionPool(),
        check: CertificateCheckInterceptor? = null
    ): OkHttpClient {
        val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), null) }
        return newBuilder()
            // Closing a client shuts down the threads of its dispatcher, which must not be those of the other clients.
            .dispatcher(Dispatcher())
            .connectionPool(pool)
            .sslSocketFactory(context.socketFactory, trustManager)
            .apply { if (nameVerifier != null) hostnameVerifier(nameVerifier) }
            .apply { if (check != null) addNetworkInterceptor(check) }
            .build()
    }

    private data class ApprovedKey(val connectionId: UUID, val host: String, val port: Int, val fingerprint: String)
}
