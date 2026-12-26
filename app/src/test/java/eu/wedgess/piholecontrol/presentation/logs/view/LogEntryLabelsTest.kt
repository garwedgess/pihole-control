package eu.wedgess.piholecontrol.presentation.logs.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DnsQueryType
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryInfo
import eu.wedgess.piholecontrol.presentation.logs.model.LogsDialogType
import eu.wedgess.piholecontrol.presentation.logs.view.components.LogsListContent
import eu.wedgess.piholecontrol.presentation.logs.view.components.dialogs.LogsDialogs
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LogEntryLabelsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun entry(status: String?, type: String = "A", id: Int = 1) = LogEntryInfo(
        connection = ConnectionEntity.default,
        timestamp = 1,
        client = "192.0.2.1",
        domain = "example.com",
        time = "10:12:01",
        replyTime = 1.2,
        queryType = DnsQueryType(type),
        id = id,
        reportedStatus = status,
        dnssec = null,
        replyType = null,
        listId = null,
        edeCode = -1,
        edeText = null,
        cname = null
    )

    @Composable
    private fun Log(
        vararg entries: LogEntryInfo,
        unreadableEntries: Int = 0,
        dialog: LogsDialogType = LogsDialogType.None
    ) = PiHoleControlTheme {
        LogsListContent(entries.toList(), unreadableEntries, liveLoggingEnabled = false, onEvent = {})
        LogsDialogs(dialog, onEvent = {})
    }

    @Test
    fun `the list names a status that it does not know, also to a screen reader`() {
        composeRule.setContent { Log(entry("FUTURE", id = 1), entry(status = null, id = 2), entry("GRAVITY", id = 3)) }

        composeRule.onNodeWithText("Unknown (FUTURE)").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Unknown (FUTURE)", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Unknown").assertIsDisplayed()
        composeRule.onNodeWithText("Blocked (Gravity)").assertIsDisplayed()
    }

    @Test
    fun `the list says that entries are missing`() {
        composeRule.setContent { Log(entry("CACHE"), unreadableEntries = 2) }

        composeRule.onNodeWithText("The Pi-hole sent 2 entries that the app cannot read. They are missing here.")
            .assertIsDisplayed()
    }

    @Test
    fun `the details of an unknown status offer no rule`() {
        val unknown = entry("FUTURE", type = "TYPE257")
        composeRule.setContent { Log(dialog = LogsDialogType.ShowDetailsDialog(unknown)) }

        composeRule.onNodeWithText("CAA (TYPE257)").assertExists()
        composeRule.onNodeWithText("Unknown (FUTURE)").assertExists()
        composeRule.onNodeWithText("Add to Allow List").assertDoesNotExist()
        composeRule.onNodeWithText("Add to Block List").assertDoesNotExist()
    }

    @Test
    fun `the details of a blocked query offer to allow it`() {
        composeRule.setContent { Log(dialog = LogsDialogType.ShowDetailsDialog(entry("SPECIAL_DOMAIN"))) }

        composeRule.onNodeWithText("Blocked (Special Domain)").assertExists()
        composeRule.onNodeWithText("Add to Allow List").assertExists()
        composeRule.onNodeWithText("Add to Block List").assertDoesNotExist()
    }
}
