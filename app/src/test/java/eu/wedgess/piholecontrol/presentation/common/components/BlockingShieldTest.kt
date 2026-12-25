package eu.wedgess.piholecontrol.presentation.common.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.model.SuccessfulRefresh
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** PHC-008. What is written under the name of the Pi-hole and what a screen reader says about the shield. */
@RunWith(AndroidJUnit4::class)
class BlockingShieldTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val clock = TestTimeSource()
    private val connection = ConnectionEntity.default.copy(name = "Home", host = "home.example")
    private var blocking: Refreshed<BlockingStatus> by mutableStateOf(Refreshed(connection))
    private var clicks = 0

    @Before
    fun setUp() {
        composeRule.setContent {
            PiHoleControlTheme {
                CurrentConnectionStatus(
                    modifier = Modifier,
                    currentConnection = connection,
                    blocking = blocking,
                    connections = listOf(connection),
                    onConnectionClick = {},
                    onStatusClick = { clicks++ }
                )
            }
        }
    }

    private fun answer(status: StatusEntity, timeLeft: Duration? = null) {
        blocking = Refreshed(
            connection,
            SuccessfulRefresh(BlockingStatus(status, timeLeft), DataFreshness(clock.markNow(), staleAfter = 30.seconds))
        )
        composeRule.waitForIdle()
    }

    private fun fail(reason: Reason) {
        blocking = blocking.copy(failure = RefreshFailure(reason))
        composeRule.waitForIdle()
    }

    private fun pass(duration: Duration) {
        clock += duration
        composeRule.mainClock.advanceTimeBy(1_100)
        composeRule.waitForIdle()
    }

    private fun assertShown(text: String, description: String = text) {
        composeRule.onNodeWithText(text).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(description).assertIsDisplayed()
    }

    @Test
    fun `nothing is claimed before the first answer`() {
        assertShown("Checking status…")
    }

    @Test
    fun `on shows the address, off is written out`() {
        answer(StatusEntity.ENABLED)
        assertShown("home.example", description = "Blocking enabled")

        answer(StatusEntity.DISABLED)
        assertShown("Blocking disabled")
    }

    @Test
    fun `an unreachable Pi-hole is unavailable, and what was known is named as such`() {
        answer(StatusEntity.ENABLED)
        fail(Reason.Unreachable)
        assertShown(
            "Pi-hole unavailable · was on",
            description = "Pi-hole unavailable. Last known status: blocking enabled."
        )

        answer(StatusEntity.DISABLED)
        fail(Reason.Unreachable)
        assertShown(
            "Pi-hole unavailable · was off",
            description = "Pi-hole unavailable. Last known status: blocking disabled."
        )
        composeRule.onNodeWithText("Blocking disabled").assertDoesNotExist()
    }

    @Test
    fun `a Pi-hole that was never reached has no last known status`() {
        fail(Reason.Unreachable)

        assertShown("Pi-hole unavailable")
    }

    @Test
    fun `each reason has its own words`() {
        fail(Reason.SignInRefused)
        assertShown("Sign-in needed")
        fail(Reason.UnreadableAnswer)
        assertShown("Status could not be read")
        answer(StatusEntity.UNKNOWN)
        assertShown("Status unknown")
    }

    @Test
    fun `an old answer is not shown as current, without anything arriving`() {
        answer(StatusEntity.ENABLED)
        pass(29.seconds)
        assertShown("home.example", description = "Blocking enabled")

        pass(1.seconds)

        assertShown(
            "Status not up to date · was on",
            description = "Status not up to date. Last known status: blocking enabled."
        )
    }

    @Test
    fun `the time left counts down, and its end is not called enabled`() {
        answer(StatusEntity.DISABLED, timeLeft = 20.seconds)
        composeRule.onNodeWithText("Blocking disabled · 00:20 left").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Blocking disabled until", substring = true).assertExists()

        pass(5.seconds)
        composeRule.onNodeWithText("Blocking disabled · 00:15 left").assertIsDisplayed()

        pass(15.seconds)
        assertShown(
            "Timer ended, checking… · was off",
            description = "Timer ended, checking… Last known status: blocking disabled, " +
                "until a time that has passed."
        )
    }

    @Test
    fun `a timer that ends while the Pi-hole is unreachable leaves the status open`() {
        answer(StatusEntity.DISABLED, timeLeft = 10.seconds)
        fail(Reason.TimedOut)

        pass(5.minutes)

        assertShown(
            "Pi-hole unavailable · was off",
            description = "Pi-hole unavailable. Last known status: blocking disabled, until a time that has passed."
        )
    }

    @Test
    fun `recovery is shown at once`() {
        fail(Reason.Unreachable)

        answer(StatusEntity.ENABLED)

        assertShown("home.example", description = "Blocking enabled")
    }

    @Test
    fun `the shield can be tapped in every state`() {
        answer(StatusEntity.ENABLED)
        composeRule.onNodeWithContentDescription("Blocking enabled").performClick()
        fail(Reason.Unreachable)
        composeRule.onNodeWithContentDescription("Pi-hole unavailable", substring = true).performClick()

        assertThat(clicks).isEqualTo(2)
    }
}
