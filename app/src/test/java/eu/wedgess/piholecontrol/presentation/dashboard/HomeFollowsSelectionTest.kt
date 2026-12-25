package eu.wedgess.piholecontrol.presentation.dashboard

import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DashboardInfoEntity
import eu.wedgess.piholecontrol.domain.model.SummaryEntity
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.dashboard.FetchDashboardInfoUseCase
import eu.wedgess.piholecontrol.fakes.notRefreshed
import eu.wedgess.piholecontrol.fakes.refreshed
import eu.wedgess.piholecontrol.presentation.dashboard.view.DashboardScreen
import eu.wedgess.piholecontrol.presentation.dashboard.viewmodel.DashboardViewModel
import eu.wedgess.piholecontrol.presentation.navigation.Screens
import eu.wedgess.piholecontrol.presentation.navigation.bottom.BottomNavigationBar
import eu.wedgess.piholecontrol.presentation.navigation.switchTab
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.UUID
import java.util.concurrent.TimeUnit

/** The Home screen as the user sees it, while the selected Pi-hole changes somewhere else. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HomeFollowsSelectionTest {

    @get:Rule
    val compose = createComposeRule()

    private val home = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Home", host = "a.test")
    private val office = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Office", host = "b.test")
    private val selected = MutableStateFlow(Result.success(home))

    /** Reading anything takes until the gate of that Pi-hole is opened. */
    private val answers = mapOf(home.id to CompletableDeferred<Int>(), office.id to CompletableDeferred<Int>())

    private val fetchDashboard = mockk<FetchDashboardInfoUseCase>(relaxed = true) {
        every { this@mockk() } returns selected.flatMapLatest { result ->
            val connection = result.getOrThrow()
            flow {
                val queries = answers.getValue(connection.id).await()
                val summary = refreshed(SummaryEntity(queries, 1, 2, 3f, 4))
                emit(DashboardInfoEntity(summary, notRefreshed(), notRefreshed()))
            }
        }
    }
    private val observeSelected = mockk<ObserveActiveUserUseCase> { every { this@mockk() } returns selected }

    private lateinit var navController: NavHostController

    @Test
    fun `back on Home after a switch, nothing of the other Pi-hole is shown`() {
        showApp()
        answer(home, queries = 111)
        compose.onNodeWithText("111").assertExists()

        open("Logs")
        leaveHomeUnwatched()
        select(office)
        open("Home")

        compose.onNodeWithText("111").assertDoesNotExist()
        answer(office, queries = 222)
        compose.onNodeWithText("222").assertExists()
    }

    @Test
    fun `back on Home with the same Pi-hole, what was there is there at once`() {
        showApp()
        answer(home, queries = 111)

        open("Logs")
        leaveHomeUnwatched()
        open("Home")

        compose.onNodeWithText("111").assertExists()
    }

    private fun showApp() {
        compose.setContent {
            PiHoleControlTheme {
                navController = rememberNavController()
                val entry = navController.currentBackStackEntryAsState()
                Column {
                    NavHost(navController, startDestination = Screens.Dashboard, modifier = Modifier.weight(1f)) {
                        composable<Screens.Dashboard> {
                            val viewModel = viewModel { DashboardViewModel(fetchDashboard, observeSelected) }
                            val uiResult by viewModel.uiResult.collectAsStateWithLifecycle()
                            DashboardScreen(uiResult)
                        }
                        composable<Screens.Logs> { Text("the logs") }
                    }
                    BottomNavigationBar(
                        isSelected = { tab -> entry.value?.destination?.hasRoute(tab::class) == true },
                        onNavigateTo = { navController.switchTab(it) }
                    )
                }
            }
        }
    }

    private fun answer(connection: ConnectionEntity, queries: Int) {
        compose.runOnIdle { answers.getValue(connection.id).complete(queries) }
        compose.waitForIdle()
    }

    private fun select(connection: ConnectionEntity) {
        compose.runOnIdle { selected.value = Result.success(connection) }
        compose.waitForIdle()
    }

    private fun open(tab: String) {
        compose.onNodeWithText(tab).performClick()
        compose.waitForIdle()
    }

    /** Longer than a screen keeps reading after it is gone. */
    private fun leaveHomeUnwatched() {
        shadowOf(Looper.getMainLooper()).idleFor(10, TimeUnit.SECONDS)
        compose.waitForIdle()
    }
}
