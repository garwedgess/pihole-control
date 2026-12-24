package eu.wedgess.piholecontrol.data.security

import javax.crypto.SecretKey

/** Where the one key lives with which secrets are encrypted. */
interface SecretKeys {
    /** The key, or null when there is none. Throws when it cannot be told, so that nothing replaces it. */
    fun find(): SecretKey?

    /** The key, making it first when there is none. An existing key is never replaced. */
    fun findOrCreate(): SecretKey
}
