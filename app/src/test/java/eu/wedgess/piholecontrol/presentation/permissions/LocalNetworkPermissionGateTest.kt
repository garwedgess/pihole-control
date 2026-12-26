package eu.wedgess.piholecontrol.presentation.permissions

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric has no Android version that asks for the permission, so the answer is given to the gate. */
@RunWith(RobolectricTestRunner::class)
class LocalNetworkPermissionGateTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `without the permission the app is held back, and can be opened without it`() {
        show(isGranted = false)
        compose.onNodeWithText("The app").assertDoesNotExist()

        compose.onNodeWithText(SKIP).performClick()

        compose.onNodeWithText("The app").assertExists()
    }

    @Test
    fun `with the permission nothing is asked`() {
        show(isGranted = true)

        compose.onNodeWithText("The app").assertExists()
        compose.onNodeWithText(SKIP).assertDoesNotExist()
    }

    private fun show(isGranted: Boolean) = compose.setContent {
        PiHoleControlTheme { LocalNetworkPermissionGate(canAccess = { isGranted }) { Text("The app") } }
    }

    private companion object {
        const val SKIP = "Not now"
    }
}
