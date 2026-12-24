package eu.wedgess.piholecontrol.presentation.app.model

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.model.SuccessfulRefresh
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator.Confirmed
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator.LastKnown
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator.Reason
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator.Unconfirmed
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** PHC-008. */
class BlockingIndicatorTest {

    private val clock = TestTimeSource()

    private fun answer(status: StatusEntity, timeLeft: Duration? = null, failure: RefreshFailure.Reason? = null) =
        Refreshed(
            connection = ConnectionEntity.default,
            lastSuccess = SuccessfulRefresh(
                BlockingStatus(status, timeLeft),
                DataFreshness(clock.markNow(), staleAfter = 30.seconds)
            ),
            failure = failure?.let { RefreshFailure(it) }
        )

    @Test
    fun `a current answer is shown as it is`() {
        assertThat(answer(StatusEntity.ENABLED).toBlockingIndicator()).isEqualTo(Confirmed(isBlocking = true))
        assertThat(answer(StatusEntity.DISABLED).toBlockingIndicator()).isEqualTo(Confirmed(isBlocking = false))
    }

    @Test
    fun `before the first answer nothing is claimed`() {
        assertThat(Refreshed<BlockingStatus>(ConnectionEntity.default).toBlockingIndicator())
            .isEqualTo(Unconfirmed(Reason.Checking))
    }

    @Test
    fun `a Pi-hole that does not know is not one that is off`() {
        listOf(StatusEntity.UNKNOWN, StatusEntity.FAILED).forEach {
            assertThat(answer(it).toBlockingIndicator()).isEqualTo(Unconfirmed(Reason.NotReported))
        }
    }

    @Test
    fun `whatever was known, a failure never confirms on or off`() {
        for (failure in RefreshFailure.Reason.entries) {
            val neverRead = Refreshed<BlockingStatus>(ConnectionEntity.default, failure = RefreshFailure(failure))
            val readBefore = StatusEntity.entries.map { answer(it, failure = failure) }

            (readBefore + neverRead).forEach {
                assertThat(it.toBlockingIndicator()).isInstanceOf(Unconfirmed::class.java)
            }
        }
    }

    @Test
    fun `a failure keeps the last known status, and says what kind it is`() {
        val reasons = mapOf(
            RefreshFailure.Reason.Unreachable to Reason.Unavailable,
            RefreshFailure.Reason.ServerError to Reason.Unavailable,
            RefreshFailure.Reason.UnreadableAnswer to Reason.Unreadable,
            RefreshFailure.Reason.InsecureConnection to Reason.Unreadable,
            RefreshFailure.Reason.AccessDenied to Reason.Unreadable,
            RefreshFailure.Reason.SignInRefused to Reason.SignInNeeded,
            RefreshFailure.Reason.AuthenticationRequired to Reason.SignInNeeded,
            RefreshFailure.Reason.CertificateChanged to Reason.CertificateNeeded,
            RefreshFailure.Reason.CertificateReviewRequired to Reason.CertificateNeeded
        )

        reasons.forEach { (failure, reason) ->
            assertThat(answer(StatusEntity.ENABLED, failure = failure).toBlockingIndicator())
                .isEqualTo(Unconfirmed(reason, LastKnown(isBlocking = true)))
            assertThat(answer(StatusEntity.DISABLED, failure = failure).toBlockingIndicator())
                .isEqualTo(Unconfirmed(reason, LastKnown(isBlocking = false)))
        }
    }

    @Test
    fun `an answer that gets old is not current any more, without another request`() {
        for (status in listOf(StatusEntity.ENABLED, StatusEntity.DISABLED)) {
            val answer = answer(status)

            clock += 30.seconds - 1.milliseconds
            assertThat(answer.toBlockingIndicator()).isInstanceOf(Confirmed::class.java)
            clock += 1.milliseconds
            assertThat(answer.toBlockingIndicator())
                .isEqualTo(Unconfirmed(Reason.OutOfDate, LastKnown(isBlocking = status == StatusEntity.ENABLED)))
        }
    }

    @Test
    fun `the time left counts down from the answer`() {
        val answer = answer(StatusEntity.DISABLED, timeLeft = 20.5.seconds)

        assertThat(answer.toBlockingIndicator()).isEqualTo(Confirmed(isBlocking = false, timeLeft = 21.seconds))
        clock += 10.seconds
        assertThat(answer.toBlockingIndicator()).isEqualTo(Confirmed(isBlocking = false, timeLeft = 11.seconds))
        clock += 10.4.seconds
        assertThat(answer.toBlockingIndicator()).isEqualTo(Confirmed(isBlocking = false, timeLeft = 1.seconds))
    }

    @Test
    fun `the end of a timer does not prove that blocking changed`() {
        val lastKnown = LastKnown(isBlocking = false, hasTimerEnded = true)

        val reached = answer(StatusEntity.DISABLED, timeLeft = 10.seconds)
        val unreachable = answer(
            StatusEntity.DISABLED,
            timeLeft = 10.seconds,
            failure = RefreshFailure.Reason.Unreachable
        )
        clock += 10.seconds

        assertThat(reached.toBlockingIndicator()).isEqualTo(Unconfirmed(Reason.TimerEnded, lastKnown))
        assertThat(unreachable.toBlockingIndicator()).isEqualTo(Unconfirmed(Reason.Unavailable, lastKnown))
        clock += 24.hours
        assertThat(reached.toBlockingIndicator()).isEqualTo(Unconfirmed(Reason.TimerEnded, lastKnown))
    }

    @Test
    fun `a countdown that cannot be checked any more is not shown as current`() {
        val answer = answer(StatusEntity.DISABLED, timeLeft = 5.minutes)

        clock += 30.seconds

        assertThat(answer.toBlockingIndicator())
            .isEqualTo(Unconfirmed(Reason.OutOfDate, LastKnown(isBlocking = false)))
    }
}
