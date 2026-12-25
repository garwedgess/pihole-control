package eu.wedgess.piholecontrol.domain.model

import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CredentialsUnavailable
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.NotFound
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.SignInRefused
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.UnexpectedAnswer
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlin.time.Duration

/** Why data could not be read again. None of these says anything about what the Pi-hole is doing. */
data class RefreshFailure(val reason: Reason, val retryAfter: Duration? = null) {

    enum class Reason(val recovery: Recovery, val certificateProblem: CertificateProblem? = null) {
        Unreachable(Recovery.RetrySoon),
        NameNotFound(Recovery.RetrySoon),
        TimedOut(Recovery.RetrySoon),
        ServerError(Recovery.RetrySoon),
        RateLimited(Recovery.RetrySoon),

        /** Including a kind of error that is not known. It may be over soon. */
        Unknown(Recovery.RetrySoon),
        InsecureConnection(Recovery.RetryRarely),
        CertificateUntrusted(Recovery.RetryRarely, CertificateProblem.UntrustedIssuer),
        CertificateWrongName(Recovery.RetryRarely, CertificateProblem.WrongName),
        CertificateExpired(Recovery.RetryRarely, CertificateProblem.Expired),
        CertificateNotYetValid(Recovery.RetryRarely, CertificateProblem.NotYetValid),

        /** Nothing is sent until the user approves the new certificate or chooses normal checking. */
        CertificateChanged(Recovery.WaitForUser, CertificateProblem.Changed),

        /** A connection that used to accept any certificate, whose certificate does not pass the normal check. */
        CertificateReviewRequired(Recovery.WaitForUser, CertificateProblem.ReviewRequired),
        NotSupported(Recovery.RetryRarely),
        UnreadableAnswer(Recovery.RetryRarely),

        /** The address leads elsewhere, and the app does not go there. */
        Redirected(Recovery.RetryRarely),

        /** Something, most likely a proxy or a firewall, forbids the request. No password would change that. */
        AccessDenied(Recovery.RetryRarely),

        /** The Pi-hole refused the password, or wants a code that the app cannot give. */
        SignInRefused(Recovery.WaitForUser),

        /** The saved password cannot be used, so nothing is sent until the user acts. */
        CredentialsUnavailable(Recovery.WaitForUser),

        /** Something, most likely a proxy, wants credentials that were not sent or not accepted. */
        AuthenticationRequired(Recovery.WaitForUser)
    }

    enum class Recovery {
        /** It can be over at any moment. */
        RetrySoon,

        /** It lasts until someone changes the server or the connection, which the app would not be told. */
        RetryRarely,

        /** Trying again would send credentials that were refused, and can lock the user out. */
        WaitForUser
    }
}

/** Implemented by errors for which a server answered. */
interface HttpFailure {
    val httpStatus: Int?

    /** How long the server asked to be left alone. */
    val retryAfter: Duration?
}

fun Throwable.toRefreshFailure(): RefreshFailure {
    val httpFailure = this as? HttpFailure
    val reason = when {
        this is SignInRefused -> RefreshFailure.Reason.SignInRefused
        this is CredentialsUnavailable && problem != CredentialProblem.TemporarilyUnavailable ->
            RefreshFailure.Reason.CredentialsUnavailable
        httpFailure?.httpStatus != null -> reasonForStatus(httpFailure.httpStatus)
        toCertificateProblem() != null -> checkNotNull(toCertificateProblem()).reason
        this is UnexpectedAnswer -> RefreshFailure.Reason.UnreadableAnswer
        this is PiHoleRequestException.Redirected -> RefreshFailure.Reason.Redirected
        // Reading and signing in ask for no item that could be gone, so it is the address that does not exist.
        this is NotFound -> RefreshFailure.Reason.NotSupported
        else -> reasonForConnectionProblem()
    }
    return RefreshFailure(reason, httpFailure?.retryAfter)
}

private val CertificateProblem.reason: RefreshFailure.Reason
    get() = RefreshFailure.Reason.entries.first { it.certificateProblem == this }

private fun reasonForStatus(status: Int?): RefreshFailure.Reason = when (status) {
    HTTP_UNAUTHORIZED, HTTP_PROXY_AUTHENTICATION -> RefreshFailure.Reason.AuthenticationRequired
    HTTP_FORBIDDEN -> RefreshFailure.Reason.AccessDenied
    HTTP_NOT_FOUND, HTTP_METHOD_NOT_ALLOWED, HTTP_GONE, HTTP_NOT_IMPLEMENTED -> RefreshFailure.Reason.NotSupported
    HTTP_REQUEST_TIMEOUT, HTTP_GATEWAY_TIMEOUT -> RefreshFailure.Reason.TimedOut
    HTTP_TOO_MANY_REQUESTS -> RefreshFailure.Reason.RateLimited
    in HTTP_SERVER_ERRORS -> RefreshFailure.Reason.ServerError
    else -> RefreshFailure.Reason.UnreadableAnswer
}

private fun Throwable.reasonForConnectionProblem(): RefreshFailure.Reason {
    val causes = generateSequence(this) { it.cause }.take(MAX_CAUSES).toList()
    return when {
        causes.any { it is UnknownHostException } -> RefreshFailure.Reason.NameNotFound
        causes.any { it is SocketTimeoutException } -> RefreshFailure.Reason.TimedOut
        causes.any { it is SSLException } -> RefreshFailure.Reason.InsecureConnection
        this is PiHoleRequestException.Unreachable -> RefreshFailure.Reason.Unreachable
        else -> RefreshFailure.Reason.Unknown
    }
}

private const val MAX_CAUSES = 10
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404
private const val HTTP_METHOD_NOT_ALLOWED = 405
private const val HTTP_PROXY_AUTHENTICATION = 407
private const val HTTP_REQUEST_TIMEOUT = 408
private const val HTTP_GONE = 410
private const val HTTP_TOO_MANY_REQUESTS = 429
private const val HTTP_NOT_IMPLEMENTED = 501
private const val HTTP_GATEWAY_TIMEOUT = 504
private val HTTP_SERVER_ERRORS = 500..599
