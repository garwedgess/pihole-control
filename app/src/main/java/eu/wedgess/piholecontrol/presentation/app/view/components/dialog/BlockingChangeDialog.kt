package eu.wedgess.piholecontrol.presentation.app.view.components.dialog

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.DialogProperties
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingChangeOutcome
import eu.wedgess.piholecontrol.domain.model.BlockingChangeResult
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.app.model.AppDialogType
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import kotlinx.coroutines.delay

/** Shows what happened on each Pi-hole. A change that succeeds everywhere at once never shows it. */
@Composable
fun BlockingChangeDialog(
    progress: AppDialogType.BlockingChangeProgress,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    var isTakingLong by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(TIME_BEFORE_SHOWING_PROGRESS)
        isTakingLong = true
    }
    if (progress.isRunning && !isTakingLong) return

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = !progress.isRunning,
            dismissOnClickOutside = !progress.isRunning
        ),
        title = { Text(stringResource(progress.titleResId())) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContentLarge)
            ) {
                progress.results.forEach { BlockingChangeResultItem(progress.change, it) }
            }
        },
        confirmButton = {
            if (!progress.isRunning) {
                TextButton(onClick = onRetry) { Text(stringResource(R.string.status_change_btn_retry)) }
            }
        },
        dismissButton = {
            if (progress.isRunning) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.all_btn_cancel)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.all_btn_close)) }
            }
        }
    )
}

@Composable
private fun BlockingChangeResultItem(change: BlockingChange, result: BlockingChangeResult) {
    val isProblem = result.outcome != BlockingChangeOutcome.Applied &&
        result.outcome != BlockingChangeOutcome.InProgress
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            text = result.connection.name,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = stringResource(result.outcome.descriptionResId(change)),
            color = if (isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@StringRes
private fun AppDialogType.BlockingChangeProgress.titleResId(): Int = when {
    isRunning -> R.string.status_change_title_running
    results.any { it.outcome == BlockingChangeOutcome.Cancelled } -> R.string.status_change_title_cancelled
    targetsWithoutSuccess.size < results.size -> R.string.status_change_title_partial
    results.any { it.outcome == BlockingChangeOutcome.Unknown } -> R.string.status_change_title_unknown
    else -> R.string.status_change_title_failed
}

@StringRes
private fun BlockingChangeOutcome.descriptionResId(change: BlockingChange): Int = when (this) {
    BlockingChangeOutcome.InProgress -> R.string.status_change_in_progress
    BlockingChangeOutcome.Applied -> when (change) {
        BlockingChange.Enable -> R.string.status_change_enabled
        is BlockingChange.Disable -> R.string.status_change_disabled
    }

    BlockingChangeOutcome.Failed -> R.string.status_change_failed
    BlockingChangeOutcome.SignInRefused -> R.string.status_change_sign_in_refused
    BlockingChangeOutcome.NotAttempted -> R.string.status_change_not_attempted
    BlockingChangeOutcome.Unknown -> R.string.status_change_unknown
    BlockingChangeOutcome.Cancelled -> R.string.status_change_cancelled
}

private const val TIME_BEFORE_SHOWING_PROGRESS = 500L

@ThemePreview
@Composable
private fun BlockingChangeDialogPreview() {
    PiHoleControlTheme {
        BlockingChangeDialog(
            progress = AppDialogType.BlockingChangeProgress(
                change = BlockingChange.Enable,
                results = listOf(BlockingChangeOutcome.Applied, BlockingChangeOutcome.Failed).map {
                    BlockingChangeResult(ConnectionEntity.default, it)
                }
            ),
            onCancel = {},
            onRetry = {},
            onDismiss = {}
        )
    }
}
