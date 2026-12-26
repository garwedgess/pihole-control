package eu.wedgess.piholecontrol.data.security

import android.security.keystore.KeyInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory

/**
 * PHC-016 on the Android Keystore of a device or emulator. It uses a key of its own and leaves the one of the app
 * alone. On an emulator the key store is software, so nothing here says anything about secure hardware.
 */
@RunWith(AndroidJUnit4::class)
class AndroidKeystoreSecretsTest {

    private val keys = AndroidKeystoreKeys(ALIAS)
    private val cipher = SecretCipher(keys)
    private val id = UUID.randomUUID()

    @Before
    @After
    fun removeTestKey() {
        keyStore().deleteEntry(ALIAS)
    }

    @Test
    fun aKeyIsMadeOnFirstUseAndItsBytesCannotBeRead() {
        assertNull(keys.find())

        write("synthetic")

        val key = checkNotNull(keys.find())
        assertNull(key.encoded)
        val info = SecretKeyFactory.getInstance(key.algorithm, "AndroidKeyStore")
            .getKeySpec(key, KeyInfo::class.java) as KeyInfo
        assertEquals(256, info.keySize)
        assertArrayEquals(arrayOf("GCM"), info.blockModes)
        assertEquals(false, info.isUserAuthenticationRequired)
    }

    @Test
    fun whatWasEncryptedCanBeReadByALaterInstance() {
        val values = listOf("synthetic", "pässwörd-密码-🔑", "a".repeat(10_000))
        val stored = values.map(::write)

        val later = SecretCipher(AndroidKeystoreKeys(ALIAS))

        assertEquals(values, stored.map { later.decrypt(it, id, SecretField.Password) })
    }

    @Test
    fun theKeyStoreChoosesANewNonceEveryTime() {
        val nonces = List(20) { write("same").copyOfRange(1, 13).toList() }

        assertEquals(20, nonces.toSet().size)
    }

    @Test
    fun aChangedValueOrAnotherPlaceIsRefused() {
        val stored = write("synthetic")
        val changed = stored.copyOf().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }

        assertEquals(SecretFailure.NotAuthentic, failureOf { read(changed) })
        assertEquals(SecretFailure.NotAuthentic, failureOf { read(stored.copyOf(stored.size - 1)) })
        assertEquals(
            SecretFailure.NotAuthentic,
            failureOf { cipher.decrypt(stored, UUID.randomUUID(), SecretField.Password) }
        )
        assertEquals(SecretFailure.NotAuthentic, failureOf { cipher.decrypt(stored, id, SecretField.Session) })
    }

    @Test
    fun aDeletedKeyIsReportedAndNotReplacedByReading() {
        val stored = write("synthetic")
        keyStore().deleteEntry(ALIAS)

        assertEquals(SecretFailure.KeyMissing, failureOf { read(stored) })
        assertNull(keys.find())

        // The next value that is saved gets a new key, which does not read the old one.
        write("new")
        assertNotNull(keys.find())
        assertEquals(SecretFailure.NotAuthentic, failureOf { read(stored) })
    }

    @Test
    fun firstUseFromSeveralThreadsMakesOneKey() {
        val pool = Executors.newFixedThreadPool(8)
        val stored = pool.invokeAll(List(32) { Callable { write("value-$it") } }).map { it.get() }
        pool.shutdown()

        assertEquals(List(32) { "value-$it" }, stored.map(::read))
    }

    @Test
    fun anotherKeyOfTheAppIsLeftAlone() {
        val other = AndroidKeystoreKeys(OTHER_ALIAS)
        val before: SecretKey = other.findOrCreate()
        val stored = checkNotNull(SecretCipher(other).encrypt("kept", id, SecretField.Password))

        write("synthetic")
        keyStore().deleteEntry(ALIAS)

        assertNotNull(before)
        assertEquals("kept", SecretCipher(other).decrypt(stored, id, SecretField.Password))
        keyStore().deleteEntry(OTHER_ALIAS)
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun write(value: String) = checkNotNull(cipher.encrypt(value, id, SecretField.Password))

    private fun read(stored: ByteArray) = cipher.decrypt(stored, id, SecretField.Password)

    private fun failureOf(action: () -> Unit) = assertThrows(SecretException::class.java) { action() }.failure

    private companion object {
        const val ALIAS = "test-connection-secrets"
        const val OTHER_ALIAS = "test-other-key"
    }
}
