package eu.wedgess.piholecontrol.presentation.app.view.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.presentation.navigation.Screens
import eu.wedgess.piholecontrol.presentation.navigation.bottom.BottomNavigationBar
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** PHC-011. The bottom navigation stays where it is, whatever the content does. */
@RunWith(AndroidJUnit4::class)
class AppScaffoldTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var rowCount by mutableIntStateOf(0)
    private var currentScreen: Screens by mutableStateOf(Screens.Dashboard)
    private var isMainScreen by mutableStateOf(true)

    @Test
    fun `short content cannot push the navigation away`() {
        showScreen(rows = 2)

        repeat(3) { swipeContentUp() }
        assertNavigationInPlace()
        repeat(3) { swipeContentDown() }

        assertNavigationInPlace()
    }

    @Test
    fun `content that is slightly too long keeps the navigation and can be read to the end`() {
        showScreen(rows = 15)

        repeat(3) { swipeContentUp() }

        assertNavigationInPlace()
        assertRowIsAboveNavigation(row = 15)
    }

    @Test
    fun `long content scrolls to its end behind nothing, in both directions and past the edges`() {
        showScreen(rows = 60)

        repeat(12) { swipeContentUp() }
        assertNavigationInPlace()
        assertRowIsAboveNavigation(row = 60)

        repeat(14) { swipeContentDown() }
        assertNavigationInPlace()
        composeRule.onNodeWithText("Row 1").assertIsDisplayed()
    }

    @Test
    fun `the navigation stays when content shrinks, empties or grows after scrolling`() {
        showScreen(rows = 60)
        repeat(5) { swipeContentUp() }

        listOf(3, 0, 60).forEach { rows ->
            rowCount = rows
            composeRule.waitForIdle()
            assertNavigationInPlace()
        }
    }

    @Test
    fun `scrolling one screen does not affect the next`() {
        showScreen(rows = 60)
        repeat(5) { swipeContentUp() }

        composeRule.onNode(hasText("Tools") and hasClickAction()).performClick()
        rowCount = 2

        assertNavigationInPlace()
        composeRule.onNode(hasText("Tools") and hasClickAction()).assertIsSelected()
    }

    @Test
    fun `the navigation is back after a screen below a main screen`() {
        showScreen(rows = 60)
        repeat(5) { swipeContentUp() }

        isMainScreen = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tools").assertDoesNotExist()
        isMainScreen = true

        assertNavigationInPlace()
    }

    @Test
    fun `the navigation is in place after the screen is recreated`() {
        val restorationTester = StateRestorationTester(composeRule)
        rowCount = 60
        restorationTester.setContent { Content() }
        repeat(5) { swipeContentUp() }

        restorationTester.emulateSavedInstanceStateRestore()

        assertNavigationInPlace()
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `the navigation stays in landscape`() {
        showScreen(rows = 15)

        repeat(6) { swipeContentUp() }

        assertNavigationInPlace()
        assertRowIsAboveNavigation(row = 15)
    }

    private fun showScreen(rows: Int) {
        rowCount = rows
        composeRule.setContent { Content() }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Content() {
        PiHoleControlTheme {
            Column(Modifier.testTag(ROOT)) {
                AppScaffold(
                    bottomBarVisible = isMainScreen,
                    bottomBar = {
                        BottomNavigationBar(
                            selectedItemRoute = currentScreen::class.qualifiedName,
                            onNavigateTo = { currentScreen = it }
                        )
                    },
                    topBar = { Text("Top bar") },
                    snackbarHost = {}
                ) {
                    LazyColumn(Modifier.fillMaxSize().testTag(CONTENT)) {
                        items(List(rowCount) { it + 1 }) { ListItem(headlineContent = { Text("Row $it") }) }
                    }
                }
            }
        }
    }

    private fun swipeContentUp() {
        composeRule.onNodeWithTag(CONTENT).performTouchInput { swipeUp() }
        composeRule.waitForIdle()
    }

    private fun swipeContentDown() {
        composeRule.onNodeWithTag(CONTENT).performTouchInput { swipeDown() }
        composeRule.waitForIdle()
    }

    private fun assertNavigationInPlace() {
        composeRule.waitForIdle()
        listOf("Home", "Statistics", "Filters", "Logs", "Tools").forEach {
            composeRule.onNode(hasText(it) and hasClickAction()).assertIsDisplayed()
        }
        val item = composeRule.onNode(hasText("Home") and hasClickAction()).getBoundsInRoot()
        val root = composeRule.onNodeWithTag(ROOT).getBoundsInRoot()
        assertThat(item.bottom).isAtMost(root.bottom)
        assertThat(root.bottom - item.top).isAtMost(item.height * 2)
    }

    private fun assertRowIsAboveNavigation(row: Int) {
        val rowBounds = composeRule.onNodeWithText("Row $row").assertIsDisplayed().getBoundsInRoot()
        val item = composeRule.onNode(hasText("Home") and hasClickAction()).getBoundsInRoot()
        assertThat(rowBounds.bottom).isAtMost(item.top)
    }

    private companion object {
        const val ROOT = "root"
        const val CONTENT = "content"
    }
}
