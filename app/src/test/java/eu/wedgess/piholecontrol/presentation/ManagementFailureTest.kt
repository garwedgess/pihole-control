package eu.wedgess.piholecontrol.presentation

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.ManagedPiHole
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.fakes.awaitFirst
import eu.wedgess.piholecontrol.fakes.awaitUntil
import eu.wedgess.piholecontrol.fakes.onMainThread
import eu.wedgess.piholecontrol.presentation.common.model.SelectionMode
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.diagnosis.DiagnosisContract
import eu.wedgess.piholecontrol.presentation.diagnosis.model.DiagnosisDialogType
import eu.wedgess.piholecontrol.presentation.diagnosis.viewmodel.DiagnosisViewModel
import eu.wedgess.piholecontrol.presentation.localdns.LocalDnsContract
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsDialogType
import eu.wedgess.piholecontrol.presentation.localdns.viewmodel.LocalDnsViewModel
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Local DNS and Diagnosis when a Pi-hole refuses, answers nothing, or has changed in the meantime. */
@RunWith(AndroidJUnit4::class)
class ManagementFailureTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val home get() = piHoles.home

    @Before
    fun giveHomeSomeItems() {
        home.hosts += listOf(HOST, OTHER_HOST)
        home.messages[1] = "first"
        home.messages[2] = "second"
    }

    @Test
    fun `records that cannot be loaded are not shown as an empty list, and can be loaded again`(): Unit = runBlocking {
        home.refuse("GET")
        val viewModel = piHoles.localDnsViewModel()
        viewModel.uiState.awaitFirst { it.recordsResult is UIResult.Error }

        home.answerNormally()
        viewModel.send(LocalDnsContract.Event.OnRetry)

        assertThat(viewModel.awaitRecords()).containsExactly(HOST, OTHER_HOST)
    }

    @Test
    fun `a record whose deletion was refused is reported and stays`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel()
        viewModel.awaitRecords()
        home.refuse("DELETE")
        viewModel.send(LocalDnsContract.Event.OnDeleteLocalDnsRecordClick(viewModel.record(HOST)))
        viewModel.send(LocalDnsContract.Event.OnDeleteLocalDnsRecordConfirmed)

        val effect = viewModel.sideEffect.awaitFirst() as LocalDnsContract.Effect.Toast.RecordDeleteFailed
        assertThat(effect.piHole).isEqualTo("Home")
        assertThat(viewModel.awaitRecords()).containsExactly(HOST, OTHER_HOST)
    }

    @Test
    fun `selected records that could not be deleted are counted`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel()
        viewModel.awaitRecords()
        listOf(HOST, OTHER_HOST).forEach {
            viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordLongClick(viewModel.record(it)))
        }
        viewModel.send(LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsClick)
        home.hosts.remove(OTHER_HOST)
        viewModel.send(LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst())
            .isEqualTo(LocalDnsContract.Effect.Toast.SelectedRecordsDeleteFailed("Home", failed = 1, selected = 2))
        assertThat(home.hosts).isEmpty()
        val named = viewModel.uiState.awaitFirst { it.dialogType is LocalDnsDialogType.SelectedRecordsNotDeleted }
        assertThat((named.dialogType as LocalDnsDialogType.SelectedRecordsNotDeleted).records)
            .containsExactly(OTHER_HOST)
    }

    @Test
    fun `a changed record whose original cannot be removed is not reported as changed`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel()
        viewModel.awaitRecords()
        viewModel.send(LocalDnsContract.Event.OnEditLocalDnsRecordClick(viewModel.record(HOST)))
        viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordIpAddressChanged("10.0.0.9"))
        home.refuse("DELETE")
        viewModel.send(LocalDnsContract.Event.OnRecordFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst())
            .isInstanceOf(LocalDnsContract.Effect.Toast.RecordUpdateFailed::class.java)
        viewModel.awaitNoDialog()
        assertThat(home.hosts).containsExactly(HOST, OTHER_HOST, "10.0.0.9 nas.home")
    }

    @Test
    fun `a record form that was closed while it was saved still reports its failure`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel()
        viewModel.awaitRecords()
        viewModel.send(LocalDnsContract.Event.OnAddLocalDnsRecordClick)
        viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordIpAddressChanged("10.0.0.9"))
        viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordDomainChanged("new.home"))
        val isClosed = CountDownLatch(1)
        home.refuse("PUT") { isClosed.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS) }
        viewModel.send(LocalDnsContract.Event.OnRecordFormConfirmed)
        awaitUntil { home.server.requests.any { it.startsWith("PUT") } }
        viewModel.send(LocalDnsContract.Event.OnDismissDialog)
        isClosed.countDown()

        val effect = viewModel.sideEffect.awaitFirst() as LocalDnsContract.Effect.Toast.RecordAddFailed
        assertThat(effect.piHole).isEqualTo("Home")
        viewModel.awaitNoDialog()
    }

    @Test
    fun `messages that cannot be loaded are not shown as an empty list, and can be loaded again`(): Unit = runBlocking {
        home.refuse("GET")
        val viewModel = piHoles.diagnosisViewModel()
        viewModel.uiState.awaitFirst { it.messagesResult is UIResult.Error }

        home.answerNormally()
        viewModel.send(DiagnosisContract.Event.OnRetry)

        assertThat(viewModel.awaitMessages().map { it.id }).containsExactly(1, 2)
    }

    @Test
    fun `messages whose dismissal has no answer are not reported as dismissed`(): Unit = runBlocking {
        val viewModel = piHoles.diagnosisViewModel()
        viewModel.awaitMessages().forEach { viewModel.send(DiagnosisContract.Event.OnDiagnosisMessageLongClick(it)) }
        viewModel.send(DiagnosisContract.Event.OnDismissSelectedDiagnosisMessagesClick)
        home.server.answerInstead = { if (it.method == "DELETE") FakePiHole.lostConnection() else null }
        viewModel.send(DiagnosisContract.Event.OnDismissSelectedDiagnosisMessagesConfirmed)

        val effect = viewModel.sideEffect.awaitFirst() as DiagnosisContract.Effect.Toast.MessageDismissFailed
        assertThat(effect.piHole).isEqualTo("Home")
        assertThat(home.server.requests.filter { it.startsWith("DELETE") }).hasSize(1)
        assertThat(viewModel.awaitMessages().map { it.id }).containsExactly(1, 2)
    }

    @Test
    fun `a message whose number means something else by now is not dismissed`(): Unit = runBlocking {
        val viewModel = piHoles.diagnosisViewModel()
        val seen = viewModel.awaitMessages().first()
        viewModel.send(DiagnosisContract.Event.OnDiagnosisMessageLongClick(seen.copy(plain = "what was there before")))
        viewModel.send(DiagnosisContract.Event.OnDismissSelectedDiagnosisMessagesClick)
        viewModel.send(DiagnosisContract.Event.OnDismissSelectedDiagnosisMessagesConfirmed)

        val effect = viewModel.sideEffect.awaitFirst() as DiagnosisContract.Effect.Toast.MessageDismissFailed
        assertThat(effect.reason).isEqualTo(UiText.StringResource(R.string.failure_list_changed))
        assertThat(home.server.requests.filter { it.startsWith("DELETE") }).isEmpty()
    }

    @Test
    fun `a failed refresh keeps the messages that are shown`(): Unit = runBlocking {
        val viewModel = piHoles.diagnosisViewModel()
        viewModel.awaitMessages()
        home.refuse("GET")
        viewModel.send(DiagnosisContract.Event.OnRefresh)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(DiagnosisContract.Effect.Toast.RefreshFailed)
        assertThat(viewModel.awaitMessages().map { it.id }).containsExactly(1, 2)
    }

    @Test
    fun `a tap selects while messages are being selected, and opens the details otherwise`(): Unit = runBlocking {
        val viewModel = piHoles.diagnosisViewModel()
        val (first, second) = viewModel.awaitMessages()
        viewModel.send(DiagnosisContract.Event.OnDiagnosisMessageLongClick(first))
        viewModel.send(DiagnosisContract.Event.OnDiagnosisMessageClick(second))
        viewModel.uiState.awaitFirst { it.selectionMode == SelectionMode.Active(setOf(first, second)) }

        listOf(first, second).forEach { viewModel.send(DiagnosisContract.Event.OnDiagnosisMessageClick(it)) }
        viewModel.uiState.awaitFirst { it.selectionMode == SelectionMode.Inactive }
        viewModel.send(DiagnosisContract.Event.OnDiagnosisMessageClick(first))

        viewModel.uiState.awaitFirst { it.dialogType == DiagnosisDialogType.ShowMessageDetails(first) }
    }

    private fun ManagedPiHole.refuse(method: String, beforeAnswering: () -> Unit = {}) {
        server.answerInstead = { request ->
            if (request.method == method) {
                beforeAnswering()
                json(500, """{"error":{"key":"internal_error","message":"Not possible","hint":null},"took":0.1}""")
            } else {
                null
            }
        }
    }

    private fun ManagedPiHole.answerNormally() {
        server.answerInstead = { null }
    }

    private suspend fun LocalDnsViewModel.send(event: LocalDnsContract.Event) = onMainThread { onEvent(event) }
    private suspend fun DiagnosisViewModel.send(event: DiagnosisContract.Event) = onMainThread { onEvent(event) }

    private suspend fun LocalDnsViewModel.awaitRecords() = uiState.awaitFirst { it.shownRecords().isNotEmpty() }
        .shownRecords().map { it.rawValue }

    private suspend fun LocalDnsViewModel.awaitNoDialog() =
        uiState.awaitFirst { it.dialogType == LocalDnsDialogType.None }

    private fun LocalDnsViewModel.record(rawValue: String) =
        uiState.value.shownRecords().single { it.rawValue == rawValue }

    private fun LocalDnsContract.UiState.shownRecords() = (recordsResult as? UIResult.Loaded)?.data.orEmpty()

    private suspend fun DiagnosisViewModel.awaitMessages() =
        uiState.awaitFirst { it.shownMessages().isNotEmpty() }.shownMessages()

    private fun DiagnosisContract.UiState.shownMessages() = (messagesResult as? UIResult.Loaded)?.data.orEmpty()

    private companion object {
        const val HOST = "10.0.0.1 nas.home"
        const val OTHER_HOST = "10.0.0.2 tv.home"
        const val MAX_WAIT_SECONDS = 20L
    }
}
