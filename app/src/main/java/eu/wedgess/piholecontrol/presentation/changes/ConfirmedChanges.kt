package eu.wedgess.piholecontrol.presentation.changes

import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

enum class ItemKind { GROUP, LIST }

/**
 * An item of one Pi-hole that a change is being made to. A new item has no [id] yet, and each one that is added is
 * told apart from the others by [addition].
 */
data class BusyItem(
    val kind: ItemKind,
    val connectionId: UUID,
    val id: Int?,
    private val addition: UUID? = if (id == null) UUID.randomUUID() else null
)

/** The changes of one kind of item. */
class ItemChanges(val confirmed: ConfirmedChanges, val kind: ItemKind)

/** What to tell of a result, when it is a failure. */
fun <T> Result<T>.failureNotice(describe: (Throwable) -> UiText): UiText? = exceptionOrNull()?.let(describe)

/**
 * Carries out the changes a user confirmed, so that leaving the screen they were confirmed on does not cancel them.
 *
 * A screen waits for the result and shows it. When the screen is gone by then, only a failure is told, through
 * [unseenFailures]. A change ends with its requests, which have time limits; it is never repeated, and it does not
 * outlive the app's process.
 */
@Singleton
class ConfirmedChanges @Inject constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val failures = Channel<UiText>(Channel.BUFFERED)
    val unseenFailures: Flow<UiText> = failures.receiveAsFlow()

    private val _busy = MutableStateFlow(emptySet<BusyItem>())

    /** The items that are being changed, also by screens that are gone. */
    val busy: StateFlow<Set<BusyItem>> = _busy.asStateFlow()

    /**
     * Runs [change] to its end, also when the caller is cancelled while it waits.
     *
     * @param noticeIfLeft what to tell of the result if the caller is not there for it, or null for nothing.
     */
    suspend fun <T> carryOut(noticeIfLeft: (T) -> UiText?, item: BusyItem? = null, change: suspend () -> T): T {
        item?.let { _busy.update { items -> items + it } }
        val running = scope.async {
            try {
                change()
            } finally {
                item?.let { _busy.update { items -> items - it } }
            }
        }
        return try {
            running.await()
        } catch (cancellation: CancellationException) {
            scope.launch { noticeIfLeft(running.await())?.let { failures.send(it) } }
            throw cancellation
        }
    }
}
