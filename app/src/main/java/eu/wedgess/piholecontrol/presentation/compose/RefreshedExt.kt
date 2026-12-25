package eu.wedgess.piholecontrol.presentation.compose

import androidx.annotation.StringRes
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.utils.UiText

/**
 * Data that was read once stays on the screen, with a note when it is not current any more. A failure takes the whole
 * screen only when there is nothing else to show.
 */
fun <T, R> Refreshed<T>.toUIResult(
    errorTitle: UiText,
    onRetry: () -> Unit,
    toResult: (T) -> UIResult<R>
): UIResult<R> {
    val lastSuccess = lastSuccess
    val failure = failure
    return when {
        lastSuccess != null -> toResult(lastSuccess.value).withRefreshStatus(
            RefreshStatus(lastSuccess.freshness, hasFailed = failure != null, isRetrying, onRetry = onRetry)
        )

        failure == null || isRetrying -> UIResult.Loading(ResultType.Loading.WithTitle())

        else -> UIResult.Error(
            ResultType.Error.WithTitleAndSubTitleAndRetry(
                title = errorTitle,
                subTitle = failure.reason.toUiText(),
                onRetry = onRetry
            )
        )
    }
}

fun RefreshFailure.Reason.toUiText(): UiText = UiText.StringResource(
    when (this) {
        RefreshFailure.Reason.Unreachable,
        RefreshFailure.Reason.NameNotFound,
        RefreshFailure.Reason.TimedOut,
        RefreshFailure.Reason.ServerError,
        RefreshFailure.Reason.RateLimited,
        RefreshFailure.Reason.Unknown -> passingFailureMessage()

        RefreshFailure.Reason.InsecureConnection,
        RefreshFailure.Reason.CertificateUntrusted,
        RefreshFailure.Reason.CertificateWrongName,
        RefreshFailure.Reason.CertificateExpired,
        RefreshFailure.Reason.CertificateNotYetValid,
        RefreshFailure.Reason.CertificateChanged,
        RefreshFailure.Reason.CertificateReviewRequired ->
            certificateProblem?.message ?: R.string.refresh_failure_insecure_connection
        RefreshFailure.Reason.Redirected -> R.string.refresh_failure_redirected
        RefreshFailure.Reason.NotSupported -> R.string.refresh_failure_not_supported
        RefreshFailure.Reason.UnreadableAnswer -> R.string.refresh_failure_unreadable_answer
        RefreshFailure.Reason.AccessDenied -> R.string.refresh_failure_access_denied
        RefreshFailure.Reason.SignInRefused -> R.string.refresh_failure_sign_in_refused
        RefreshFailure.Reason.CredentialsUnavailable -> R.string.refresh_failure_credentials_unavailable
        RefreshFailure.Reason.AuthenticationRequired -> R.string.refresh_failure_authentication_required
    }
)

/** For failures that can be over at any moment. */
@StringRes
private fun RefreshFailure.Reason.passingFailureMessage(): Int = when (this) {
    RefreshFailure.Reason.Unreachable -> R.string.refresh_failure_unreachable
    RefreshFailure.Reason.NameNotFound -> R.string.refresh_failure_name_not_found
    RefreshFailure.Reason.TimedOut -> R.string.refresh_failure_timed_out
    RefreshFailure.Reason.ServerError -> R.string.refresh_failure_server_error
    RefreshFailure.Reason.RateLimited -> R.string.refresh_failure_rate_limited
    else -> R.string.refresh_failure_unknown
}
