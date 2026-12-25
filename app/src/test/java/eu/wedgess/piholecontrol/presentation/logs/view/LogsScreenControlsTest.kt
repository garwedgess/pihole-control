package eu.wedgess.piholecontrol.presentation.logs.view

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.LogEntryStatus
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.logs.LogsContract
import eu.wedgess.piholecontrol.presentation.logs.model.LogsDialogType
import eu.wedgess.piholecontrol.presentation.logs.model.PickerType
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.utils.UiText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What leads out of an empty or failed log must not depend on there being one. */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
class LogsScreenControlsTest {

    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<LogsContract.Event>()
    private val empty = UIResult.Empty(ResultType.Empty.WithTitle(UiText.DynamicString("Nothing here")))

    @Test
    fun `an empty log that was filtered offers to clear the filters`() {
        show(
            empty,
            sheet = LogsContract.BottomSheetUiState.initial().copy(selectedLogEntryStatus = LogEntryStatus.BLOCKED)
        )

        compose.onNodeWithText("Clear filters").performClick()

        assertThat(events).containsExactly(LogsContract.Event.OnClearFiltersClick)
    }

    @Test
    fun `an empty log without filters offers no such thing`() {
        show(empty)

        compose.onNodeWithText("Nothing here").assertExists()
        compose.onNodeWithText("Clear filters").assertDoesNotExist()
    }

    @Test
    fun `the time picker opens over an empty log`() {
        show(
            empty,
            view = LogsContract.UiState.initial().copy(
                dialogType = LogsDialogType.ShowDatePickerDialog(PickerType.FromTime)
            )
        )

        compose.onNodeWithText("Cancel").performClick()

        assertThat(events).containsExactly(LogsContract.Event.OnDismissDialog)
    }

    private fun show(
        result: UIResult<LogsContract.UiState>,
        view: LogsContract.UiState = LogsContract.UiState.initial(),
        sheet: LogsContract.BottomSheetUiState = LogsContract.BottomSheetUiState.initial()
    ) = compose.setContent {
        PiHoleControlTheme {
            LogsScreen(
                state = LogsScreenState(result, view, sheet),
                scaffoldState = rememberBottomSheetScaffoldState(),
                snackbarHostState = remember { SnackbarHostState() },
                onEvent = events::add
            )
        }
    }
}
