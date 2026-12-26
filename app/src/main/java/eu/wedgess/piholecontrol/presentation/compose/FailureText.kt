package eu.wedgess.piholecontrol.presentation.compose

import androidx.annotation.StringRes
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.toRefreshFailure
import eu.wedgess.piholecontrol.utils.UiText

/**
 * What the user reads when something they asked for did not happen. The words of an exception are never shown: they are
 * written for logs, are not translated and can hold an address or a path. The one exception is the explanation that a
 * Pi-hole itself gives for refusing a change.
 */
fun Throwable.toFailureText(): UiText = when {
    this is PiHoleRequestException.ChangeRefused && reason.isNotEmpty() -> UiText.DynamicString(reason)
    this is PiHoleRequestException -> UiText.StringResource(ownMessage() ?: reasonMessage())
    else -> UiText.StringResource(reasonMessage())
}

/** For the failures that say more than a general reason can, above all what was changed and what was not. */
@StringRes
private fun PiHoleRequestException.ownMessage(): Int? = when (this) {
    is PiHoleRequestException.ConnectionChanged -> R.string.failure_connection_changed
    is PiHoleRequestException.CredentialsNotStored -> R.string.connection_failure_password_not_stored
    is PiHoleRequestException.OutcomeUnknown -> R.string.failure_outcome_unknown
    is PiHoleRequestException.UnexpectedAnswer -> R.string.failure_outcome_unknown.takeIf { isAboutChange }
    is PiHoleRequestException.ChangeRefused -> R.string.failure_change_refused
    is PiHoleRequestException.DefaultGroupOff -> R.string.failure_default_group_off
    is PiHoleRequestException.NotFound -> R.string.failure_not_found
    is PiHoleRequestException.ListChanged -> R.string.failure_list_changed
    is PiHoleRequestException.AlreadyExists -> R.string.failure_already_exists
    is PiHoleRequestException.RuleCreatedAgain -> R.string.failure_rule_created_again
    is PiHoleRequestException.RuleNotChangeable -> R.string.failure_rule_not_changeable
    is PiHoleRequestException.GroupsRemoved -> R.string.filters_problem_groups_removed
    else -> partialChangeMessage()
}

/** For changes of several steps that got only part of the way. */
@StringRes
private fun PiHoleRequestException.partialChangeMessage(): Int? = when (this) {
    is PiHoleRequestException.GroupsNotSaved ->
        if (savedRule == null) R.string.failure_rule_groups_unconfirmed else R.string.failure_rule_groups_not_all_saved

    is PiHoleRequestException.OriginalNotRemoved ->
        if (leavesRemovalOpen()) {
            R.string.failure_original_removal_unconfirmed
        } else {
            R.string.failure_original_not_removed
        }

    is PiHoleRequestException.ListGroupsNotSaved -> R.string.failure_list_groups_not_saved

    else -> null
}

/** No answer, or one that does not say whether the old version was removed. */
private fun PiHoleRequestException.OriginalNotRemoved.leavesRemovalOpen(): Boolean =
    cause is PiHoleRequestException.OutcomeUnknown ||
        (cause as? PiHoleRequestException.UnexpectedAnswer)?.isAboutChange == true

@StringRes
private fun Throwable.reasonMessage(): Int {
    val failure = toRefreshFailure()
    return when (failure.reason) {
        Reason.Unreachable,
        Reason.NameNotFound,
        Reason.TimedOut,
        Reason.ServerError,
        Reason.RateLimited,
        Reason.AccessDenied,
        Reason.Unknown -> failure.reason.passingMessage()

        Reason.InsecureConnection,
        Reason.CertificateUntrusted,
        Reason.CertificateWrongName,
        Reason.CertificateExpired,
        Reason.CertificateNotYetValid,
        Reason.CertificateChanged,
        Reason.CertificateReviewRequired ->
            failure.reason.certificateProblem?.message ?: R.string.refresh_failure_insecure_connection

        Reason.Redirected -> R.string.refresh_failure_redirected
        Reason.NotSupported -> R.string.refresh_failure_not_supported
        Reason.UnreadableAnswer -> R.string.refresh_failure_unreadable_answer
        Reason.SignInRefused -> R.string.refresh_failure_sign_in_refused
        Reason.CredentialsUnavailable -> R.string.refresh_failure_credentials_unavailable
        Reason.AuthenticationRequired -> R.string.refresh_failure_authentication_required
    }
}

/** Unlike the texts of screens that read again by themselves, these do not promise another try. */
@StringRes
private fun Reason.passingMessage(): Int = when (this) {
    Reason.Unreachable -> R.string.failure_unreachable
    Reason.NameNotFound -> R.string.failure_name_not_found
    Reason.TimedOut -> R.string.failure_timed_out
    Reason.ServerError -> R.string.connection_failure_server_error
    Reason.RateLimited -> R.string.failure_rate_limited
    Reason.AccessDenied -> R.string.connection_failure_access_denied
    else -> R.string.all_error_msg_unknown
}
