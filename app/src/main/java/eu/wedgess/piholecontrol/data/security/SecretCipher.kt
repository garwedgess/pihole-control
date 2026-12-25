package eu.wedgess.piholecontrol.data.security

import android.security.keystore.KeyPermanentlyInvalidatedException
import eu.wedgess.piholecontrol.domain.model.CredentialProblem
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.ProviderException
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

/** Which secret of a connection a value is. The codes are part of the stored format and never change. */
enum class SecretField(val code: Byte) {
    Password(code = 1),
    ProxyPassword(code = 2),
    Session(code = 3)
}

enum class SecretFailure(val problem: CredentialProblem) {
    KeyMissing(CredentialProblem.Unreadable),
    KeyInvalidated(CredentialProblem.Unreadable),

    /** Changed, damaged, encrypted with another key, or moved to another connection or field. */
    NotAuthentic(CredentialProblem.Unreadable),
    UnsupportedVersion(CredentialProblem.Unreadable),
    Malformed(CredentialProblem.Unreadable),
    KeyStoreFailed(CredentialProblem.TemporarilyUnavailable)
}

/** Says what kind of failure it was, and nothing about the value. */
class SecretException(val failure: SecretFailure, cause: Throwable? = null) : Exception(failure.name, cause)

/**
 * AES-GCM with a new nonce for every value. Stored is `version | nonce | ciphertext and tag`. Version, field and the
 * id of the connection are authenticated with it, so a value only decrypts where it was written.
 */
class SecretCipher(private val keys: SecretKeys) {

    /** @return null for an empty value: there is nothing to protect, and no key to lose. */
    fun encrypt(value: String, connectionId: UUID, field: SecretField): ByteArray? {
        if (value.isEmpty()) return null
        return reportingFailures {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            // The provider chooses the nonce. A key in the Android Keystore does not accept one from the app.
            cipher.init(Cipher.ENCRYPT_MODE, keys.findOrCreate())
            check(cipher.iv.size == NONCE_BYTES)
            cipher.updateAAD(associatedData(connectionId, field))
            byteArrayOf(VERSION) + cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        }
    }

    fun decrypt(stored: ByteArray?, connectionId: UUID, field: SecretField): String {
        if (stored == null) return ""
        formatFailure(stored)?.let { throw SecretException(it) }
        return reportingFailures {
            val key = keys.find() ?: throw SecretException(SecretFailure.KeyMissing)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, stored, 1, NONCE_BYTES))
            cipher.updateAAD(associatedData(connectionId, field))
            val start = 1 + NONCE_BYTES
            cipher.doFinal(stored, start, stored.size - start).toString(Charsets.UTF_8)
        }
    }

    /** What can be told without the key. */
    private fun formatFailure(stored: ByteArray): SecretFailure? = when {
        stored.size <= 1 + NONCE_BYTES + TAG_BITS / Byte.SIZE_BITS -> SecretFailure.Malformed
        stored[0] != VERSION -> SecretFailure.UnsupportedVersion
        else -> null
    }

    /** Of fixed length, so no two combinations give the same bytes. */
    private fun associatedData(connectionId: UUID, field: SecretField): ByteArray =
        ByteBuffer.allocate(2 + 2 * Long.SIZE_BYTES)
            .put(VERSION)
            .put(field.code)
            .putLong(connectionId.mostSignificantBits)
            .putLong(connectionId.leastSignificantBits)
            .array()

    private inline fun <T> reportingFailures(action: () -> T): T = try {
        action()
    } catch (failure: AEADBadTagException) {
        throw SecretException(SecretFailure.NotAuthentic, failure)
    } catch (failure: KeyPermanentlyInvalidatedException) {
        throw SecretException(SecretFailure.KeyInvalidated, failure)
    } catch (failure: GeneralSecurityException) {
        throw SecretException(SecretFailure.KeyStoreFailed, failure)
    } catch (failure: ProviderException) {
        // How the Android Keystore reports that its service failed.
        throw SecretException(SecretFailure.KeyStoreFailed, failure)
    }

    private companion object {
        const val VERSION: Byte = 1
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val NONCE_BYTES = 12
        const val TAG_BITS = 128
    }
}
