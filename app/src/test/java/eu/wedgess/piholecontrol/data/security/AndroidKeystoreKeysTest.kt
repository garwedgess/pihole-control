package eu.wedgess.piholecontrol.data.security

import android.security.keystore.KeyGenParameterSpec
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.UnrecoverableKeyException
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * What [AndroidKeystoreKeys] decides, against a stand-in for the key store that can be in states a real one is rarely
 * in. The instrumented tests use the real Android Keystore.
 */
@RunWith(AndroidJUnit4::class)
class AndroidKeystoreKeysTest {

    private val keys = AndroidKeystoreKeys()

    @Before
    fun setUp() {
        entries.clear()
        generated = mutableListOf()
        Security.addProvider(StandInProvider())
    }

    @After
    fun tearDown() = Security.removeProvider("AndroidKeyStore")

    @Test
    fun `without a key there is none, and looking makes none`() {
        assertThat(keys.find()).isNull()
        assertThat(generated).isEmpty()
    }

    @Test
    fun `one key is made, for encryption with GCM only, and then used`() {
        val first = keys.findOrCreate()

        assertThat(keys.findOrCreate()).isEqualTo(first)
        assertThat(keys.find()).isEqualTo(first)
        val spec = generated.single()
        assertThat(spec.keystoreAlias).isEqualTo(AndroidKeystoreKeys.ALIAS)
        assertThat(spec.keySize).isEqualTo(256)
        assertThat(spec.blockModes.toList()).containsExactly("GCM")
        assertThat(spec.isUserAuthenticationRequired).isFalse()
    }

    @Test
    fun `a key that is there and cannot be read is not replaced`() {
        entries[AndroidKeystoreKeys.ALIAS] = null

        assertThrows(UnrecoverableKeyException::class.java) { keys.find() }
        assertThrows(UnrecoverableKeyException::class.java) { keys.findOrCreate() }
        assertThat(generated).isEmpty()
    }

    @Suppress("DEPRECATION")
    class StandInProvider : Provider("AndroidKeyStore", 1.0, "stand-in") {
        init {
            put("KeyStore.AndroidKeyStore", StandInKeyStore::class.java.name)
            put("KeyGenerator.AES", StandInKeyGenerator::class.java.name)
        }
    }

    class StandInKeyStore : KeyStoreSpi() {
        override fun engineContainsAlias(alias: String) = alias in entries
        override fun engineGetKey(alias: String, password: CharArray?): Key? = entries[alias]
        override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
        override fun engineStore(stream: OutputStream?, password: CharArray?) = Unit
        override fun engineSize() = entries.size
        override fun engineAliases() = Collections.enumeration(entries.keys)
        override fun engineIsKeyEntry(alias: String) = alias in entries
        override fun engineIsCertificateEntry(alias: String) = false
        override fun engineGetCertificate(alias: String): Certificate? = null
        override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null
        override fun engineGetCertificateAlias(certificate: Certificate?): String? = null
        override fun engineGetCreationDate(alias: String): Date? = null
        override fun engineDeleteEntry(alias: String) = entries.remove(alias).let { }
        override fun engineSetCertificateEntry(alias: String, certificate: Certificate?) = Unit
        override fun engineSetKeyEntry(alias: String, key: ByteArray?, chain: Array<out Certificate>?) = Unit
        override fun engineSetKeyEntry(
            alias: String,
            key: Key?,
            password: CharArray?,
            chain: Array<out Certificate>?
        ) = Unit
    }

    class StandInKeyGenerator : KeyGeneratorSpi() {
        private lateinit var spec: KeyGenParameterSpec

        override fun engineInit(random: SecureRandom?) = Unit
        override fun engineInit(keysize: Int, random: SecureRandom?) = Unit
        override fun engineInit(params: AlgorithmParameterSpec?, random: SecureRandom?) {
            spec = params as KeyGenParameterSpec
        }

        override fun engineGenerateKey(): SecretKey = SecretKeySpec(ByteArray(spec.keySize / Byte.SIZE_BITS), "AES")
            .also {
                generated += spec
                entries[spec.keystoreAlias] = it
            }
    }

    private companion object {
        val entries = mutableMapOf<String, SecretKey?>()
        var generated = mutableListOf<KeyGenParameterSpec>()
    }
}
