package eu.wedgess.piholecontrol.presentation.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Handles one-time effects while the screen is visible. What is sent in between waits until it is. */
@Composable
fun <SideEffect> CollectSideEffect(
    sideEffect: Flow<SideEffect>,
    onSideEffect: suspend CoroutineScope.(effect: SideEffect) -> Unit
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val handle by rememberUpdatedState(onSideEffect)

    LaunchedEffect(sideEffect, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Without a dispatch in between, so that no effect is taken and then lost when the screen stops.
            withContext(Dispatchers.Main.immediate) {
                sideEffect.collect { handle(it) }
            }
        }
    }
}
