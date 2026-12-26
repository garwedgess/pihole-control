package eu.wedgess.piholecontrol.presentation.logs.view

import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.logs.LogsContract

/** What the Logs screen shows: the log itself, and what stays usable without one. */
data class LogsScreenState(
    val uiResult: UIResult<LogsContract.UiState>,
    val viewState: LogsContract.UiState,
    val filters: LogsContract.BottomSheetUiState
)
