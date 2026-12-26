package eu.wedgess.piholecontrol.presentation.diagnosis

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.diagnosis.model.DiagnosisDialogType
import eu.wedgess.piholecontrol.presentation.diagnosis.model.DiagnosisMessageInfo
import eu.wedgess.piholecontrol.presentation.diagnosis.model.DiagnosisSeverity
import eu.wedgess.piholecontrol.presentation.diagnosis.view.DiagnosisScreen
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** PHC-029. Every diagnosis dialog names the Pi-hole whose message it dismisses. */
@RunWith(AndroidJUnit4::class)
class DiagnosisDialogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val message = DiagnosisMessageInfo(
        connection = ConnectionEntity.default.copy(name = "Living room"),
        id = 1,
        timestamp = 1,
        type = "LOAD",
        severity = DiagnosisSeverity.Warning,
        plain = "High load",
        url = null
    )
    private val events = mutableListOf<DiagnosisContract.Event>()
    private val uiState = MutableStateFlow(
        DiagnosisContract.UiState.initial().copy(messagesResult = UIResult.Loaded(listOf(message)))
    )

    @Before
    fun showScreen() = composeRule.setContent {
        val state by uiState.collectAsState()
        PiHoleControlTheme { DiagnosisScreen(state, events::add) }
    }

    @Test
    fun `the details and the confirmation name the Pi-hole`() {
        show(DiagnosisDialogType.ShowMessageDetails(message))
        composeRule.onNodeWithText("Living room").assertIsDisplayed()
        composeRule.onNode(hasText("Dismiss") and hasAnyAncestor(isDialog())).performClick()
        assertThat(events).containsExactly(DiagnosisContract.Event.OnDismissDiagnosisMessageClick(message))

        show(DiagnosisDialogType.ConfirmDismissMessage(message))
        composeRule.onNodeWithText("Dismiss the LOAD diagnosis message on Living room?").assertIsDisplayed()
    }

    @Test
    fun `dismissing several messages names their number and their Pi-hole`() {
        show(DiagnosisDialogType.ConfirmDismissSelectedMessages(setOf(message, message.copy(id = 2))))

        composeRule.onNodeWithText("Dismiss the 2 selected diagnosis messages on Living room?").assertIsDisplayed()
    }

    private fun show(dialog: DiagnosisDialogType) {
        uiState.value = uiState.value.copy(dialogType = dialog)
        composeRule.waitForIdle()
    }
}
