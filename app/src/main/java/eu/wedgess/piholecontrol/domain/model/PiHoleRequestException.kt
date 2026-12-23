package eu.wedgess.piholecontrol.domain.model

/** Why a request to a Pi-hole did not succeed, for the cases the app treats differently. The messages can be shown. */
sealed class PiHoleRequestException(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** The Pi-hole refused to sign in. Trying again is useless until the user changes something. */
    class SignInRefused(message: String) : PiHoleRequestException(message)

    /** The connection was edited or removed after the request was made. Nothing was sent to the new address. */
    class ConnectionChanged : PiHoleRequestException(
        "This connection was changed or removed, so nothing was sent. Go back and try again."
    )

    /** Nothing was changed: the request never arrived, or it only asked for data. */
    class Unreachable(cause: Throwable) : PiHoleRequestException("The Pi-hole cannot be reached.", cause)

    /** Something answered, but not in the way a Pi-hole does. A proxy in front of it may have. */
    class UnexpectedAnswer(message: String, cause: Throwable? = null) : PiHoleRequestException(message, cause)

    /** The connection was lost after a change was sent, so the Pi-hole may have applied it. */
    class OutcomeUnknown(cause: Throwable) :
        PiHoleRequestException("The Pi-hole did not confirm the change. Check whether it was applied.", cause)

    /** The Pi-hole answered, but did not make the change. [reason] is its own explanation, if it gave one. */
    class ChangeRefused(reason: String) :
        PiHoleRequestException(reason.ifEmpty { "The Pi-hole did not make the change." })

    /** The item to change was removed in the meantime, or never existed. */
    class NotFound(cause: Throwable) : PiHoleRequestException("The Pi-hole does not have this item any more.", cause)

    /** Replacing a rule got half way, and both the new and the old one exist. */
    class OriginalRuleNotRemoved(cause: Throwable) : PiHoleRequestException(
        "The changed rule was added, but the old one could not be removed. Delete it yourself.",
        cause
    )

    /** No request can carry the name of this rule. Nothing was sent. */
    class RuleNotChangeable :
        PiHoleRequestException("The app cannot change this rule. Use the web interface of the Pi-hole.")
}
