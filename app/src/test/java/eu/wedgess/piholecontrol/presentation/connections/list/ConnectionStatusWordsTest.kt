package eu.wedgess.piholecontrol.presentation.connections.list

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.settings.view.components.ConnectionInfoContent
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Which connection is used says nothing about whether it can be reached, so the words must not claim that. */
@RunWith(RobolectricTestRunner::class)
class ConnectionStatusWordsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the selected connection is active`() {
        show(ConnectionEntity.default.copy(isActive = true))

        compose.onNodeWithText("Active").assertExists()
        compose.onNodeWithText("Connected").assertDoesNotExist()
    }

    @Test
    fun `another one is not active, which is not the same as disconnected`() {
        show(ConnectionEntity.default.copy(isActive = false))

        compose.onNodeWithText("Not active").assertExists()
        compose.onNodeWithText("Disconnected").assertDoesNotExist()
    }

    private fun show(connection: ConnectionEntity) = compose.setContent {
        PiHoleControlTheme { ConnectionInfoContent(connection, {}, {}, {}) }
    }
}
