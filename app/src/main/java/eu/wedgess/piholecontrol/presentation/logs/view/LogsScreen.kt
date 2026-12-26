package eu.wedgess.piholecontrol.presentation.logs.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.BottomSheetScaffoldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.compose.Compose
import eu.wedgess.piholecontrol.presentation.compose.EmptyScreen
import eu.wedgess.piholecontrol.presentation.compose.ErrorScreen
import eu.wedgess.piholecontrol.presentation.compose.LoadingScreen
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.logs.LogsContract
import eu.wedgess.piholecontrol.presentation.logs.view.components.LogFiltersBottomSheet
import eu.wedgess.piholecontrol.presentation.logs.view.components.LogsListContent
import eu.wedgess.piholecontrol.presentation.logs.view.components.LogsListStickyHeader
import eu.wedgess.piholecontrol.presentation.logs.view.components.dialogs.LogsDialogs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(
    state: LogsScreenState,
    scaffoldState: BottomSheetScaffoldState,
    snackbarHostState: SnackbarHostState,
    onEvent: (LogsContract.Event) -> Unit
) {
    BottomSheetScaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        scaffoldState = scaffoldState,
        sheetPeekHeight = 0.dp,
        sheetContent = {
            LogFiltersBottomSheet(state.filters, onEvent)
        },
        content = { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                state.uiResult.Compose(
                    onLoading = { LoadingScreen(modifier = Modifier.fillMaxSize(), it) },
                    onLoaded = {
                        LogsListContent(
                            logsList = it.logs,
                            unreadableEntries = it.unreadableEntries,
                            liveLoggingEnabled = it.liveLogging,
                            onEvent = onEvent
                        )
                    },
                    onEmpty = {
                        NothingLogged(it, state.viewState.liveLogging, state.filters.hasFilters, onEvent)
                    },
                    onError = { ErrorScreen(modifier = Modifier.fillMaxSize(), it) }
                )
            }
        }
    )
    // Outside the content: the filters open these whether or not there is a log to show.
    LogsDialogs(state.viewState.dialogType, onEvent)
}

/** An empty log keeps what changes it: the live switch, and the filters that may be the reason. */
@Composable
private fun NothingLogged(
    empty: ResultType.Empty,
    isLive: Boolean,
    hasFilters: Boolean,
    onEvent: (LogsContract.Event) -> Unit
) {
    LogsListStickyHeader(
        listSize = 0,
        liveLoggingEnabled = isLive,
        onLiveLoggingChange = { onEvent(LogsContract.Event.OnLiveLoggingChanged(it)) }
    )
    if (hasFilters) {
        TextButton(onClick = { onEvent(LogsContract.Event.OnClearFiltersClick) }) {
            Text(stringResource(R.string.logs_clear_filters))
        }
    }
    EmptyScreen(modifier = Modifier.fillMaxSize(), empty)
}
