package eu.wedgess.piholecontrol.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * An AES-256 key in the Android Keystore, which the app can use but not read. It does not ask for a fingerprint or
 * screen lock, because the app signs in again by itself while it is open.
 */
class AndroidKeystoreKeys(
    /** Tests use another, so that they never touch the key of the saved passwords. */
    private val alias: String = ALIAS
) : SecretKeys {

    private val keyStore by lazy { KeyStore.getInstance(PROVIDER).apply { load(null) } }

    @Synchronized
    override fun find(): SecretKey? {
        if (!keyStore.containsAlias(alias)) return null
        return keyStore.getKey(alias, null) as? SecretKey ?: throw UnrecoverableKeyException("The key cannot be read")
    }

    @Synchronized
    override fun findOrCreate(): SecretKey = find() ?: KeyGenerator
        .getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        .apply {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_BITS)
                    .build()
            )
        }
        .generateKey()

    companion object {
        const val ALIAS = "connection-secrets"
        private const val PROVIDER = "AndroidKeyStore"
        private const val KEY_BITS = 256
    }
}
