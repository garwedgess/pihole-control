package eu.wedgess.piholecontrol.presentation.common.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SwipeToDeleteItemTest {

    @get:Rule
    val compose = createComposeRule()

    private var deletions = 0

    @Test
    fun `swiping an item towards its start deletes it once`() {
        show(LayoutDirection.Ltr)

        compose.onNodeWithTag(ITEM).performTouchInput { swipeLeft() }
        compose.waitForIdle()

        assertThat(deletions).isEqualTo(1)
    }

    @Test
    fun `in a right-to-left layout the start is on the right`() {
        show(LayoutDirection.Rtl)

        compose.onNodeWithTag(ITEM).performTouchInput { swipeRight() }
        compose.waitForIdle()

        assertThat(deletions).isEqualTo(1)
    }

    private fun show(direction: LayoutDirection) = compose.setContent {
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            SwipeToDeleteItem(onDelete = { deletions++ }) {
                Text("An item", Modifier.fillMaxWidth().testTag(ITEM))
            }
        }
    }

    private companion object {
        const val ITEM = "item"
    }
}
