package eu.wedgess.piholecontrol.presentation.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

sealed class UIResult<out T> {
    /** Nothing is there, which is known because the Pi-hole said so. See [refreshStatus] for how long ago. */
    data class Empty(
        val emptyType: ResultType.Empty,
        val refreshStatus: RefreshStatus? = null
    ) : UIResult<Nothing>()

    data class Loading(val loadingType: ResultType.Loading) : UIResult<Nothing>()

    /** @property refreshStatus null for data that cannot get old. */
    data class Loaded<T>(val data: T, val refreshStatus: RefreshStatus? = null) : UIResult<T>()

    data class Error(val errorType: ResultType.Error) : UIResult<Nothing>()
}

fun <T> UIResult<T>.withRefreshStatus(refreshStatus: RefreshStatus?): UIResult<T> = when (this) {
    is UIResult.Loaded -> copy(refreshStatus = refreshStatus)
    is UIResult.Empty -> copy(refreshStatus = refreshStatus)
    is UIResult.Loading, is UIResult.Error -> this
}

/** The same data, which could not be read again. */
fun <T> UIResult<T>.withFailedRefresh(): UIResult<T> = when (this) {
    is UIResult.Loaded -> copy(refreshStatus = refreshStatus?.copy(hasFailed = true))
    is UIResult.Empty -> copy(refreshStatus = refreshStatus?.copy(hasFailed = true))
    is UIResult.Loading, is UIResult.Error -> this
}

/** Shows how old the data is above it, when there is something to tell about that. */
@Composable
fun <T> UIResult<T>.Compose(
    onLoaded: @Composable (T) -> Unit,
    onLoading: (@Composable (ResultType.Loading) -> Unit)? = null,
    onError: (@Composable (ResultType.Error) -> Unit)? = null,
    onEmpty: (@Composable (ResultType.Empty) -> Unit)? = null
) {
    when (this) {
        is UIResult.Loaded -> WithFreshnessNote(refreshStatus) {
            // Every refresh brings a new object. The same one is used while its content is equal, to compose less.
            onLoaded(remember(data) { data })
        }
        is UIResult.Error -> onError?.invoke(this.errorType)
        is UIResult.Loading -> onLoading?.invoke(this.loadingType)
        is UIResult.Empty -> WithFreshnessNote(refreshStatus) { onEmpty?.invoke(this.emptyType) }
    }
}

@Composable
private fun WithFreshnessNote(refreshStatus: RefreshStatus?, content: @Composable () -> Unit) {
    if (refreshStatus == null) {
        content()
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContentSmall)
        ) {
            DataFreshnessNote(refreshStatus)
            content()
        }
    }
}
