package eu.wedgess.piholecontrol.presentation.app.view.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The frame around every screen. A main screen always shows the bottom navigation, whatever its content does:
 * hiding it while scrolling cannot work for content that only just scrolls, because hiding the bar is what makes
 * that content fit.
 *
 * @param bottomBarVisible false on screens below a main screen, which have a back button instead.
 */
@Composable
fun AppScaffold(
    bottomBarVisible: Boolean,
    bottomBar: @Composable () -> Unit,
    topBar: @Composable () -> Unit,
    snackbarHost: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        snackbarHost = snackbarHost,
        topBar = topBar,
        bottomBar = {
            AnimatedVisibility(
                visible = bottomBarVisible,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                bottomBar()
            }
        }
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}
