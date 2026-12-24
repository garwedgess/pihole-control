package eu.wedgess.piholecontrol.data.network.tls

import okhttp3.Interceptor
import okhttp3.Response
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket

/**
 * Looks at the certificate again before every request. A connection that is kept open, or a resumed session, is not
 * checked by the trust manager again, so it could otherwise be used after the certificate has expired.
 *
 * Added as a network interceptor: the connection exists, and nothing has been sent yet.
 *
 * @param isAllowed a further condition on the certificate of the connection.
 */
internal class CertificateCheckInterceptor(
    private val isAllowed: (X509Certificate) -> Boolean = { true }
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        // The session of the socket, not the chain that OkHttp rebuilds, which needs a known authority.
        val socket = chain.connection()?.socket() as? SSLSocket
        if (socket != null) {
            val certificate = socket.session.peerCertificates.first() as X509Certificate
            try {
                certificate.checkValidity()
                if (!isAllowed(certificate)) throw CertificateException("Not allowed any more")
            } catch (refusal: CertificateException) {
                throw SSLHandshakeException("The certificate is not accepted any more").apply { initCause(refusal) }
            }
        }
        return chain.proceed(chain.request())
    }
}
