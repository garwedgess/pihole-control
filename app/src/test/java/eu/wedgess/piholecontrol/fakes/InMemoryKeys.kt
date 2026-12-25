package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.data.security.SecretKeys
import java.security.KeyStoreException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Real AES keys that live in memory, with the failures a key store can have. It says nothing about the Android
 * Keystore, which the instrumented tests use.
 */
class InMemoryKeys : SecretKeys {
    var key: SecretKey? = null

    /** While true, every access fails as when the key store service is not available. */
    var isBroken = false
    var keysMade = 0
        private set

    @Synchronized
    override fun find(): SecretKey? {
        if (isBroken) throw KeyStoreException("synthetic failure")
        return key
    }

    @Synchronized
    override fun findOrCreate(): SecretKey = find() ?: newKey().also {
        key = it
        keysMade++
    }

    companion object {
        fun newKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    }
}
