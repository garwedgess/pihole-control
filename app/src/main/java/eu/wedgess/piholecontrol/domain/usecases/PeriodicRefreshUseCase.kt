package eu.wedgess.piholecontrol.domain.usecases

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Recovery
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.SuccessfulRefresh
import eu.wedgess.piholecontrol.domain.model.toRefreshFailure
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.domain.usecases.app.ObserveNetworkConnectivityUseCase
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Reads data of the selected Pi-hole again and again, for as long as someone collects the result.
 *
 * There is one loop: read, tell, wait. Everything else only ends the wait early, so two reads never overlap. A failure
 * never ends the loop. It makes the wait longer, or stops it until the user acts when the sign-in was refused.
 *
 * One instance serves one screen. It keeps what it last read while nobody collects, so that a screen that comes back
 * can show it with its real age.
 */
class PeriodicRefreshUseCase<T> @Inject constructor(
    private val observeActiveUser: ObserveActiveUserUseCase,
    private val observeNetworkConnectivityUseCase: ObserveNetworkConnectivityUseCase,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val signals: RefreshSignals,
    private val clock: RefreshClock
) {
    private var latest: Refreshed<T>? = null
    private var latestQuestion: Any? = null

    /** These count events, so that one that arrives during a read is seen after it. */
    private val refreshRequests = MutableStateFlow(0)
    private val networkRestorations = MutableStateFlow(0)
    private var handledRefreshRequests = 0
    private var handledUserRetries = 0

    private var signInMayBeRepeated = false

    /**
     * Starts with an empty value as soon as another Pi-hole is selected, or the connection is edited to be another one:
     * what came before is about the previous Pi-hole then, and must not be shown or used any more.
     *
     * @param question what exactly is asked, when that can change. The answer to another question is not kept as the
     * last known data of this one. It stays until there is an answer, because the caller may show it until then.
     * @param timeUntilDue when data has to be read before the interval is over, for example because a timer ends.
     */
    operator fun invoke(
        interval: Flow<Duration> = configuredInterval(),
        question: Any? = null,
        timeUntilDue: (T) -> Duration? = { null },
        readData: suspend (ConnectionEntity) -> Result<T>
    ): Flow<Refreshed<T>> = channelFlow {
        launch { countNetworkRestorations() }
        combine(observeActiveUser(), interval.distinctUntilChanged()) { connection, currentInterval ->
            connection.getOrNull() to clock.timingFor(currentInterval)
        }.collectLatest { (connection, timing) ->
            startWith(connection, question, timing)
            if (connection != null) refreshRepeatedly(connection, timing, timeUntilDue, readData)
        }
    }

    /** The interval that the user chose in Settings. */
    fun configuredInterval(): Flow<Duration> = settingsRepository.getRefreshInterval().map { it.milliseconds }

    /** Reads now, because something may have changed. */
    fun refresh() = refreshRequests.update { it + 1 }

    /**
     * Reads now, because the user asked for it. That also allows one more try after a refused sign-in. Other data that
     * waits after a failure is read again too, but this loop must not count its own retry twice.
     */
    fun retry() {
        signInMayBeRepeated = true
        handledUserRetries = signals.userRetries.value + 1
        signals.addUserRetry()
        refresh()
    }

    private suspend fun SendChannel<Refreshed<T>>.startWith(
        connection: ConnectionEntity?,
        question: Any?,
        timing: RefreshTiming
    ) {
        val previous = latest
        val isSamePiHole = connection != null && previous?.connection?.hasSameAccessAs(connection) == true
        val isSameQuestion = latestQuestion == question
        latestQuestion = question
        val start = if (previous != null && isSamePiHole && isSameQuestion) {
            previous.copy(
                connection = connection,
                lastSuccess = previous.lastSuccess?.withStaleAfter(timing.staleAfter),
                isRetrying = false
            )
        } else {
            Refreshed(connection)
        }
        latest = start
        if (isSameQuestion || !isSamePiHole) send(start)
    }

    private suspend fun SendChannel<Refreshed<T>>.refreshRepeatedly(
        connection: ConnectionEntity,
        timing: RefreshTiming,
        timeUntilDue: (T) -> Duration?,
        readData: suspend (ConnectionEntity) -> Result<T>
    ) {
        var failuresInARow = 0
        while (true) {
            handledRefreshRequests = refreshRequests.value
            handledUserRetries = signals.userRetries.value
            if (signInMayBeRepeated) {
                signInMayBeRepeated = false
                authRepository.allowSignInAgain(connection.id)
                tell(connection) { copy(isRetrying = true) }
            }
            val events = EventsSeen(
                networkRestorations = networkRestorations.value,
                recoveries = signals.recoveries.value,
                signInPermissions = authRepository.signInPermissions(connection.id).first()
            )

            val answer = readData(connection)

            val failure = answer.exceptionOrNull()?.toRefreshFailure()
            val success = answer.getOrNull()?.let {
                SuccessfulRefresh(it, clock.freshNow(timing.staleAfter))
            }
            tell(connection) { Refreshed(connection, success ?: lastSuccess, failure) }
            if (failure == null) {
                if (failuresInARow > 0) signals.addRecovery()
                failuresInARow = 0
                val wait = timing.waitAfterSuccess(success?.value?.let(timeUntilDue))
                val eventsAfterRead = events.copy(networkRestorations = networkRestorations.value)
                awaitReasonToRefresh(connection, wait, failure = null, eventsAfterRead)
            } else {
                failuresInARow++
                awaitReasonToRefresh(connection, timing.waitAfterFailure(failure, failuresInARow), failure, events)
            }
        }
    }

    private suspend fun SendChannel<Refreshed<T>>.tell(
        connection: ConnectionEntity,
        change: Refreshed<T>.() -> Refreshed<T>
    ) {
        val news = (latest ?: Refreshed(connection)).change()
        latest = news
        send(news)
    }

    private suspend fun awaitReasonToRefresh(
        connection: ConnectionEntity,
        wait: Duration,
        failure: RefreshFailure?,
        seen: EventsSeen
    ) {
        val request = refreshRequests.map { it != handledRefreshRequests }
        val userRetry = signals.userRetries.map { it != handledUserRetries }
        val networkRestored = networkRestorations.map { it != seen.networkRestorations }
        val signInPermitted by lazy {
            authRepository.signInPermissions(connection.id).map { it != seen.signInPermissions }
        }
        val otherReasons = when {
            // The network is not the problem, and doing the same again would not help.
            failure?.reason in endedByRetryOnly -> listOf(signInPermitted)

            // In another network another device can have the same address, and that one wanted the sign-in.
            failure?.reason?.recovery == Recovery.WaitForUser -> listOf(signInPermitted, networkRestored)

            // The server asked to be left alone. Only the user may ignore that.
            failure?.retryAfter != null -> listOf(userRetry)

            else -> listOfNotNull(
                networkRestored,
                userRetry.takeIf { failure != null },
                signals.recoveries.map { it != seen.recoveries }.takeIf { failure != null }
            )
        }
        withTimeoutOrNull(wait) { (otherReasons + request).merge().first { hasHappened -> hasHappened } }
    }

    /**
     * Counts how often the phone got a network back. Losing it is not used: a Pi-hole at home can be reachable when
     * Android sees no usable network, and unreachable when it does. Several callbacks within a second count once.
     */
    @OptIn(FlowPreview::class)
    private suspend fun countNetworkRestorations() = observeNetworkConnectivityUseCase()
        .distinctUntilChanged()
        .drop(1)
        .debounce(NETWORK_SETTLING_TIME)
        .collect { state -> if (state == NetworkConnectionState.Available) networkRestorations.update { it + 1 } }

    private fun SuccessfulRefresh<T>.withStaleAfter(staleAfter: Duration) =
        copy(freshness = freshness.copy(staleAfter = staleAfter))

    private data class EventsSeen(val networkRestorations: Int, val recoveries: Int, val signInPermissions: Int)

    private companion object {
        val endedByRetryOnly = setOf(
            RefreshFailure.Reason.SignInRefused,
            RefreshFailure.Reason.CredentialsUnavailable,
            RefreshFailure.Reason.CertificateChanged,
            RefreshFailure.Reason.CertificateReviewRequired
        )
        val NETWORK_SETTLING_TIME = 1.seconds
    }
}
