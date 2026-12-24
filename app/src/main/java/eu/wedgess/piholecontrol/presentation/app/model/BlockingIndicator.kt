package eu.wedgess.piholecontrol.presentation.app.model

import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Recovery
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

/** What may be said about blocking right now. It says on or off only when the Pi-hole confirmed that recently. */
sealed interface BlockingIndicator {

    /** @property timeLeft in whole seconds, or null when no end is known. */
    data class Confirmed(val isBlocking: Boolean, val timeLeft: Duration? = null) : BlockingIndicator

    data class Unconfirmed(val reason: Reason, val lastKnown: LastKnown? = null) : BlockingIndicator

    enum class Reason {
        /** There was no answer yet. */
        Checking,
        Unavailable,
        Unreadable,
        SignInNeeded,

        /** Nothing is sent until the user has looked at the certificate. */
        CertificateNeeded,

        /** Nothing failed, but the last answer is too old. */
        OutOfDate,

        /** It was to change by now. Whether it did is not known before the Pi-hole says so. */
        TimerEnded,

        /** The Pi-hole answered that it does not know. */
        NotReported
    }

    data class LastKnown(val isBlocking: Boolean, val hasTimerEnded: Boolean = false)
}

/** Depends on the time, so it has to be asked again as time passes. */
fun Refreshed<BlockingStatus>.toBlockingIndicator(): BlockingIndicator {
    val isBlocking = when (lastSuccess?.value?.status) {
        StatusEntity.ENABLED -> true
        StatusEntity.DISABLED -> false
        StatusEntity.FAILED, StatusEntity.UNKNOWN, null -> null
    }
    val timeLeft = lastSuccess?.run { value.timeLeft?.minus(freshness.age) }
    val hasTimerEnded = timeLeft != null && !timeLeft.isPositive()
    val lastKnown = isBlocking?.let { BlockingIndicator.LastKnown(it, hasTimerEnded) }
    val doubt = reasonForDoubt(hasTimerEnded)
    return when {
        doubt != null -> BlockingIndicator.Unconfirmed(doubt, lastKnown)
        isBlocking == null -> BlockingIndicator.Unconfirmed(BlockingIndicator.Reason.NotReported)
        else -> BlockingIndicator.Confirmed(isBlocking, timeLeft?.roundedUpToSeconds())
    }
}

private fun Refreshed<BlockingStatus>.reasonForDoubt(hasTimerEnded: Boolean): BlockingIndicator.Reason? =
    when (failure?.reason?.recovery) {
        Recovery.WaitForUser -> waitingFor(checkNotNull(failure).reason)
        Recovery.RetrySoon -> BlockingIndicator.Reason.Unavailable
        Recovery.RetryRarely -> BlockingIndicator.Reason.Unreadable
        null -> when {
            lastSuccess == null -> BlockingIndicator.Reason.Checking
            hasTimerEnded -> BlockingIndicator.Reason.TimerEnded
            lastSuccess.freshness.isStale -> BlockingIndicator.Reason.OutOfDate
            else -> null
        }
    }

private fun waitingFor(reason: RefreshFailure.Reason): BlockingIndicator.Reason = when (reason) {
    RefreshFailure.Reason.CertificateChanged, RefreshFailure.Reason.CertificateReviewRequired ->
        BlockingIndicator.Reason.CertificateNeeded
    else -> BlockingIndicator.Reason.SignInNeeded
}

private fun Duration.roundedUpToSeconds(): Duration = kotlin.math.ceil(toDouble(DurationUnit.SECONDS)).seconds
