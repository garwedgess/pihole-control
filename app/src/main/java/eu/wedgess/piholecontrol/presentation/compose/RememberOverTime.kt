package eu.wedgess.piholecontrol.presentation.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

/**
 * What [evaluate] says now, for something that changes just because time passes. It is asked every second while the
 * screen is visible, and at once when the screen returns or [key] changes. Only another answer causes a recomposition.
 */
@Composable
fun <T> rememberOverTime(key: Any?, evaluate: () -> T): T {
    val currentEvaluate by rememberUpdatedState(evaluate)
    val answer = remember(key) { mutableStateOf(evaluate()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(answer, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                answer.value = currentEvaluate()
                delay(1.seconds)
            }
        }
    }
    return answer.value
}
