package eu.wedgess.piholecontrol.presentation.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** One-time messages of a ViewModel: each one arrives once, and only while its screen can be seen. */
@RunWith(RobolectricTestRunner::class)
class SideEffectDeliveryTest {

    @get:Rule
    val compose = createComposeRule()

    private val effects = SideEffectViewModelImpl<String>()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val received = mutableListOf<String>()
    private val screen = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    @Test
    fun `messages sent before the screen could take them all arrive, in order`() {
        emit("first", "second", "third")

        show(Lifecycle.State.RESUMED)

        assertThat(received).containsExactly("first", "second", "third").inOrder()
    }

    @Test
    fun `a screen that is not visible takes nothing, and gets it on return`() {
        show(Lifecycle.State.CREATED)

        emit("while away")
        assertThat(received).isEmpty()

        moveTo(Lifecycle.State.RESUMED)
        assertThat(received).containsExactly("while away")
    }

    @Test
    fun `nothing arrives a second time when the screen comes back`() {
        show(Lifecycle.State.RESUMED)
        emit("once")

        moveTo(Lifecycle.State.CREATED)
        moveTo(Lifecycle.State.RESUMED)

        assertThat(received).containsExactly("once")
    }

    private fun emit(vararg messages: String) {
        compose.runOnIdle { with(effects) { messages.forEach { scope.emitSideEffect(it) } } }
        compose.waitForIdle()
    }

    private fun show(state: Lifecycle.State) {
        compose.runOnUiThread { screen.lifecycle.currentState = state }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                CollectSideEffect(effects.sideEffect) { received += it }
            }
        }
        compose.waitForIdle()
    }

    private fun moveTo(state: Lifecycle.State) {
        compose.runOnIdle { screen.lifecycle.currentState = state }
        compose.waitForIdle()
    }
}
