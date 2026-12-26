package eu.wedgess.piholecontrol.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.presentation.common.components.SectionTitle
import eu.wedgess.piholecontrol.presentation.compose.EmptyContent
import eu.wedgess.piholecontrol.presentation.compose.ErrorContent
import eu.wedgess.piholecontrol.presentation.filters.view.components.actions.FilterTopBarActions
import eu.wedgess.piholecontrol.presentation.logs.view.components.LogsListStickyHeader
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Controls that are only a picture need a name for a screen reader. */
@RunWith(RobolectricTestRunner::class)
class ControlNamesTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the live switch is one control with its words`() {
        var live: Boolean? = null
        compose.setContent {
            PiHoleControlTheme {
                LogsListStickyHeader(listSize = 3, liveLoggingEnabled = false, onLiveLoggingChange = { live = it })
            }
        }

        compose.onNodeWithText("Live Logging").assertIsOff().performClick()

        assertThat(live).isTrue()
    }

    @Test
    fun `the buttons above the rules have names`() {
        compose.setContent {
            PiHoleControlTheme {
                FilterTopBarActions({}, {}, false, emptyList(), emptyList(), {}, {})
            }
        }

        compose.onNodeWithContentDescription("Search rules").assertExists()
        compose.onNodeWithContentDescription("Choose what to search by").assertExists()
    }

    @Test
    fun `pictures beside words are not read out`() {
        compose.setContent {
            PiHoleControlTheme {
                Column {
                    EmptyContent(title = "No rules")
                    ErrorContent(title = "Not loaded")
                    SectionTitle(title = "Top clients", icon = Icons.Outlined.Info)
                }
            }
        }

        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)).assertCountEquals(0)
    }
}
