package eu.wedgess.piholecontrol.data.network.tls

import android.annotation.SuppressLint
import eu.wedgess.piholecontrol.domain.model.CertificateDetails
import eu.wedgess.piholecontrol.domain.model.CertificateInspection
import eu.wedgess.piholecontrol.domain.model.CertificateProblem
import eu.wedgess.piholecontrol.domain.model.toCertificateProblem
import eu.wedgess.piholecontrol.domain.repository.CertificateRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.cert.CertificateException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/**
 * Looks at the TLS of a server the way a request would, with the same names, proxy and checks, and ends before
 * anything is sent: no request line, header or password leaves the phone.
 */
class TlsInspector(
    private val okHttpClient: OkHttpClient,
    private val dispatcherProvider: DispatcherProvider
) : CertificateRepository {

    /**
     * Returns the certificate of the server when it passes the normal check.
     *
     * @throws IOException when it does not, or cannot be reached.
     */
    suspend fun checkNormally(host: String, port: Int) = withContext(dispatcherProvider.io) {
        handshake(okHttpClient.newBuilder(), host, port)
    }

    override suspend fun inspect(host: String, port: Int): Result<CertificateInspection> =
        withContext(dispatcherProvider.io) {
            resultOf {
                val certificate = certificateOf(host, port)
                val problem = dateProblemOf(certificate) ?: normalProblemOf(certificate, host, port)
                CertificateInspection(certificate.details(), problem)
            }
        }

    /** A handshake that records the certificate and then always fails, so it can never carry a request. */
    private fun certificateOf(host: String, port: Int): X509Certificate {
        val recorder = RecordingTrustManager()
        val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(recorder), null) }
        val failure = runCatching {
            handshake(okHttpClient.newBuilder().sslSocketFactory(context.socketFactory, recorder), host, port)
        }.exceptionOrNull()
        return recorder.certificate ?: throw failure ?: IOException("No certificate")
    }

    /** The verdict must be about the certificate that is shown, so a second, different one is an error. */
    private suspend fun normalProblemOf(shown: X509Certificate, host: String, port: Int): CertificateProblem? = try {
        if (checkNormally(host, port) != shown) throw IOException("The certificate changed while it was looked at")
        null
    } catch (failure: IOException) {
        failure.toCertificateProblem() ?: throw failure
    }

    private fun dateProblemOf(certificate: X509Certificate): CertificateProblem? = try {
        certificate.checkValidity()
        null
    } catch (_: CertificateExpiredException) {
        CertificateProblem.Expired
    } catch (_: CertificateNotYetValidException) {
        CertificateProblem.NotYetValid
    }

    /** Returns the certificate of the connection when the handshake succeeds. */
    private fun handshake(builder: OkHttpClient.Builder, host: String, port: Int): X509Certificate? {
        var certificate: X509Certificate? = null
        // None of the interceptors of requests, and no connection that is already open.
        builder.interceptors().clear()
        builder.networkInterceptors().clear()
        val client = builder
            .connectionPool(ConnectionPool())
            .addNetworkInterceptor(
                Interceptor { chain ->
                    // Only HTTPS is asked for, and a network interceptor runs on an open connection.
                    val socket = chain.connection()?.socket() as SSLSocket
                    certificate = socket.session.peerCertificates.first() as X509Certificate
                    throw HandshakeComplete()
                }
            )
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .build()
        val url = HttpUrl.Builder().scheme("https").host(host).port(port).build()
        try {
            client.newCall(Request.Builder().url(url).build()).execute().close()
        } catch (_: HandshakeComplete) {
            return certificate
        } finally {
            client.connectionPool.evictAll()
        }
        return null
    }

    private fun X509Certificate.details() = CertificateDetails(
        fingerprint = sha256Fingerprint(),
        subject = subjectX500Principal.name,
        issuer = issuerX500Principal.name,
        validFrom = notBefore,
        validUntil = notAfter,
        names = subjectAlternativeNames.orEmpty().mapNotNull { it.getOrNull(1) as? String }
    )

    private class HandshakeComplete : IOException()

    @SuppressLint("CustomX509TrustManager")
    private class RecordingTrustManager : X509TrustManager {
        var certificate: X509Certificate? = null

        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            certificate = chain.firstOrNull()
            throw CertificateException("Only looked at")
        }

        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
            throw CertificateException("The app is never a server")

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
}
