package eu.wedgess.piholecontrol.data.network.tls

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.fakes.TestCertificates
import eu.wedgess.piholecontrol.fakes.TestCertificates.fingerprint
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.Security
import java.security.cert.Certificate
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Collections
import java.util.Date
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedTrustManager

class CertificateTrustManagersTest {

    private val authority = TestCertificates.authority
    private val server = TestCertificates.server(signedBy = authority)
    private val chain = arrayOf(server.certificate, authority.certificate)

    private val userTrustManager = UserAuthorityTrustManager(
        platformTrustManager() as X509ExtendedTrustManager
    ) { listOf(authority.certificate) }
    private val approvedTrustManager = ApprovedCertificateTrustManager(server.fingerprint)

    @After
    fun tearDown() = Security.removeProvider(FakeAndroidStore.NAME)

    /** The store of Android also holds the authorities it came with, which the platform check already asks. */
    @Test
    fun `only installed authorities are read from the store of Android`() {
        val installed = authority.certificate
        val shipped = TestCertificates.server().certificate
        Security.addProvider(FakeAndroidStore(mapOf("user:1.0" to installed, "system:2.0" to shipped)))

        assertThat(AndroidUserCertificateAuthorities.certificates()).containsExactly(installed)
    }

    @Test
    fun `installed authorities are asked when the platform refuses`() {
        userTrustManager.checkServerTrusted(chain, "ECDHE_ECDSA")

        assertThat(userTrustManager.acceptedIssuers.asList()).contains(authority.certificate)
    }

    @Test
    fun `without installed authorities the refusal of the platform stands`() {
        val manager = UserAuthorityTrustManager(platformTrustManager() as X509ExtendedTrustManager) { emptyList() }

        assertThrows(CertificateException::class.java) { manager.checkServerTrusted(chain, "ECDHE_ECDSA") }
    }

    @Test
    fun `an approval needs a certificate`() {
        assertThrows(CertificateException::class.java) {
            approvedTrustManager.checkServerTrusted(emptyArray(), "ECDHE_ECDSA")
        }
    }

    @Test
    fun `no client is ever trusted`() {
        listOf(userTrustManager, approvedTrustManager).forEach {
            assertThrows(CertificateException::class.java) { it.checkClientTrusted(chain, "ECDHE_ECDSA") }
        }
        assertThrows(CertificateException::class.java) {
            userTrustManager.checkClientTrusted(chain, "ECDHE_ECDSA", null as SSLEngine?)
        }
        assertThrows(CertificateException::class.java) {
            userTrustManager.checkClientTrusted(chain, "ECDHE_ECDSA", null as java.net.Socket?)
        }
        assertThat(approvedTrustManager.acceptedIssuers).isEmpty()
    }

    private class FakeAndroidStore(private val certificates: Map<String, X509Certificate>) :
        Provider(NAME, 1.0, "The store of Android, for a test") {

        init {
            val entries = certificates
            putService(
                object : Service(this, "KeyStore", NAME, Store::class.java.name, null, null) {
                    override fun newInstance(constructorParameter: Any?) = Store(entries)
                }
            )
        }

        companion object {
            const val NAME = "AndroidCAStore"
        }
    }

    private class Store(private val certificates: Map<String, X509Certificate>) : KeyStoreSpi() {
        override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
        override fun engineAliases() = Collections.enumeration(certificates.keys)
        override fun engineGetCertificate(alias: String): Certificate? = certificates[alias]
        override fun engineContainsAlias(alias: String) = alias in certificates
        override fun engineSize() = certificates.size
        override fun engineIsCertificateEntry(alias: String) = alias in certificates
        override fun engineIsKeyEntry(alias: String) = false
        override fun engineGetKey(alias: String, password: CharArray): Key? = null
        override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null
        override fun engineGetCreationDate(alias: String) = Date(0)
        override fun engineGetCertificateAlias(certificate: Certificate): String? = null
        override fun engineSetKeyEntry(alias: String, key: Key, password: CharArray, chain: Array<Certificate>) =
            throw UnsupportedOperationException()
        override fun engineSetKeyEntry(alias: String, key: ByteArray, chain: Array<Certificate>) =
            throw UnsupportedOperationException()
        override fun engineSetCertificateEntry(alias: String, certificate: Certificate) =
            throw UnsupportedOperationException()
        override fun engineDeleteEntry(alias: String) = throw UnsupportedOperationException()
        override fun engineStore(stream: OutputStream, password: CharArray) = throw UnsupportedOperationException()
    }
}
