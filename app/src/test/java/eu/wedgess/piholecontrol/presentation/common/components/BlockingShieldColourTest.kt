package eu.wedgess.piholecontrol.presentation.common.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.presentation.theme.adBlockingDisabled
import eu.wedgess.piholecontrol.presentation.theme.adBlockingEnabled
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BlockingShieldColourTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `green and red are only for a confirmed status, and each has its own shape`() {
        val on = BlockingIndicator.Confirmed(isBlocking = true)
        val off = BlockingIndicator.Confirmed(isBlocking = false)
        val lastKnown = listOf(null, BlockingIndicator.LastKnown(true), BlockingIndicator.LastKnown(false))
        val unconfirmed = BlockingIndicator.Reason.entries.flatMap { reason ->
            lastKnown.map { BlockingIndicator.Unconfirmed(reason, it) }
        }
        val tints = mutableMapOf<BlockingIndicator, Color>()
        var enabled = Color.Unspecified
        var disabled = Color.Unspecified
        var neutral = Color.Unspecified

        composeRule.setContent {
            PiHoleControlTheme {
                enabled = MaterialTheme.colorScheme.adBlockingEnabled
                disabled = MaterialTheme.colorScheme.adBlockingDisabled
                neutral = MaterialTheme.colorScheme.onSurfaceVariant
                (unconfirmed + on + off).forEach { tints[it] = it.tint() }
            }
        }
        composeRule.waitForIdle()

        assertThat(setOf(enabled, disabled, neutral)).hasSize(3)
        assertThat(tints[on]).isEqualTo(enabled)
        assertThat(tints[off]).isEqualTo(disabled)
        assertThat(on.icon).isNotEqualTo(off.icon)
        unconfirmed.forEach {
            assertThat(tints[it]).isEqualTo(neutral)
            assertThat(it.icon).isNoneOf(on.icon, off.icon)
        }
    }
}
