package eu.wedgess.piholecontrol.presentation.connections.modify.model

import androidx.annotation.StringRes
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ConnectionChanged
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ConnectionNotSaved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CredentialsNotStored
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.toRefreshFailure
import eu.wedgess.piholecontrol.presentation.compose.message

/** Why the connection in the form was not saved, and what to check. Holds no address and nothing the server sent. */
@StringRes
fun Throwable.toConnectionFailureMessage(): Int = when (this) {
    is ConnectionChanged -> R.string.connection_failure_changed
    is CredentialsNotStored -> R.string.connection_failure_password_not_stored
    is ConnectionNotSaved -> R.string.connection_failure_not_saved
    else -> toRefreshFailure().reason.connectionMessage()
}

@StringRes
private fun Reason.connectionMessage(): Int =
    when (this) {
        Reason.SignInRefused -> R.string.connection_failure_sign_in_refused
        Reason.CredentialsUnavailable -> R.string.refresh_failure_credentials_unavailable
        Reason.AuthenticationRequired -> R.string.connection_failure_authentication_required
        Reason.AccessDenied -> R.string.connection_failure_access_denied
        Reason.NameNotFound,
        Reason.Unreachable,
        Reason.Redirected,
        Reason.TimedOut -> addressMessage()
        Reason.InsecureConnection,
        Reason.CertificateUntrusted,
        Reason.CertificateWrongName,
        Reason.CertificateExpired,
        Reason.CertificateNotYetValid,
        Reason.CertificateChanged,
        Reason.CertificateReviewRequired ->
            certificateProblem?.message ?: R.string.connection_failure_insecure_connection
        Reason.NotSupported, Reason.UnreadableAnswer -> R.string.connection_failure_not_a_pi_hole
        Reason.RateLimited -> R.string.connection_failure_rate_limited
        Reason.ServerError -> R.string.connection_failure_server_error
        Reason.Unknown -> R.string.connection_failure_unknown
    }

/** For a server that could not be reached at the address. */
@StringRes
private fun Reason.addressMessage(): Int = when (this) {
    Reason.NameNotFound -> R.string.connection_failure_name_not_found
    Reason.TimedOut -> R.string.connection_failure_timed_out
    Reason.Redirected -> R.string.connection_failure_redirected
    else -> R.string.connection_failure_unreachable
}
