package eu.wedgess.piholecontrol.data.security

import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.CredentialProblem
import eu.wedgess.piholecontrol.fakes.InMemoryKeys
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.security.ProviderException
import java.util.UUID
import javax.crypto.SecretKey

@RunWith(AndroidJUnit4::class)
class SecretCipherTest {

    private val keys = InMemoryKeys()
    private val cipher = SecretCipher(keys)
    private val id = UUID.randomUUID()

    @Test
    fun `what was encrypted can be read again`() {
        listOf("synthetic", "pässwörd-密码-🔑", " spaces kept ", "a".repeat(10_000)).forEach { value ->
            assertThat(read(write(value))).isEqualTo(value)
        }
    }

    @Test
    fun `an empty value is not stored and needs no key`() {
        assertThat(cipher.encrypt("", id, SecretField.Password)).isNull()
        assertThat(cipher.decrypt(null, id, SecretField.Password)).isEmpty()
        assertThat(keys.keysMade).isEqualTo(0)
    }

    @Test
    fun `the value is not in what is stored, which starts with the format version`() {
        val stored = write("synthetic-secret")

        assertThat(stored.toString(Charsets.ISO_8859_1)).doesNotContain("synthetic-secret")
        assertThat(stored[0]).isEqualTo(1.toByte())
        // Version, nonce, ciphertext and tag.
        assertThat(stored.size).isEqualTo(1 + 12 + "synthetic-secret".length + 16)
    }

    @Test
    fun `every encryption has its own nonce, also of the same value`() {
        val nonces = List(100) { write("same").copyOfRange(1, 13).toList() }

        assertThat(nonces.toSet()).hasSize(100)
        assertThat(keys.keysMade).isEqualTo(1)
    }

    @Test
    fun `a change anywhere in the nonce, the ciphertext or the tag is noticed`() {
        val stored = write("synthetic")

        (1 until stored.size).forEach { index ->
            val changed = stored.copyOf().apply { this[index] = (this[index].toInt() xor 1).toByte() }
            assertThat(failureOf { read(changed) }).isEqualTo(SecretFailure.NotAuthentic)
        }
    }

    @Test
    fun `another connection, another field or another key cannot read it`() {
        val stored = write("synthetic")

        assertThat(failureOf { cipher.decrypt(stored, UUID.randomUUID(), SecretField.Password) })
            .isEqualTo(SecretFailure.NotAuthentic)
        SecretField.entries.minus(SecretField.Password).forEach { field ->
            assertThat(failureOf { cipher.decrypt(stored, id, field) }).isEqualTo(SecretFailure.NotAuthentic)
        }
        keys.key = InMemoryKeys.newKey()
        assertThat(failureOf { read(stored) }).isEqualTo(SecretFailure.NotAuthentic)
    }

    @Test
    fun `a value that is cut short or too short is refused`() {
        val stored = write("synthetic")

        assertThat(failureOf { read(stored.copyOf(stored.size - 1)) }).isEqualTo(SecretFailure.NotAuthentic)
        listOf(0, 1, 13, 29).forEach { length ->
            assertThat(failureOf { read(stored.copyOf(length)) }).isEqualTo(SecretFailure.Malformed)
        }
    }

    @Test
    fun `an unknown format version is refused without touching the key`() {
        val stored = write("synthetic").apply { this[0] = 2 }
        keys.isBroken = true

        assertThat(failureOf { read(stored) }).isEqualTo(SecretFailure.UnsupportedVersion)
    }

    @Test
    fun `a missing key is reported and not replaced`() {
        val stored = write("synthetic")
        keys.key = null

        assertThat(failureOf { read(stored) }).isEqualTo(SecretFailure.KeyMissing)
        assertThat(keys.key).isNull()
        assertThat(keys.keysMade).isEqualTo(1)
    }

    @Test
    fun `failures of the key store are told apart from a lost key`() {
        val stored = write("synthetic")

        assertThat(failureOf { failingWith(ProviderException()).decrypt(stored, id, SecretField.Password) })
            .isEqualTo(SecretFailure.KeyStoreFailed)
        assertThat(
            failureOf { failingWith(KeyPermanentlyInvalidatedException()).decrypt(stored, id, SecretField.Password) }
        ).isEqualTo(SecretFailure.KeyInvalidated)
        keys.isBroken = true
        assertThat(failureOf { read(stored) }).isEqualTo(SecretFailure.KeyStoreFailed)
        assertThat(failureOf { write("other") }).isEqualTo(SecretFailure.KeyStoreFailed)
    }

    @Test
    fun `only a key store failure is temporary`() {
        SecretFailure.entries.forEach { failure ->
            assertThat(failure.problem).isEqualTo(
                if (failure == SecretFailure.KeyStoreFailed) {
                    CredentialProblem.TemporarilyUnavailable
                } else {
                    CredentialProblem.Unreadable
                }
            )
        }
    }

    @Test
    fun `a failure says nothing about the value`() {
        val stored = write("synthetic-secret")
        keys.key = InMemoryKeys.newKey()

        val failure = assertThrows(SecretException::class.java) { read(stored) }

        assertThat(failure.stackTraceToString()).doesNotContain("synthetic-secret")
    }

    private fun write(value: String) = checkNotNull(cipher.encrypt(value, id, SecretField.Password))

    private fun read(stored: ByteArray) = cipher.decrypt(stored, id, SecretField.Password)

    private fun failureOf(action: () -> Unit) = assertThrows(SecretException::class.java) { action() }.failure

    private fun failingWith(failure: Exception) = SecretCipher(
        object : SecretKeys {
            override fun find(): SecretKey = throw failure
            override fun findOrCreate(): SecretKey = throw failure
        }
    )
}
