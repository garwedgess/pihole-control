package eu.wedgess.piholecontrol.presentation.logs.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.MainDispatcherRule
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LogsRequest
import eu.wedgess.piholecontrol.domain.model.QueryLog
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.repository.LogsRepository
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.logs.FetchLogFilterSuggestionsUseCase
import eu.wedgess.piholecontrol.domain.usecases.logs.FetchLogsUseCase
import eu.wedgess.piholecontrol.initThreeTen
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.logs.LogsContract
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.UUID

/** A client filter belongs to the Pi-hole it was chosen on, also while the log is not on screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class LogsFilterOwnershipTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val home = ConnectionEntity.default.copy(id = UUID.randomUUID())
    private val office = ConnectionEntity.default.copy(id = UUID.randomUUID())
    private val selected = MutableStateFlow(Result.success(home))
    private val observeActiveUser = mockk<ObserveActiveUserUseCase> {
        every { this@mockk() } returns selected
    }
    private val asked = mutableListOf<Pair<ConnectionEntity, LogsRequest>>()
    private val saved = SavedStateHandle()

    @Before
    fun setUp() = initThreeTen()

    @Test
    fun `a client chosen on one Pi-hole is not asked of another that was selected meanwhile`() = runTest {
        val viewModel = logs()
        val visit = show(viewModel)
        viewModel.onEvent(LogsContract.Event.OnClientIpFilterChanged("10.0.0.5"))
        runCurrent()
        leave(visit)

        selected.value = Result.success(office)
        runCurrent()
        show(viewModel)

        assertThat(asked.last().first).isEqualTo(office)
        assertThat(asked.last().second.clientIp).isEqualTo("ALL")
    }

    @Test
    fun `a client chosen on one Pi-hole is not restored for another`() = runTest {
        val viewModel = logs()
        val visit = show(viewModel)
        viewModel.onEvent(LogsContract.Event.OnClientIpFilterChanged("10.0.0.5"))
        runCurrent()
        leave(visit)

        selected.value = Result.success(office)
        runCurrent()
        val restored = logs()

        assertThat(restored.bottomSheetUiState.value.selectedClientIp).isEqualTo("ALL")
    }

    @Test
    fun `renaming the selected Pi-hole keeps its client filter`() = runTest {
        val viewModel = logs()
        show(viewModel)
        viewModel.onEvent(LogsContract.Event.OnClientIpFilterChanged("10.0.0.5"))
        runCurrent()

        selected.value = Result.success(home.copy(name = "Attic"))
        runCurrent()

        assertThat(viewModel.bottomSheetUiState.value.selectedClientIp).isEqualTo("10.0.0.5")
    }

    @Test
    fun `reaching the same Pi-hole in another way drops the client filter`() = runTest {
        val viewModel = logs()
        show(viewModel)
        viewModel.onEvent(LogsContract.Event.OnClientIpFilterChanged("10.0.0.5"))
        runCurrent()

        selected.value = Result.success(home.copy(host = "other.invalid"))
        runCurrent()

        assertThat(viewModel.bottomSheetUiState.value.selectedClientIp).isEqualTo("ALL")
    }

    private fun TestScope.logs(): LogsViewModel {
        val fetchLogs = mockk<FetchLogsUseCase> {
            val request = slot<LogsRequest>()
            every { this@mockk(capture(request), any()) } answers {
                val wanted = request.captured
                flow {
                    asked += selected.value.getOrThrow() to wanted
                    emit(Refreshed<QueryLog>())
                }
            }
        }
        val repository = mockk<LogsRepository> {
            coEvery { fetchLogFilterSuggestions(any()) } returns Result.failure(IllegalStateException("not needed"))
        }
        return LogsViewModel(
            fetchLogs,
            FetchLogFilterSuggestionsUseCase(repository, observeActiveUser),
            mockk(),
            ConfirmedChanges(),
            observeActiveUser,
            saved
        ).also { runCurrent() }
    }

    private fun TestScope.show(viewModel: LogsViewModel): Job =
        backgroundScope.launch { viewModel.uiResult.collect {} }.also { runCurrent() }

    /** Long enough for the screen's work to be stopped. */
    private fun TestScope.leave(visit: Job) {
        visit.cancel()
        advanceTimeBy(6_000)
        runCurrent()
    }
}
