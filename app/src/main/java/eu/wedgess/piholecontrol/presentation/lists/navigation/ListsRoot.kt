package eu.wedgess.piholecontrol.presentation.lists.navigation

import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.app.model.AppBarState
import eu.wedgess.piholecontrol.presentation.compose.CollectSideEffect
import eu.wedgess.piholecontrol.presentation.lists.ListsContract
import eu.wedgess.piholecontrol.presentation.lists.view.ListsScreen
import eu.wedgess.piholecontrol.presentation.lists.viewmodel.ListsViewModel
import eu.wedgess.piholecontrol.presentation.navigation.Screens
import eu.wedgess.piholecontrol.utils.UiText

fun NavGraphBuilder.listsRoot(onComposing: (AppBarState) -> Unit) {
    composable<Screens.Lists> {
        val viewModel: ListsViewModel = hiltViewModel()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val context = LocalContext.current

        LaunchedEffect(Unit) {
            onComposing(
                AppBarState.Normal(
                    title = UiText.StringResource(id = R.string.nav_title_lists),
                    showNavigateBackIcon = true,
                    displayConnection = false,
                    bottomBarVisible = false
                )
            )
        }

        CollectSideEffect(viewModel.sideEffect) { effect ->
            when (effect) {
                is ListsContract.Effect.Toast ->
                    Toast.makeText(context, effect.message.asString(context), Toast.LENGTH_LONG).show()
            }
        }

        ListsScreen(uiState = uiState, onEvent = viewModel::onEvent)
    }
}
