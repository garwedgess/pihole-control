package eu.wedgess.piholecontrol.presentation.compose

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SelectedPiHoleStateTest {

    private val home = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Home", host = "a.test")
    private val office = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Office", host = "b.test")
    private val selected = MutableStateFlow(Result.success(home))
    private var reads = 0

    /** Every answer takes a second, and says which Pi-hole and which address it is from. */
    private val content = selected.flatMapLatest { result ->
        flow {
            delay(1.seconds)
            reads++
            emit(result.getOrNull()?.let { "${it.name} at ${it.host}" } ?: "no Pi-hole")
        }
    }

    @Test
    fun `a switch while the screen is gone leaves nothing of the previous Pi-hole`() = stateTest { state ->
        watchUntilAnswered(state).cancel()
        leave()

        select(office)

        assertThat(state.value).isEqualTo(LOADING)
    }

    @Test
    fun `the new Pi-hole appears once it has answered`() = stateTest { state ->
        watchUntilAnswered(state).cancel()
        leave()
        select(office)

        watch(state)
        assertThat(state.value).isEqualTo(LOADING)
        advanceTimeBy(1.1.seconds)

        assertThat(state.value).isEqualTo("Office at b.test")
    }

    @Test
    fun `switching there and back shows nothing old`() = stateTest { state ->
        watchUntilAnswered(state).cancel()
        leave()

        select(office)
        select(home)

        assertThat(state.value).isEqualTo(LOADING)
    }

    @Test
    fun `without a switch the screen comes back as it was, at once`() = stateTest { state ->
        watchUntilAnswered(state).cancel()
        leave()

        watch(state)

        assertThat(state.value).isEqualTo("Home at a.test")
    }

    @Test
    fun `nothing is read while nobody watches`() = stateTest { state ->
        watchUntilAnswered(state).cancel()
        leave()
        val readsSoFar = reads

        select(office)
        advanceTimeBy(60.seconds)

        assertThat(reads).isEqualTo(readsSoFar)
    }

    @Test
    fun `a switch just after the screen is gone is followed, not forgotten over`() = stateTest { state ->
        watchUntilAnswered(state).cancel()
        advanceTimeBy(1.seconds)

        select(office)
        advanceTimeBy(1.1.seconds)

        assertThat(state.value).isEqualTo("Office at b.test")
    }

    @Test
    fun `an edit that leads elsewhere forgets what was shown`() = stateTest { state ->
        watchUntilAnswered(state).cancel()
        leave()

        select(home.copy(host = "moved.test"))

        assertThat(state.value).isEqualTo(LOADING)
    }

    @Test
    fun `a new name alone keeps what was shown`() = stateTest { state ->
        watchUntilAnswered(state).cancel()
        leave()

        select(home.copy(name = "Renamed"))

        assertThat(state.value).isEqualTo("Home at a.test")
    }

    @Test
    fun `removing the selected connection forgets what was shown`() = stateTest { state ->
        watchUntilAnswered(state).cancel()
        leave()

        selected.value = Result.failure(NoSuchElementException())
        runCurrent()

        assertThat(state.value).isEqualTo(LOADING)
    }

    private fun stateTest(test: TestScope.(StateFlow<String>) -> Unit) = runTest {
        test(content.stateOfSelectedPiHole(backgroundScope, selected, LOADING))
    }

    private fun TestScope.watch(state: StateFlow<String>): Job {
        val watcher = backgroundScope.launch { state.collect {} }
        runCurrent()
        return watcher
    }

    private fun TestScope.watchUntilAnswered(state: StateFlow<String>): Job = watch(state).also {
        advanceTimeBy(1.1.seconds)
        assertThat(state.value).isEqualTo("Home at a.test")
    }

    /** Longer than the content is read for nobody. */
    private fun TestScope.leave() = advanceTimeBy(10.seconds)

    private fun TestScope.select(connection: ConnectionEntity) {
        selected.value = Result.success(connection)
        runCurrent()
    }

    private companion object {
        const val LOADING = "loading"
    }
}
