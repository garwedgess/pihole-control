package eu.wedgess.piholecontrol.presentation.app.view

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import eu.wedgess.piholecontrol.presentation.app.AppContract
import eu.wedgess.piholecontrol.presentation.app.model.NetworkStatusUiState
import eu.wedgess.piholecontrol.presentation.app.view.components.AppScaffold
import eu.wedgess.piholecontrol.presentation.app.view.components.NetworkStatusRow
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.AppDialogs
import eu.wedgess.piholecontrol.presentation.app.viewmodel.AppViewModel
import eu.wedgess.piholecontrol.presentation.common.components.MainAppBar
import eu.wedgess.piholecontrol.presentation.compose.CollectSideEffect
import eu.wedgess.piholecontrol.presentation.navigation.Screens
import eu.wedgess.piholecontrol.presentation.navigation.bottom.BottomNavigationBar
import eu.wedgess.piholecontrol.presentation.navigation.graphs.MainNavigationGraph
import eu.wedgess.piholecontrol.presentation.navigation.switchTab
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun PiHoleControlApp(
    isDarkTheme: Boolean,
    useDynamicColors: Boolean,
    viewModel: AppViewModel = hiltViewModel(),
    unseenFailures: Flow<UiText> = emptyFlow()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val navHostController = rememberNavController()
    val backStackEntry = navHostController.currentBackStackEntryAsState()
    val localContext = LocalContext.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val dismissSnackbarState = rememberSwipeToDismissBoxState(confirmValueChange = { value ->
        if (value != SwipeToDismissBoxValue.Settled) {
            snackbarHostState.currentSnackbarData?.dismiss()
            true
        } else {
            false
        }
    })

    // Failures of changes whose screen was left before the Pi-hole answered.
    CollectSideEffect(unseenFailures) { notice ->
        snackbarHostState.showSnackbar(notice.asString(localContext))
        dismissSnackbarState.reset()
    }

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            is AppContract.Effect.ShowMessage -> {
                snackbarHostState.showSnackbar(effect.message.asString(localContext))
                // After a swipe the box stays swiped away, and would hide the next message.
                dismissSnackbarState.reset()
            }
        }
    }

    PiHoleControlTheme(
        darkTheme = isDarkTheme,
        dynamicColor = useDynamicColors
    ) {
        Surface(
            modifier = Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .systemBarsPadding()
        ) {
            AppScaffold(
                bottomBarVisible = uiState.appBarState.bottomBarVisible,
                bottomBar = {
                    BottomNavigationBar(
                        isSelected = { tab -> backStackEntry.value?.destination?.hasRoute(tab::class) == true },
                        onNavigateTo = navHostController::switchTab
                    )
                },
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        SwipeToDismissBox(
                            state = dismissSnackbarState,
                            backgroundContent = {},
                            content = {
                                Snackbar(
                                    snackbarData = data,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                topBar = {
                    MainAppBar(
                        appBarState = uiState.appBarState,
                        onNavigateBack = { navHostController.navigateUp() },
                        onStatusClick = { viewModel.onEvent(AppContract.Event.OnBlockingStatusClick) },
                        onConnectionClick = {
                            viewModel.onEvent(
                                AppContract.Event.OnConnectionSelected(
                                    it
                                )
                            )
                        },
                        onSettingsClick = {
                            navHostController.navigate(Screens.Settings)
                        }
                    )
                }
            ) {
                AnimatedContent(
                    targetState = uiState.networkConnectionState,
                    label = "Network Status Animation",
                    contentKey = { it.isVisible }
                ) { targetState: NetworkStatusUiState ->
                    if (targetState.isVisible) {
                        NetworkStatusRow(status = targetState)
                    }
                }
                MainNavigationGraph(
                    navController = navHostController,
                    onComposing = { updateState ->
                        viewModel.onEvent(AppContract.Event.UpdateAppBarState(updateState))
                    }
                )
                AppDialogs(
                    dialogType = uiState.dialogType,
                    onEvent = viewModel::onEvent,
                    onEditConnection = {
                        navHostController.navigate(Screens.ModifyConnection(it.id.toString()))
                    }
                )
            }
        }
    }
}
