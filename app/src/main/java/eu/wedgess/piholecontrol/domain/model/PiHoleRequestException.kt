package eu.wedgess.piholecontrol.domain.model

import kotlin.time.Duration

/**
 * Why a request to a Pi-hole did not succeed, for the cases the app treats differently. The messages are for logs: what
 * the user reads is chosen by the presentation layer, from the type.
 */
sealed class PiHoleRequestException(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** The Pi-hole refused to sign in. Trying again is useless until the user changes something. */
    class SignInRefused(message: String) : PiHoleRequestException(message)

    /** The connection was edited or removed after the request was made. Nothing was sent to the new address. */
    class ConnectionChanged : PiHoleRequestException(
        "This connection was changed or removed, so nothing was sent. Go back and try again."
    )

    /** The saved passwords of the connection cannot be used, so nothing was sent. */
    class CredentialsUnavailable(val problem: CredentialProblem) :
        PiHoleRequestException("The saved password of this connection cannot be used.")

    /** The connection used to accept any certificate, and the server's does not pass the normal check. */
    class CertificateReviewRequired(cause: Throwable) :
        PiHoleRequestException("The certificate of this Pi-hole has to be looked at.", cause)

    /** The key store of the phone did not encrypt, and nothing is ever stored in clear text instead. */
    class CredentialsNotStored(cause: Throwable) :
        PiHoleRequestException("The password could not be stored safely, so nothing was saved.", cause)

    /** Nothing was changed: the request never arrived, or it only asked for data. */
    class Unreachable(cause: Throwable) : PiHoleRequestException("The Pi-hole cannot be reached.", cause)

    /** The server sent the app to an address that it does not follow. Nothing was sent there. */
    class Redirected(cause: Throwable) : PiHoleRequestException(
        "The server sends the app to another address, which it does not follow. Check the address and API path.",
        cause
    )

    /**
     * Something answered, but not in the way a Pi-hole does. A proxy in front of it may have.
     *
     * @property isAboutChange whether this answered a change, which may or may not have been made then.
     */
    class UnexpectedAnswer(
        message: String,
        cause: Throwable? = null,
        override val httpStatus: Int? = null,
        override val retryAfter: Duration? = null,
        val isAboutChange: Boolean = false
    ) : PiHoleRequestException(message, cause), HttpFailure

    /** The connection was lost after a change was sent, so the Pi-hole may have applied it. */
    class OutcomeUnknown(cause: Throwable) :
        PiHoleRequestException("The Pi-hole did not confirm the change. Check whether it was applied.", cause)

    /** The Pi-hole answered, but did not make the change. [reason] is its own explanation, if it gave one. */
    class ChangeRefused(val reason: String) :
        PiHoleRequestException(reason.ifEmpty { "The Pi-hole did not make the change." })

    /** A rule without a group of its own belongs to the Default group, which is off, so it would do nothing. */
    class DefaultGroupOff : PiHoleRequestException("The Default group is off, so the rule would have no effect.")

    /** The phone did not write the connection. When there was a test, the Pi-hole had passed it. */
    class ConnectionNotSaved(cause: Throwable) :
        PiHoleRequestException("The connection could not be saved.", cause)

    /** The item to change was removed in the meantime, or never existed. */
    class NotFound(cause: Throwable? = null) :
        PiHoleRequestException("The Pi-hole does not have this item any more.", cause)

    /** Replacing an item got half way: the new one exists, and the old one still exists or may still exist. */
    class OriginalNotRemoved(cause: Throwable) : PiHoleRequestException(
        if (cause is OutcomeUnknown) {
            "The new version was added. Whether the old one was removed was not confirmed. Check the list."
        } else {
            "The new version was added, but the old one could not be removed. Delete it yourself."
        },
        cause
    )

    /** A Pi-hole creates a rule that is changed but does not exist. Someone removed it just before the change. */
    class RuleCreatedAgain : PiHoleRequestException(
        "Someone had just removed this rule, and changing it created it again. Delete it if you do not want it."
    )

    /**
     * A Pi-hole saves a rule before it assigns the groups, and keeps the rule when that fails.
     *
     * @property savedRule the rule as it is now, or null when that could not be read.
     */
    class GroupsNotSaved(val savedRule: FilterRuleEntity?, cause: Throwable) : PiHoleRequestException(
        if (savedRule == null) {
            "The Pi-hole did not accept the groups, but may have saved the rule without them. Check the rule."
        } else {
            "The rule was saved, but not with all chosen groups. One of them may have been removed from the Pi-hole."
        },
        cause
    )

    /**
     * The rule was to keep its groups, but has none any more. Someone removed them from the Pi-hole after the app had
     * read the rule. Nothing was sent, because the user has not seen that the rule applies to nobody now.
     */
    class GroupsRemoved(val currentRule: FilterRuleEntity) : PiHoleRequestException(
        "All groups of this rule were removed from the Pi-hole, so it applies to no client. Nothing was changed."
    )

    /** The Pi-hole already has an item with this name or address. Nothing was changed. */
    class AlreadyExists(cause: Throwable? = null) :
        PiHoleRequestException("The Pi-hole already has this item.", cause)

    /** A Pi-hole saves a list before it assigns the groups, and keeps the list when that fails. */
    class ListGroupsNotSaved(cause: Throwable) :
        PiHoleRequestException("The list was saved, but not with all chosen groups.", cause)

    /** What was to be changed is not what the Pi-hole has under that number any more. Nothing was sent. */
    class ListChanged : PiHoleRequestException("The list changed since it was read, so nothing was sent.")

    /** No request can carry the name of this rule. Nothing was sent. */
    class RuleNotChangeable :
        PiHoleRequestException("The app cannot change this rule. Use the web interface of the Pi-hole.")
}
