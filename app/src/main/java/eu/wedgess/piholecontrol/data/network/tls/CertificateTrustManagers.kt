package eu.wedgess.piholecontrol.data.network.tls

import android.annotation.SuppressLint
import eu.wedgess.piholecontrol.domain.model.ApprovedCertificateMismatch
import java.net.Socket
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.Certificate
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

/** The SHA-256 of the whole certificate, as lower-case hex. */
fun Certificate.sha256Fingerprint(): String =
    MessageDigest.getInstance("SHA-256").digest(encoded).joinToString("") { "%02x".format(it) }

/** The certificate authorities that were installed on the phone, not those that came with it. */
fun interface UserCertificateAuthorities {
    fun certificates(): List<X509Certificate>
}

object AndroidUserCertificateAuthorities : UserCertificateAuthorities {
    override fun certificates(): List<X509Certificate> {
        val store = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
        return store.aliases().toList()
            .filter { it.startsWith("user:") }
            .mapNotNull { store.getCertificate(it) as? X509Certificate }
    }
}

/** The check of the platform, as it applies to the app, or of the given authorities only. */
internal fun platformTrustManager(authorities: KeyStore? = null): X509TrustManager =
    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        .apply { init(authorities) }
        .trustManagers
        .filterIsInstance<X509TrustManager>()
        .first()

/**
 * Accepts the one certificate that the user approved, while it is valid, and no other. That the server holds the key
 * of the certificate is proven by the handshake itself.
 */
@SuppressLint("CustomX509TrustManager")
internal class ApprovedCertificateTrustManager(private val fingerprint: String) : X509TrustManager {

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
        val certificate = chain.firstOrNull() ?: throw CertificateException("No certificate")
        if (certificate.sha256Fingerprint() != fingerprint) throw ApprovedCertificateMismatch()
        certificate.checkValidity()
    }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
        throw CertificateException("The app is never a server")

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

/**
 * The name in an approved certificate is not compared, since the user named the exact certificate for this address.
 * A Pi-hole's own certificate names `pi.hole`, never its IP address.
 */
internal fun approvedCertificateNameVerifier(fingerprint: String) = HostnameVerifier { _, session ->
    session.peerCertificates.firstOrNull()?.sha256Fingerprint() == fingerprint
}

/**
 * First the check of the platform, with everything it includes. Only when that refuses, the authorities installed on
 * the phone are asked, and nothing else: they cannot make a difference for a certificate of a public authority.
 *
 * The installed authorities are read for each such handshake, so one that was removed is not trusted afterwards.
 */
@SuppressLint("CustomX509TrustManager")
internal class UserAuthorityTrustManager(
    private val platform: X509ExtendedTrustManager,
    private val userAuthorities: UserCertificateAuthorities
) : X509ExtendedTrustManager() {

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket?) =
        orUserAuthorities(chain, authType) { platform.checkServerTrusted(chain, authType, socket) }

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine?) =
        orUserAuthorities(chain, authType) { platform.checkServerTrusted(chain, authType, engine) }

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) =
        orUserAuthorities(chain, authType) { platform.checkServerTrusted(chain, authType) }

    private inline fun orUserAuthorities(chain: Array<X509Certificate>, authType: String, check: () -> Unit) {
        try {
            check()
        } catch (refusal: CertificateException) {
            val installed = userAuthorities.certificates()
            if (installed.isEmpty()) throw refusal
            val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
                load(null)
                installed.forEachIndexed { index, certificate -> setCertificateEntry("user-$index", certificate) }
            }
            platformTrustManager(store).checkServerTrusted(chain, authType)
        }
    }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket?) = refuseClient()

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine?) =
        refuseClient()

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = refuseClient()

    private fun refuseClient(): Unit = throw CertificateException("The app is never a server")

    override fun getAcceptedIssuers(): Array<X509Certificate> =
        platform.acceptedIssuers + userAuthorities.certificates()
}
