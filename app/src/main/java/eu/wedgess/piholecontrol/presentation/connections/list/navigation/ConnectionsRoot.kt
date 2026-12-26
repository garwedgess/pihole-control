package eu.wedgess.piholecontrol.presentation.connections.list.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.app.model.AppBarState
import eu.wedgess.piholecontrol.presentation.compose.CollectSideEffect
import eu.wedgess.piholecontrol.presentation.connections.list.ConnectionsContract
import eu.wedgess.piholecontrol.presentation.connections.list.extensions.handle
import eu.wedgess.piholecontrol.presentation.connections.list.extensions.offerUndo
import eu.wedgess.piholecontrol.presentation.connections.list.view.ConnectionsScreen
import eu.wedgess.piholecontrol.presentation.connections.list.viewmodel.ConnectionsViewModel
import eu.wedgess.piholecontrol.presentation.navigation.Screens
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.launch
import java.util.UUID

fun NavGraphBuilder.connectionsRoot(
    onComposing: (AppBarState) -> Unit,
    navigateToModifyConnection: (id: UUID?) -> Unit,
    navigateToCreateConnection: () -> Unit
) {
    composable<Screens.Connections> {
        val viewModel: ConnectionsViewModel = hiltViewModel()
        val uiResult by viewModel.uiResult.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }
        val context = LocalContext.current

        LaunchedEffect(Unit) {
            onComposing(
                AppBarState.Normal(
                    title = UiText.StringResource(id = R.string.appbar_title_connections),
                    showNavigateBackIcon = true,
                    bottomBarVisible = false
                )
            )
        }

        val pendingDeletion by viewModel.pendingDeletion.collectAsStateWithLifecycle()
        LaunchedEffect(pendingDeletion) {
            pendingDeletion?.offerUndo(snackbarHostState, context, viewModel::onEvent)
        }

        val snackbarScope = rememberCoroutineScope()
        CollectSideEffect(viewModel.sideEffect) { effect ->
            when (effect) {
                is ConnectionsContract.Effect.Navigation.Edit ->
                    navigateToModifyConnection(effect.id)

                is ConnectionsContract.Effect.Navigation.Add -> navigateToCreateConnection()
                // Not waited for, or the next effect would be held up until the message has gone.
                is ConnectionsContract.Effect.Snackbar -> snackbarScope.launch {
                    effect.handle(
                        snackbarHostState = snackbarHostState,
                        context = context,
                        onEvent = viewModel::onEvent
                    )
                }
            }
        }

        ConnectionsScreen(
            uiResult = uiResult,
            onEvent = viewModel::onEvent,
            snackbarHostState
        )
    }
}
