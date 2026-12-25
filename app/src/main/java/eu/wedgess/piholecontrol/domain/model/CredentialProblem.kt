package eu.wedgess.piholecontrol.domain.model

/** Why the saved passwords of a connection cannot be used. Nothing is sent for such a connection. */
enum class CredentialProblem {
    /** They are still stored in clear text, as an earlier version left them: securing them has not worked yet. */
    NotYetSecured,

    /** They cannot be decrypted, now or later: the key is gone, or what is stored was damaged. Type them again. */
    Unreadable,

    /** The key store of the phone did not answer as it should. It may the next time. */
    TemporarilyUnavailable
}
