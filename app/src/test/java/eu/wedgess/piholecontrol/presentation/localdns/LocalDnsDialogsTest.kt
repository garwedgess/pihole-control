package eu.wedgess.piholecontrol.presentation.localdns

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsDialogType
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsRecordInfo
import eu.wedgess.piholecontrol.presentation.localdns.view.LocalDnsScreen
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PHC-029. The Local DNS dialogs name the Pi-hole they change. The form is not among them: a labelled text field in a
 * dialog never settles in this test environment. LocalDnsRecordFormTest checks when it can be confirmed.
 */
@RunWith(AndroidJUnit4::class)
class LocalDnsDialogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val connection = ConnectionEntity.default.copy(name = "Living room")
    private val record = LocalDnsRecordInfo(connection, "10.0.0.1", "nas.home", "10.0.0.1 nas.home")
    private val events = mutableListOf<LocalDnsContract.Event>()
    private val uiState = MutableStateFlow(
        LocalDnsContract.UiState.initial().copy(recordsResult = UIResult.Empty(ResultType.Empty.WithTitle(NOTHING)))
    )

    @Before
    fun showScreen() = composeRule.setContent {
        val state by uiState.collectAsState()
        PiHoleControlTheme { LocalDnsScreen(state, events::add) }
    }

    @Test
    fun `the details and the deletion name the Pi-hole`() {
        show(LocalDnsDialogType.ShowLocalDnsRecordInfo(record))
        composeRule.onNodeWithText("Living room").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        assertThat(events).containsExactly(LocalDnsContract.Event.OnDeleteLocalDnsRecordClick(record))

        show(LocalDnsDialogType.ConfirmDeleteLocalDnsRecord(record))
        composeRule.onNodeWithText("Delete nas.home from Living room? This cannot be undone.").assertIsDisplayed()
    }

    @Test
    fun `deleting several records names their number and their Pi-hole`() {
        show(LocalDnsDialogType.ConfirmDeleteSelectedLocalDnsRecords(setOf(record, record.copy(rawValue = "other"))))

        composeRule.onNodeWithText("Delete the 2 selected local DNS records from Living room? This cannot be undone.")
            .assertIsDisplayed()
    }

    private fun show(dialog: LocalDnsDialogType) {
        uiState.value = uiState.value.copy(dialogType = dialog)
        composeRule.waitForIdle()
    }

    private companion object {
        val NOTHING = UiText.DynamicString("Nothing")
    }
}
