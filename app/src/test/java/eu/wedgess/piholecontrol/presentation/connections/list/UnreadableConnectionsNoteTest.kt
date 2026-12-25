package eu.wedgess.piholecontrol.presentation.connections.list

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.presentation.connections.list.view.components.UnreadableConnectionsNote
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Removing damaged connections deletes their passwords, so it is asked about first. */
@RunWith(RobolectricTestRunner::class)
class UnreadableConnectionsNoteTest {

    @get:Rule
    val compose = createComposeRule()

    private var removals = 0

    @Test
    fun `nothing is removed until the question is answered with yes`() {
        compose.setContent {
            PiHoleControlTheme { UnreadableConnectionsNote(count = 1, onRemove = { removals++ }) }
        }
        compose.onNodeWithText("1 saved connection is damaged and cannot be read.").assertExists()

        compose.onNodeWithText("Remove damaged connections").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertThat(removals).isEqualTo(0)

        compose.onNodeWithText("Remove damaged connections").performClick()
        compose.onNodeWithText("Remove").performClick()
        assertThat(removals).isEqualTo(1)
    }
}
