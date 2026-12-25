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
 * each approved certificate has a client of its own. The last two have their own pool of connections and their own TLS
 * sessions, which are given up when what they trust is taken away: neither is checked again once it exists.
 *
 * @param buildClient wraps an OkHttp client in the client the app sends requests with.
 */
class PiHoleHttpClients(
    private val okHttpClient: OkHttpClient,
    private val userAuthorities: UserCertificateAuthorities,
    private val buildClient: (OkHttpClient) -> HttpClient
) : HttpClientProvider {

    private val standardClient by lazy { buildClient(okHttpClient) }

    private val platform by lazy { platformTrustManager() as X509ExtendedTrustManager }

    private val userAuthorityLock = Any()
    private var userAuthorityClient: UserAuthorityClient? = null

    /** One entry for each address and certificate. Candidates of the form are among them until the next [forget]. */
    private val approvedClients = mutableMapOf<ApprovedKey, RevocableClient>()

    override fun clientFor(connection: ConnectionEntity): HttpClient {
        if (connection.protocol != URLProtocol.HTTPS) return standardClient
        return when (val trust = connection.certificateTrust) {
            CertificateTrust.Standard -> standardClient
            CertificateTrust.UserAuthorities -> userAuthorityClient()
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

    /** A new client whenever the installed authorities are not the ones that the last one was made with. */
    private fun userAuthorityClient(): HttpClient = synchronized(userAuthorityLock) {
        val installed = userAuthorities.certificates().map { it.sha256Fingerprint() }.toSet()
        val current = userAuthorityClient?.takeIf { it.authorities == installed }
            ?: UserAuthorityClient(
                installed,
                RevocableClient(UserAuthorityTrustManager(platform, userAuthorities))
            ).also {
                userAuthorityClient?.client?.revoke()
                userAuthorityClient = it
            }
        current.client.httpClient
    }

    private fun approvedClient(key: ApprovedKey): HttpClient = synchronized(approvedClients) {
        approvedClients.getOrPut(key) {
            RevocableClient(
                ApprovedCertificateTrustManager(key.fingerprint),
                approvedCertificateNameVerifier(key.fingerprint)
            )
        }.httpClient
    }

    private inner class RevocableClient(trustManager: X509TrustManager, nameVerifier: HostnameVerifier? = null) {
        @Volatile
        private var isRevoked = false

        private val pool = ConnectionPool()

        val httpClient = buildClient(
            okHttpClient.trusting(trustManager, nameVerifier, pool, CertificateCheckInterceptor { !isRevoked })
        )

        /**
         * A request that still holds this client is refused before anything is sent. The client is not closed: a closed
         * one ends a request as cancelled, which would silently stop whatever is polling. Its idle threads end by
         * themselves.
         */
        fun revoke() {
            isRevoked = true
            pool.evictAll()
        }
    }

    private class UserAuthorityClient(val authorities: Set<String>, val client: RevocableClient)

    private fun OkHttpClient.trusting(
        trustManager: X509TrustManager,
        nameVerifier: HostnameVerifier?,
        pool: ConnectionPool,
        check: CertificateCheckInterceptor
    ): OkHttpClient {
        val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), null) }
        return newBuilder()
            // Threads of its own: what happens to this client must not touch the others.
            .dispatcher(Dispatcher())
            .connectionPool(pool)
            .sslSocketFactory(context.socketFactory, trustManager)
            .apply { if (nameVerifier != null) hostnameVerifier(nameVerifier) }
            .addNetworkInterceptor(check)
            .build()
    }

    private data class ApprovedKey(val connectionId: UUID, val host: String, val port: Int, val fingerprint: String)
}
