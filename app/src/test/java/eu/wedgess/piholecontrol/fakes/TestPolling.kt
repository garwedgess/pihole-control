package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.SuccessfulRefresh
import eu.wedgess.piholecontrol.domain.model.toRefreshFailure
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import eu.wedgess.piholecontrol.domain.usecases.RefreshClock
import eu.wedgess.piholecontrol.domain.usecases.UserRetries
import eu.wedgess.piholecontrol.domain.usecases.app.ObserveNetworkConnectivityUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/** Makes real polling loops that run in virtual time, and holds everything that they react to. */
@OptIn(ExperimentalCoroutinesApi::class)
class TestPolling(
    private val scheduler: TestCoroutineScheduler,
    connection: ConnectionEntity = ConnectionEntity.default
) {
    val selected = MutableStateFlow(Result.success(connection))
    val network = MutableStateFlow<NetworkConnectionState>(NetworkConnectionState.Available)
    val intervalMillis = MutableStateFlow(5_000L)
    val signInPermissions = MutableStateFlow(0)
    private val userRetries = UserRetries()

    val observeActiveUser = mockk<ObserveActiveUserUseCase> { every { this@mockk() } returns selected }
    val observeNetworkConnectivity = mockk<ObserveNetworkConnectivityUseCase> {
        every { this@mockk() } returns network
    }
    private val settingsRepository = mockk<SettingsRepository> { every { getRefreshInterval() } returns intervalMillis }
    private val authRepository = mockk<AuthRepository> {
        every { signInPermissions(any()) } returns signInPermissions
        every { allowSignInAgain(any()) } answers { signInPermissions.value++ }
    }

    /** Without jitter, so that waits are exact. */
    fun <T> loop() = PeriodicRefreshUseCase<T>(
        observeActiveUser,
        observeNetworkConnectivity,
        settingsRepository,
        authRepository,
        userRetries,
        RefreshClock(scheduler.timeSource, NoJitter)
    )

    private object NoJitter : Random() {
        override fun nextBits(bitCount: Int): Int = 0
    }
}

/** Data that was read [age] ago. */
fun <T> refreshed(
    value: T,
    connection: ConnectionEntity = ConnectionEntity.default,
    age: Duration = Duration.ZERO,
    staleAfter: Duration = 30.minutes
) = Refreshed(
    connection = connection,
    lastSuccess = SuccessfulRefresh(value, DataFreshness(TimeSource.Monotonic.markNow() - age, staleAfter))
)

/** What there is after an attempt that failed, for data that was never read. */
fun notRefreshed(
    error: Throwable = Exception(),
    connection: ConnectionEntity = ConnectionEntity.default
): Refreshed<Nothing> = Refreshed(connection, failure = error.toRefreshFailure())
