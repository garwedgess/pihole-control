package eu.wedgess.piholecontrol.presentation

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.fakes.awaitFirst
import eu.wedgess.piholecontrol.fakes.awaitUntil
import eu.wedgess.piholecontrol.fakes.onMainThread
import eu.wedgess.piholecontrol.presentation.compose.FreshnessNote
import eu.wedgess.piholecontrol.presentation.compose.RefreshStatus
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.diagnosis.DiagnosisContract
import eu.wedgess.piholecontrol.presentation.localdns.LocalDnsContract
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** PHC-015. Local DNS and Diagnosis are read when they open and when the user asks, so their data can get old. */
@RunWith(AndroidJUnit4::class)
class RefreshOnRequestTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val home get() = piHoles.home

    private val <T> UIResult<T>.refreshStatus: RefreshStatus?
        get() = (this as? UIResult.Loaded)?.refreshStatus ?: (this as? UIResult.Empty)?.refreshStatus

    /** Loads, gets old, fails to refresh and recovers. */
    private suspend fun assertAgeIsTold(result: Flow<UIResult<*>>, refresh: () -> Unit) {
        val status = result.map { it.refreshStatus }
        val first = requireNotNull(status.awaitFirst { it != null })
        assertThat(first.toNote()).isNull()
        piHoles.timeSource += 29.seconds
        assertThat(first.toNote()).isNull()
        piHoles.timeSource += 91.seconds
        assertThat(first.toNote()).isEqualTo(FreshnessNote(isWarning = false, minutesSinceUpdate = 2))

        home.server.answerInstead = { json(500, "{}") }
        onMainThread(refresh)
        val failed = requireNotNull(status.awaitFirst { it?.hasFailed == true })
        assertThat(failed.toNote()).isEqualTo(FreshnessNote(isWarning = true, minutesSinceUpdate = 2))

        piHoles.timeSource += 3.minutes
        home.server.answerInstead = { null }
        onMainThread(failed.onRetry)
        val recovered = requireNotNull(status.awaitFirst { it?.hasFailed == false })
        assertThat(recovered.toNote()).isNull()
    }

    /** The first load is slow, and the user adds something or pulls down before it is done. */
    private suspend fun assertEndsWithAnError(path: String, result: Flow<UIResult<*>>, refresh: () -> Unit) {
        home.hold(path)
        coroutineScope {
            val shown = launch { result.collect {} }
            awaitUntil { home.server.requests.any { path in it } }
            home.server.answerInstead = { json(500, "{}") }
            onMainThread(refresh)

            result.awaitFirst { it is UIResult.Error }
            shown.cancel()
        }
    }

    @Test
    fun `a refresh that fails before anything was loaded does not leave Local DNS loading`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel()

        assertEndsWithAnError("/api/config/dns/hosts", viewModel.uiState.map { it.recordsResult }) {
            viewModel.onEvent(LocalDnsContract.Event.OnRefresh)
        }
    }

    @Test
    fun `a refresh that fails before anything was loaded does not leave Diagnosis loading`(): Unit = runBlocking {
        val viewModel = piHoles.diagnosisViewModel()

        assertEndsWithAnError("/api/info/messages", viewModel.uiState.map { it.messagesResult }) {
            viewModel.onEvent(DiagnosisContract.Event.OnRefresh)
        }
    }

    @Test
    fun `Local DNS records say how old they are`(): Unit = runBlocking {
        home.hosts += "192.0.2.1 one.example"
        val viewModel = piHoles.localDnsViewModel()

        assertAgeIsTold(viewModel.uiState.map { it.recordsResult }) {
            viewModel.onEvent(LocalDnsContract.Event.OnRefresh)
        }
        viewModel.uiState.awaitFirst { it.recordsResult is UIResult.Loaded }
    }

    @Test
    fun `an empty list of diagnosis messages says how old it is`(): Unit = runBlocking {
        val viewModel = piHoles.diagnosisViewModel()

        assertAgeIsTold(viewModel.uiState.map { it.messagesResult }) {
            viewModel.onEvent(DiagnosisContract.Event.OnRefresh)
        }
        viewModel.uiState.awaitFirst { it.messagesResult is UIResult.Empty }
    }
}
