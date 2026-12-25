package eu.wedgess.piholecontrol.domain.usecases

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import org.junit.Test
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class RefreshTimingTest {

    private val unreachable = RefreshFailure(Reason.Unreachable)

    /** The largest value of [nextDouble] is just below one, so this is as far as jitter can go. */
    private class FixedRandom(private val value: Double) : Random() {
        override fun nextBits(bitCount: Int): Int = error("not used")
        override fun nextDouble(): Double = value
    }

    private fun timing(interval: Duration, random: Double = 0.0) = RefreshTiming(interval, FixedRandom(random))

    private fun waits(interval: Duration, random: Double = 0.0, failures: Int = 8) =
        (1..failures).map { timing(interval, random).waitAfterFailure(unreachable, it) }

    @Test
    fun `waits grow from the interval to a minute`() {
        assertThat(waits(5.seconds)).isEqualTo(listOf(5, 10, 20, 40, 60, 60, 60, 60).map { it.seconds })
        assertThat(waits(1.seconds)).isEqualTo(listOf(1, 2, 4, 8, 16, 32, 60, 60).map { it.seconds })
        assertThat(waits(60.seconds).distinct()).containsExactly(60.seconds)
    }

    @Test
    fun `jitter shortens a wait by a fifth at most, and never below the interval`() {
        assertThat(waits(5.seconds, random = 1.0))
            .isEqualTo(listOf(5, 8, 16, 32, 48, 48, 48, 48).map { it.seconds })
        assertThat(waits(60.seconds, random = 1.0).distinct()).containsExactly(60.seconds)
    }

    @Test
    fun `real jitter stays within its limits for every interval that can be chosen`() {
        for (interval in 1..60) {
            val timing = RefreshTiming(interval.seconds, Random(interval))
            for (failures in 1..100) {
                val wait = timing.waitAfterFailure(unreachable, failures)
                assertThat(wait).isAtLeast(interval.seconds)
                assertThat(wait).isAtMost(60.seconds)
            }
        }
    }

    @Test
    fun `a very long outage does not overflow`() {
        assertThat(timing(5.seconds).waitAfterFailure(unreachable, Int.MAX_VALUE)).isEqualTo(60.seconds)
    }

    @Test
    fun `the server can ask for a longer wait, within reason`() {
        fun waitWhenAskedFor(duration: Duration) =
            timing(5.seconds).waitAfterFailure(RefreshFailure(Reason.RateLimited, retryAfter = duration), 1)

        assertThat(waitWhenAskedFor(2.seconds)).isEqualTo(5.seconds)
        assertThat(waitWhenAskedFor(90.seconds)).isEqualTo(90.seconds)
        assertThat(waitWhenAskedFor(24.hours)).isEqualTo(10.minutes)
    }

    @Test
    fun `each reason has its pace`() {
        val waits = Reason.entries.associateWith { timing(5.seconds).waitAfterFailure(RefreshFailure(it), 1) }

        assertThat(waits.filterValues { it == Duration.INFINITE }.keys)
            .containsExactly(
                Reason.SignInRefused,
                Reason.AuthenticationRequired,
                Reason.CredentialsUnavailable,
                Reason.CertificateChanged,
                Reason.CertificateReviewRequired
            )
        assertThat(waits.filterValues { it == 60.seconds }.keys)
            .containsExactly(
                Reason.InsecureConnection,
                Reason.NotSupported,
                Reason.UnreadableAnswer,
                Reason.AccessDenied,
                Reason.Redirected,
                Reason.CertificateUntrusted,
                Reason.CertificateWrongName,
                Reason.CertificateExpired,
                Reason.CertificateNotYetValid
            )
        assertThat(waits.filterValues { it == 5.seconds }.keys).containsExactly(
            Reason.Unreachable,
            Reason.NameNotFound,
            Reason.TimedOut,
            Reason.ServerError,
            Reason.RateLimited,
            Reason.Unknown
        )
    }

    @Test
    fun `after a success the interval counts, unless the data is due earlier`() {
        val timing = timing(5.seconds)

        assertThat(timing.waitAfterSuccess(timeUntilDue = null)).isEqualTo(5.seconds)
        assertThat(timing.waitAfterSuccess(timeUntilDue = 5.minutes)).isEqualTo(5.seconds)
        assertThat(timing.waitAfterSuccess(timeUntilDue = 1_500.milliseconds)).isEqualTo(2_500.milliseconds)
        assertThat(timing.waitAfterSuccess(timeUntilDue = Duration.ZERO)).isEqualTo(1.seconds)
        assertThat(timing.waitAfterSuccess(timeUntilDue = (-10).seconds)).isEqualTo(1.seconds)
    }

    @Test
    fun `data is out of date after three intervals, but not before 30 seconds`() {
        val limits = mapOf(1 to 30, 5 to 30, 9 to 30, 10 to 30, 11 to 33, 30 to 90, 60 to 180)

        limits.forEach { (interval, limit) ->
            assertThat(timing(interval.seconds).staleAfter).isEqualTo(limit.seconds)
        }
    }
}
