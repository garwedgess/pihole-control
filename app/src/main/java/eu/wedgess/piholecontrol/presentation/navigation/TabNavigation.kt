package eu.wedgess.piholecontrol.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination

/**
 * Shows a tab of the bottom bar. Nothing piles up behind the tabs: back from any of them leads to Home, and from Home
 * out of the app. What a tab showed is put aside and comes back with it.
 */
fun NavController.switchTab(tab: Screens) {
    navigate(tab) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
