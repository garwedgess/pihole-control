package eu.wedgess.piholecontrol.presentation.navigation

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.presentation.navigation.bottom.BottomNavigationBar
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TabNavigationTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var navController: NavHostController

    @Before
    fun showTabs() {
        compose.setContent {
            navController = rememberNavController()
            val entry = navController.currentBackStackEntryAsState()
            NavHost(navController, startDestination = Screens.Dashboard) {
                composable<Screens.Dashboard> { Text("dashboard") }
                composable<Screens.Statistics> { Text("statistics") }
                composable<Screens.Filters> { Text("filters") }
                composable<Screens.Logs> { Text("logs") }
                composable<Screens.Tools> { Text("tools") }
            }
            BottomNavigationBar(
                isSelected = { tab -> entry.value?.destination?.hasRoute(tab::class) == true },
                onNavigateTo = { navController.switchTab(it) }
            )
        }
    }

    @Test
    fun `the tab on screen is the selected one`() {
        open("Logs")

        compose.onNodeWithText("Logs").assertIsSelected()
        compose.onNodeWithText("Home").assertIsNotSelected()
    }

    @Test
    fun `back from any tab leads home, however many tabs were visited`() {
        open("Logs")
        open("Filters")
        open("Statistics")

        back()

        compose.onNodeWithText("dashboard").assertExists()
        assertThat(navController.previousBackStackEntry).isNull()
    }

    @Test
    fun `going home through the bar leaves nothing behind it`() {
        open("Tools")
        open("Home")

        compose.onNodeWithText("dashboard").assertExists()
        assertThat(navController.previousBackStackEntry).isNull()
    }

    @Test
    fun `tapping the tab on screen again adds nothing`() {
        open("Logs")
        open("Logs")

        back()

        compose.onNodeWithText("dashboard").assertExists()
    }

    private fun open(tab: String) {
        compose.onNodeWithText(tab).performClick()
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnIdle { navController.popBackStack() }
        compose.waitForIdle()
    }
}
