package eu.wedgess.piholecontrol.presentation.management

import androidx.annotation.StringRes
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.domain.usecases.RefreshTiming
import eu.wedgess.piholecontrol.presentation.changes.BusyItem
import eu.wedgess.piholecontrol.presentation.changes.ItemChanges
import eu.wedgess.piholecontrol.presentation.changes.failureNotice
import eu.wedgess.piholecontrol.presentation.compose.RefreshStatus
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.toFailureText
import eu.wedgess.piholecontrol.presentation.compose.withFailedRefresh
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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
    private val onRefreshFailed: () -> Unit,
    private val changes: ItemChanges
) {
    private val _result = MutableStateFlow<UIResult<Listing<T>>>(loading())
    val result: StateFlow<UIResult<Listing<T>>> = _result.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val ownChanges = MutableStateFlow(emptySet<ItemKey>())

    /** The items that take no other change for now. */
    val changing: Flow<Set<ItemKey>> = combine(ownChanges, changes.confirmed.busy) { own, busy ->
        own + busy.filter { it.kind == changes.kind }.mapNotNull { item ->
            item.id?.let {
                ItemKey(
                    item.connectionId,
                    it
                )
            }
        }
    }

    var connection: ConnectionEntity? = null
        private set
    private var job: Job? = null
    private val isReading = MutableStateFlow(false)

    init {
        // A change that an earlier screen started can end only now. Then what is shown here is out of date.
        scope.launch {
            var before = emptySet<BusyItem>()
            changes.confirmed.busy.collect { busy ->
                val ended = before - busy
                before = busy
                if (ended.any { it.isOfAnotherScreen() }) refresh()
            }
        }
    }

    /** Whether this list shows the item, and another instance of it started the change. */
    private fun BusyItem.isOfAnotherScreen(): Boolean {
        val isOwn = id != null && ItemKey(connectionId, id) in ownChanges.value
        return kind == changes.kind && connectionId == connection?.id && !isOwn
    }

    fun onConnectionSelected(selected: ConnectionEntity?) {
        val isStillTheSame = selected != null && isShowing(selected)
        connection = selected
        if (isStillTheSame && _result.value !is UIResult.Error) refresh() else load()
    }

    /** Shows that it is loading. For a list that there is nothing to keep of. */
    fun load(isRetry: Boolean = false) {
        _result.update { loading() }
        read(isRetry) { error ->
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
    fun refresh(isRetry: Boolean = false) {
        if (_result.value !is UIResult.Loaded) return load(isRetry)
        _isRefreshing.value = true
        read(isRetry) {
            _result.update { it.withFailedRefresh() }
            onRefreshFailed()
        }
    }

    fun isChanging(connection: ConnectionEntity, id: Int): Boolean = ItemKey(connection.id, id) in ownChanges.value ||
        BusyItem(changes.kind, connection.id, id) in changes.confirmed.busy.value

    /**
     * Carries out a change and reads the list again, unless another Pi-hole was selected in the meantime. Until then
     * the item [id] takes no other change: the two could undo each other. A new item has no [id] yet.
     *
     * The change is made also when the screen is left; a failure is then told as [noticeIfLeft].
     */
    fun <T> change(
        connection: ConnectionEntity,
        id: Int?,
        noticeIfLeft: (Throwable) -> UiText,
        send: suspend () -> Result<T>,
        report: CoroutineScope.(Result<T>) -> Unit
    ) {
        if (id != null && isChanging(connection, id)) return
        val key = id?.let { ItemKey(connection.id, it) }
        key?.let { ownChanges.update { keys -> keys + it } }
        scope.launch {
            val item = BusyItem(changes.kind, connection.id, id)
            report(changes.confirmed.carryOut({ it.failureNotice(noticeIfLeft) }, item, send))
            if (isShowing(connection)) {
                refresh()
                // A read that a newer one replaces is not the end of it.
                isReading.first { !it }
            }
            key?.let { ownChanges.update { keys -> keys - it } }
        }
    }

    private fun isShowing(other: ConnectionEntity): Boolean = connection?.hasSameAccessAs(other) == true

    private fun read(isRetry: Boolean, onFailure: (Throwable) -> Unit) {
        job?.cancel()
        isReading.value = connection != null
        val connection = connection ?: return
        job = scope.launch {
            val result = fetch(connection, isRetry)
            ensureActive()
            result
                .onSuccess { items -> _result.value = loaded(connection, items) }
                .onFailure { error ->
                    Timber.e(error, "Failed to read a list from the Pi-hole")
                    onFailure(error)
                }
            _isRefreshing.value = false
            isReading.value = false
        }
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
