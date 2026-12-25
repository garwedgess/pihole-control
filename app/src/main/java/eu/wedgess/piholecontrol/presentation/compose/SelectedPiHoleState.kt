package eu.wedgess.piholecontrol.presentation.compose

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingCommand
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val KEEP_READING_MILLIS = 5_000L

/**
 * [kotlinx.coroutines.flow.stateIn] for content of the selected Pi-hole. The flow is collected while someone watches,
 * and its last value is kept after that, so that a screen comes back as it was. It is forgotten as soon as another
 * Pi-hole is selected: what a screen shows must never be about a different one than the app names above it.
 */
fun <T> Flow<T>.stateOfSelectedPiHole(
    scope: CoroutineScope,
    selection: Flow<Result<ConnectionEntity>>,
    initialValue: T
): StateFlow<T> {
    val content = this
    val state = MutableStateFlow(initialValue)
    var isBeingRead = false

    scope.launch {
        SharingStarted.WhileSubscribed(KEEP_READING_MILLIS)
            .command(state.subscriptionCount)
            .distinctUntilChanged()
            .collectLatest { command ->
                if (command != SharingCommand.START) return@collectLatest
                isBeingRead = true
                try {
                    content.collect { state.value = it }
                } finally {
                    isBeingRead = false
                }
            }
    }
    scope.launch {
        selection.map { it.getOrNull() }
            .distinctUntilChanged(::isSamePiHole)
            .drop(1)
            // While the content is being read, it follows the selection by itself.
            .collect { if (!isBeingRead) state.value = initialValue }
    }
    return state.asStateFlow()
}

private fun isSamePiHole(first: ConnectionEntity?, second: ConnectionEntity?): Boolean =
    if (first == null || second == null) first == second else first.hasSameAccessAs(second)
