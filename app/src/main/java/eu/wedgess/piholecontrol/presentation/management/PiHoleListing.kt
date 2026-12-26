package eu.wedgess.piholecontrol.presentation.management

import androidx.annotation.StringRes
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.domain.usecases.RefreshTiming
import eu.wedgess.piholecontrol.presentation.compose.RefreshStatus
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.toFailureText
import eu.wedgess.piholecontrol.presentation.compose.withFailedRefresh
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import kotlin.time.TimeSource

/** What a Pi-hole has of one kind, together with which Pi-hole that is. */
data class Listing<T>(val connection: ConnectionEntity, val items: List<T>)

/** An item of one Pi-hole. Another one can use the same number for something else. */
data class ItemKey(val connectionId: UUID, val id: Int)

/**
 * The list of a management screen: it is read for the selected Pi-hole, kept while it is read again, and dropped as
 * soon as another one is selected.
 */
class PiHoleListing<T>(
    private val scope: CoroutineScope,
    private val timeSource: TimeSource.WithComparableMarks,
    @StringRes private val errorTitle: Int,
    private val fetch: suspend (connection: ConnectionEntity, isRetry: Boolean) -> Result<List<T>>,
    private val onRefreshFailed: () -> Unit
) {
    private val _result = MutableStateFlow<UIResult<Listing<T>>>(loading())
    val result: StateFlow<UIResult<Listing<T>>> = _result.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _changing = MutableStateFlow(emptySet<ItemKey>())
    val changing: StateFlow<Set<ItemKey>> = _changing.asStateFlow()

    var connection: ConnectionEntity? = null
        private set
    private var job: Job? = null

    fun onConnectionSelected(selected: ConnectionEntity?) {
        val isStillTheSame = selected != null && isShowing(selected)
        connection = selected
        if (isStillTheSame && _result.value !is UIResult.Error) refresh() else load()
    }

    /** Shows that it is loading. For a list that there is nothing to keep of. */
    fun load(isRetry: Boolean = false): Job? {
        _result.update { loading() }
        return read(isRetry) { error ->
            _result.update {
                UIResult.Error(
                    ResultType.Error.WithTitleAndSubTitleAndRetry(
                        title = UiText.StringResource(errorTitle),
                        subTitle = error.toFailureText(),
                        onRetry = { load(isRetry = true) }
                    )
                )
            }
        }
    }

    /** Keeps what is shown until the Pi-hole answers. */
    fun refresh(isRetry: Boolean = false): Job? {
        if (_result.value !is UIResult.Loaded) return load(isRetry)
        _isRefreshing.value = true
        return read(isRetry) {
            _result.update { it.withFailedRefresh() }
            onRefreshFailed()
        }
    }

    fun isChanging(connection: ConnectionEntity, id: Int): Boolean = ItemKey(connection.id, id) in _changing.value

    /**
     * Carries out a change and reads the list again, unless another Pi-hole was selected in the meantime. Until then
     * the item [id] takes no other change: the two could undo each other. A new item has no [id] yet.
     */
    fun change(connection: ConnectionEntity, id: Int?, action: suspend CoroutineScope.() -> Unit) {
        val key = id?.let { ItemKey(connection.id, it) }
        if (key in _changing.value) return
        key?.let { _changing.update { keys -> keys + it } }
        scope.launch {
            action()
            if (isShowing(connection)) refresh()?.join()
            key?.let { _changing.update { keys -> keys - it } }
        }
    }

    private fun isShowing(other: ConnectionEntity): Boolean = connection?.hasSameAccessAs(other) == true

    private fun read(isRetry: Boolean, onFailure: (Throwable) -> Unit): Job? {
        job?.cancel()
        val connection = connection ?: return null
        return scope.launch {
            fetch(connection, isRetry)
                .onSuccess { items -> _result.value = loaded(connection, items) }
                .onFailure { error ->
                    Timber.e(error, "Failed to read a list from the Pi-hole")
                    onFailure(error)
                }
            _isRefreshing.value = false
        }.also { job = it }
    }

    private fun loading() = UIResult.Loading(ResultType.Loading.WithTitle())

    /** The screens of these lists do not read again by themselves, so the shortest limit applies. */
    private fun loaded(connection: ConnectionEntity, items: List<T>) = UIResult.Loaded(
        data = Listing(connection, items),
        refreshStatus = RefreshStatus(
            freshness = DataFreshness(timeSource.markNow(), staleAfter = RefreshTiming.MIN_STALE_AFTER),
            refreshesItself = false,
            onRetry = { refresh(isRetry = true) }
        )
    )
}
