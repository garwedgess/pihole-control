package eu.wedgess.piholecontrol.presentation.connections.modify

import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.presentation.connections.modify.view.components.ModifyConnectionContent
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PasswordKeyboardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var view: View

    @Test
    fun `the password is typed on a keyboard that neither suggests nor learns it`() {
        composeRule.setContent {
            view = LocalView.current
            PiHoleControlTheme {
                ModifyConnectionContent(ModifyConnectionsContract.UiState.initial(), onEvent = {})
            }
        }

        composeRule.onNodeWithText("Password").performClick()
        composeRule.waitForIdle()
        val editor = EditorInfo()
        composeRule.runOnUiThread { checkNotNull(view.onCreateInputConnection(editor)) }

        assertThat(editor.inputType and InputType.TYPE_MASK_VARIATION)
            .isEqualTo(InputType.TYPE_TEXT_VARIATION_PASSWORD)
    }
}
