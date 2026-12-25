package eu.wedgess.piholecontrol.presentation

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.ALLOW
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.DENY
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.fakes.FakeFilterRules
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.ManagedPiHole
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.fakes.awaitFirst
import eu.wedgess.piholecontrol.fakes.awaitUntil
import eu.wedgess.piholecontrol.fakes.onMainThread
import eu.wedgess.piholecontrol.presentation.common.model.SelectionMode
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.diagnosis.DiagnosisContract
import eu.wedgess.piholecontrol.presentation.diagnosis.model.DiagnosisMessageInfo
import eu.wedgess.piholecontrol.presentation.diagnosis.viewmodel.DiagnosisViewModel
import eu.wedgess.piholecontrol.presentation.filters.FiltersContract
import eu.wedgess.piholecontrol.presentation.filters.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType.RuleForm
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.filters.tab.model.FilterRuleInfo
import eu.wedgess.piholecontrol.presentation.filters.viewmodel.FiltersViewModel
import eu.wedgess.piholecontrol.presentation.localdns.LocalDnsContract
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsDialogType
import eu.wedgess.piholecontrol.presentation.localdns.model.LocalDnsRecordInfo
import eu.wedgess.piholecontrol.presentation.localdns.viewmodel.LocalDnsViewModel
import eu.wedgess.piholecontrol.presentation.logs.LogsContract
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryInfo
import eu.wedgess.piholecontrol.utils.UiText
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PHC-029. Each action starts on Home, and Office is selected before it is confirmed. Both have the same rule, record
 * and message, so only the Pi-hole that receives the request tells whether the action went where the user meant it.
 */
@RunWith(AndroidJUnit4::class)
class ManagementOwnershipTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val home get() = piHoles.home
    private val office get() = piHoles.office

    @Before
    fun giveBothTheSameItems() = listOf(home, office).forEach {
        it.rules.store(DENY, RULE, OTHER_RULE)
        it.hosts += listOf(HOST, OTHER_HOST)
        it.messages[1] = "same number"
        it.messages[2] = "same number too"
    }

    // Filter rules

    @Test
    fun `a rule goes to the Pi-hole its form was opened for`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel().openFormToAdd()
        viewModel.send(FiltersContract.Event.OnFilterRuleDomainChanged("new.example"))
        viewModel.chooseGroups(1)
        viewModel.switchToOffice()
        viewModel.send(FiltersContract.Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(FiltersContract.Effect.Toast.RuleAdded("Home"))
        assertThat(home.groupsOf("new.example", ALLOW)).containsExactly(1)
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `a form opened after the switch belongs to the new Pi-hole`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel().openFormToAdd()
        viewModel.send(FiltersContract.Event.OnDismissDialog)
        piHoles.select(office)

        // The selection arrives on its own, so the form is opened again until it has.
        val form = viewModel.openFormToAddOn("Office")

        assertThat(form.groupNames()).containsExactly("Default", "Guests").inOrder()
    }

    @Test
    fun `editing a rule offers the groups of its own Pi-hole and changes it there`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel().openFormToAdd()
        val rule = home.shownRule()
        viewModel.switchToOffice()
        viewModel.send(FiltersContract.Event.OnEditFilterRuleClick(rule))

        assertThat(viewModel.awaitGroups().groupNames()).containsExactly("Default", "Kids").inOrder()
        viewModel.chooseGroups(1)
        viewModel.send(FiltersContract.Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(FiltersContract.Effect.Toast.RuleUpdated("Home"))
        assertThat(home.groupsOf(RULE)).containsExactly(1)
        assertThat(office.server.requests).isEmpty()
    }

    @Test
    fun `replacing a rule adds and removes on its own Pi-hole`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel().openFormToAdd()
        viewModel.send(FiltersContract.Event.OnEditFilterRuleClick(home.shownRule()))
        viewModel.awaitGroups()
        viewModel.send(FiltersContract.Event.OnFilterRuleDomainChanged("renamed.example"))
        viewModel.switchToOffice()
        viewModel.send(FiltersContract.Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(FiltersContract.Effect.Toast.RuleUpdated("Home"))
        assertThat(home.rules.domains(DENY)).containsExactly("renamed.example", OTHER_RULE)
        assertThat(office.server.requests).isEmpty()
    }

    @Test
    fun `selected rules are deleted on the Pi-hole they were selected on`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel()
        home.shownRules().forEach { viewModel.send(FiltersContract.Event.OnFilterRuleItemLongClick(it)) }
        viewModel.send(FiltersContract.Event.OnDeleteSelectedFilterRulesClick)
        piHoles.select(office)
        viewModel.uiState.awaitFirst { it.selectionMode == SelectionMode.Inactive }
        viewModel.send(FiltersContract.Event.OnDeleteSelectedFilterRulesConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst())
            .isEqualTo(FiltersContract.Effect.Toast.SelectedRulesRemoved("Home"))
        assertThat(home.rules.domains(DENY)).isEmpty()
        assertThat(office.server.requests).isEmpty()
    }

    @Test
    fun `selected rules that could not be deleted are counted and no longer selected`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel()
        home.shownRules().forEach { viewModel.send(FiltersContract.Event.OnFilterRuleItemLongClick(it)) }
        viewModel.send(FiltersContract.Event.OnDeleteSelectedFilterRulesClick)
        home.rules.remove(FakeFilterRules.Rule(DENY, RULE))
        viewModel.send(FiltersContract.Event.OnDeleteSelectedFilterRulesConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst())
            .isEqualTo(FiltersContract.Effect.Toast.SelectedRulesRemovalFailed("Home", failed = 1, selected = 2))
        assertThat(home.rules.domains(DENY)).isEmpty()
        assertThat(viewModel.uiState.value.selectionMode).isEqualTo(SelectionMode.Inactive)
        val named = viewModel.uiState.awaitFirst { it.dialogType is FilterDialogType.SelectedRulesNotDeleted }
        assertThat((named.dialogType as FilterDialogType.SelectedRulesNotDeleted).domains).containsExactly(RULE)
    }

    @Test
    fun `a form survives switching away and back, and still changes its own Pi-hole`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel().openFormToAdd()
        viewModel.send(FiltersContract.Event.OnFilterRuleDomainChanged("new.example"))
        viewModel.switchToOffice()
        piHoles.select(home)
        viewModel.send(FiltersContract.Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(FiltersContract.Effect.Toast.RuleAdded("Home"))
        assertThat(home.rules.domains(ALLOW)).containsExactly("new.example")
        assertThat(office.server.changes).isEmpty()
    }

    // A connection that is not what it was

    @Test
    fun `renaming the Pi-hole ends the selection, so nothing is counted twice`(): Unit = runBlocking {
        val filters = piHoles.filtersViewModel().openFormToAdd()
        filters.send(FiltersContract.Event.OnFilterRuleItemLongClick(home.shownRule()))
        val localDns = piHoles.localDnsViewModel().showRecordsOf(home)
        localDns.send(LocalDnsContract.Event.OnLocalDnsRecordLongClick(localDns.record()))
        val diagnosis = piHoles.diagnosisViewModel().showMessagesOf(home)
        diagnosis.send(DiagnosisContract.Event.OnDiagnosisMessageLongClick(diagnosis.messages().first()))

        piHoles.edit(home.connection.copy(name = "New name"))

        filters.uiState.awaitFirst { it.selectionMode == SelectionMode.Inactive }
        localDns.uiState.awaitFirst { it.selectionMode == SelectionMode.Inactive }
        diagnosis.uiState.awaitFirst { it.selectionMode == SelectionMode.Inactive }
        Unit
    }

    @Test
    fun `nothing is sent when the connection was removed before confirming`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel().openFormToAdd()
        viewModel.send(FiltersContract.Event.OnFilterRuleDomainChanged("new.example"))
        piHoles.select(office)
        piHoles.connections.deleteById(home.connection.id)
        viewModel.send(FiltersContract.Event.OnRuleFormConfirmed)

        assertThat(viewModel.awaitProblem().draft.domain).isEqualTo("new.example")
        assertThat(home.server.changes).isEmpty()
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `nothing is sent when the connection was only marked as removed`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel()
        viewModel.send(FiltersContract.Event.OnDeleteFilterRuleClick(home.shownRule()))
        piHoles.connections.markForDeletion(home.connection.id)
        viewModel.send(FiltersContract.Event.OnDeleteFilterRuleConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst())
            .isInstanceOf(FiltersContract.Effect.Toast.RuleRemovalFailed::class.java)
        assertThat(home.server.changes).isEmpty()
    }

    @Test
    fun `a connection that was edited to another address receives nothing from an old form`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel()
        viewModel.send(FiltersContract.Event.OnEditFilterRuleClick(home.shownRule()))
        viewModel.awaitGroups()
        viewModel.send(FiltersContract.Event.OnFilterRuleEnabledChanged(false))
        piHoles.edit(home.connection.copy(port = office.connection.port))
        viewModel.send(FiltersContract.Event.OnRuleFormConfirmed)

        assertThat(viewModel.awaitProblem().draft.enabled).isFalse()
        assertThat(home.server.changes).isEmpty()
        assertThat(office.server.requests).isEmpty()
    }

    @Test
    fun `a renewed session keeps the Pi-hole of the form`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel().openFormToAdd()
        viewModel.send(FiltersContract.Event.OnFilterRuleDomainChanged("new.example"))
        viewModel.switchToOffice()
        home.server.expireSession()
        viewModel.send(FiltersContract.Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(FiltersContract.Effect.Toast.RuleAdded("Home"))
        assertThat(home.server.signIns.get()).isEqualTo(1)
        assertThat(home.rules.domains(ALLOW)).containsExactly("new.example")
        assertThat(office.server.changes).isEmpty()
    }

    // Query log

    @Test
    fun `a logged domain is added on the Pi-hole that logged it`(): Unit = runBlocking {
        val viewModel = piHoles.logsViewModel()
        piHoles.select(office)
        onMainThread { viewModel.onEvent(LogsContract.Event.AddToBlockList(home.loggedDomain())) }

        assertThat(viewModel.sideEffect.awaitFirst())
            .isEqualTo(LogsContract.Effect.Snackbar.DomainAddedToBlockList("Home"))
        assertThat(home.groupsOf("logged.example")).containsExactly(0)
        assertThat(office.server.requests).isEmpty()
    }

    @Test
    fun `a logged domain is not added to a Default group that is off`(): Unit = runBlocking {
        home.addGroup(0, "Default", isEnabled = false)
        val viewModel = piHoles.logsViewModel()
        onMainThread { viewModel.onEvent(LogsContract.Event.AddToAllowList(home.loggedDomain())) }

        val effect = viewModel.sideEffect.awaitFirst() as LogsContract.Effect.Snackbar.AddDomainToAllowListFailed
        assertThat(effect.reason).isEqualTo(UiText.StringResource(R.string.failure_default_group_off))
        assertThat(home.server.changes).isEmpty()
    }

    // Local DNS

    @Test
    fun `a Local DNS record goes to the Pi-hole its form was opened for`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel().showRecordsOf(home)
        viewModel.send(LocalDnsContract.Event.OnAddLocalDnsRecordClick)
        viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordIpAddressChanged("10.0.0.9"))
        viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordDomainChanged("new.home"))
        piHoles.select(office)
        viewModel.showRecordsOf(office)
        viewModel.send(LocalDnsContract.Event.OnRecordFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(LocalDnsContract.Effect.Toast.RecordAdded("Home"))
        assertThat(home.hosts).contains("10.0.0.9 new.home")
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `a Local DNS record is changed on the Pi-hole it was read from`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel().showRecordsOf(home)
        viewModel.send(LocalDnsContract.Event.OnEditLocalDnsRecordClick(viewModel.record()))
        viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordIpAddressChanged("10.0.0.9"))
        piHoles.select(office)
        viewModel.showRecordsOf(office)
        viewModel.send(LocalDnsContract.Event.OnRecordFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(LocalDnsContract.Effect.Toast.RecordUpdated("Home"))
        assertThat(home.hosts).containsExactly("10.0.0.9 nas.home", OTHER_HOST)
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `a Local DNS record is deleted once on the Pi-hole it was read from`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel().showRecordsOf(home)
        viewModel.send(LocalDnsContract.Event.OnDeleteLocalDnsRecordClick(viewModel.record()))
        piHoles.select(office)
        viewModel.showRecordsOf(office)
        repeat(2) { viewModel.send(LocalDnsContract.Event.OnDeleteLocalDnsRecordConfirmed) }

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(LocalDnsContract.Effect.Toast.RecordDeleted("Home"))
        assertThat(home.hosts).containsExactly(OTHER_HOST)
        assertThat(home.server.changes).hasSize(1)
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `selected Local DNS records are deleted on the Pi-hole they were selected on`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel().showRecordsOf(home)
        viewModel.records().forEach { viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordLongClick(it)) }
        viewModel.send(LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsClick)
        piHoles.select(office)
        viewModel.showRecordsOf(office)
        viewModel.send(LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst())
            .isEqualTo(LocalDnsContract.Effect.Toast.SelectedRecordsDeleted("Home"))
        assertThat(home.hosts).isEmpty()
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `a failure keeps what was typed for a Local DNS record`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel().showRecordsOf(home)
        viewModel.send(LocalDnsContract.Event.OnAddLocalDnsRecordClick)
        viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordIpAddressChanged("10.0.0.9"))
        viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordDomainChanged("new.home"))
        home.server.answerInstead = { if (it.method == "PUT") FakePiHole.lostConnection() else null }
        viewModel.send(LocalDnsContract.Event.OnRecordFormConfirmed)

        val form = viewModel.uiState.awaitFirst { (it.dialogType as? LocalDnsDialogType.RecordForm)?.problem != null }
            .dialogType as LocalDnsDialogType.RecordForm
        assertThat(form.draft.domain).isEqualTo("new.home")
        assertThat(form.canConfirm).isTrue()
    }

    // Diagnosis

    @Test
    fun `a diagnosis message is dismissed on the Pi-hole that reported it`(): Unit = runBlocking {
        val viewModel = piHoles.diagnosisViewModel().showMessagesOf(home)
        viewModel.send(DiagnosisContract.Event.OnDismissDiagnosisMessageClick(viewModel.messages().first()))
        piHoles.select(office)
        viewModel.showMessagesOf(office)
        repeat(2) { viewModel.send(DiagnosisContract.Event.OnDismissDiagnosisMessageConfirmed) }

        assertThat(viewModel.sideEffect.awaitFirst())
            .isEqualTo(DiagnosisContract.Effect.Toast.MessageDismissed("Home"))
        assertThat(home.messages.keys).containsExactly(2)
        assertThat(home.server.changes).hasSize(1)
        assertThat(office.messages.keys).containsExactly(1, 2)
    }

    @Test
    fun `selected diagnosis messages are dismissed on the Pi-hole that reported them`(): Unit = runBlocking {
        val viewModel = piHoles.diagnosisViewModel().showMessagesOf(home)
        viewModel.messages().forEach { viewModel.send(DiagnosisContract.Event.OnDiagnosisMessageLongClick(it)) }
        viewModel.send(DiagnosisContract.Event.OnDismissSelectedDiagnosisMessagesClick)
        piHoles.select(office)
        viewModel.showMessagesOf(office)
        viewModel.send(DiagnosisContract.Event.OnDismissSelectedDiagnosisMessagesConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst())
            .isEqualTo(DiagnosisContract.Effect.Toast.MessageDismissed("Home"))
        assertThat(home.messages).isEmpty()
        assertThat(office.messages.keys).containsExactly(1, 2)
    }

    // What is on the screen after a switch (PHC-015)

    @Test
    fun `records and selection of the previous Pi-hole disappear before the new one answers`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel().showRecordsOf(home)
        viewModel.send(LocalDnsContract.Event.OnLocalDnsRecordLongClick(viewModel.record()))
        office.hosts.clear()
        office.hold("/hosts")
        piHoles.select(office)

        val stateWhileWaiting = viewModel.uiState.awaitFirst { it.recordsResult is UIResult.Loading }
        assertThat(stateWhileWaiting.selectionMode).isEqualTo(SelectionMode.Inactive)
        office.release()
        viewModel.uiState.awaitFirst { it.recordsResult is UIResult.Empty }
        Unit
    }

    @Test
    fun `a late answer of the previous Pi-hole does not replace the records of the new one`(): Unit = runBlocking {
        home.hold("/hosts")
        val viewModel = piHoles.localDnsViewModel()
        val screen = launch { viewModel.uiState.collect {} }
        awaitUntil { home.server.requests.isNotEmpty() }
        office.hosts.remove(OTHER_HOST)
        piHoles.select(office)
        viewModel.showRecordsOf(office)
        home.release()
        // The next answer of Office can only be shown after a late one of Home would have been.
        office.hosts += "10.0.0.8 later.office"
        viewModel.send(LocalDnsContract.Event.OnRefresh)

        val records = viewModel.uiState.awaitFirst { state -> state.shownRecords().any { it.domain == "later.office" } }
        assertThat(records.shownRecords().map { it.connection.name }.distinct()).containsExactly("Office")
        screen.cancel()
    }

    @Test
    fun `messages and selection of the previous Pi-hole disappear before the new one answers`(): Unit = runBlocking {
        val viewModel = piHoles.diagnosisViewModel().showMessagesOf(home)
        viewModel.send(DiagnosisContract.Event.OnDiagnosisMessageLongClick(viewModel.messages().first()))
        office.hold("/messages")
        piHoles.select(office)

        val stateWhileWaiting = viewModel.uiState.awaitFirst { it.messagesResult is UIResult.Loading }
        assertThat(stateWhileWaiting.selectionMode).isEqualTo(SelectionMode.Inactive)
        office.release()
        viewModel.showMessagesOf(office)
        Unit
    }

    private suspend fun FiltersViewModel.send(event: FiltersContract.Event) = onMainThread { onEvent(event) }
    private suspend fun LocalDnsViewModel.send(event: LocalDnsContract.Event) = onMainThread { onEvent(event) }
    private suspend fun DiagnosisViewModel.send(event: DiagnosisContract.Event) = onMainThread { onEvent(event) }

    /** Waits until this ViewModel, which knows that Home is selected, has seen the switch: a selection ends then. */
    private suspend fun FiltersViewModel.switchToOffice() {
        send(FiltersContract.Event.OnFilterRuleItemLongClick(home.shownRule()))
        piHoles.select(office)
        uiState.awaitFirst { it.selectionMode == SelectionMode.Inactive }
    }

    private suspend fun FiltersViewModel.openFormToAdd() = apply { openFormToAddOn("Home") }

    private suspend fun FiltersViewModel.openFormToAddOn(piHole: String): RuleForm {
        awaitUntil {
            send(FiltersContract.Event.AddFilterRuleClick)
            (uiState.value.dialogType as? RuleForm)?.connection?.name == piHole
        }
        return awaitGroups()
    }

    private suspend fun FiltersViewModel.awaitGroups() =
        uiState.awaitFirst { (it.dialogType as? RuleForm)?.groups is RuleGroups.Loaded }.dialogType as RuleForm

    private suspend fun FiltersViewModel.awaitProblem() =
        uiState.awaitFirst { (it.dialogType as? RuleForm)?.problem != null }.dialogType as RuleForm

    private suspend fun FiltersViewModel.chooseGroups(vararg ids: Int) {
        val groups = (awaitGroups().groups as RuleGroups.Loaded).groups.filter { it.id in ids }.toSet()
        send(FiltersContract.Event.OnFilterRuleGroupsChanged(groups))
    }

    private fun RuleForm.groupNames() = (groups as RuleGroups.Loaded).groups.map { it.name }

    private suspend fun ManagedPiHole.shownRules(): List<FilterRuleInfo> =
        piHoles.rulesOf(this, FilterRuleTypeEntity.DENY).map { it.toInfo() }

    private suspend fun ManagedPiHole.shownRule() = shownRules().single { it.domain == RULE }

    private fun ManagedPiHole.groupsOf(domain: String, type: PiHoleFilterRuleType = DENY) =
        rules.stored.getValue(FakeFilterRules.Rule(type, domain)).groups

    private fun ManagedPiHole.loggedDomain(): LogEntryInfo {
        val loggedOn = connection
        return mockk {
            every { connection } returns loggedOn
            every { domain } returns "logged.example"
        }
    }

    private suspend fun LocalDnsViewModel.showRecordsOf(piHole: ManagedPiHole) = apply {
        uiState.awaitFirst { state -> state.shownRecords().any { it.connection.id == piHole.connection.id } }
    }

    private fun LocalDnsContract.UiState.shownRecords() = (recordsResult as? UIResult.Loaded)?.data.orEmpty()
    private fun LocalDnsViewModel.records(): List<LocalDnsRecordInfo> = uiState.value.shownRecords()
    private fun LocalDnsViewModel.record() = records().single { it.rawValue == HOST }

    private suspend fun DiagnosisViewModel.showMessagesOf(piHole: ManagedPiHole) = apply {
        uiState.awaitFirst { state -> state.shownMessages().any { it.connection.id == piHole.connection.id } }
    }

    private fun DiagnosisContract.UiState.shownMessages() = (messagesResult as? UIResult.Loaded)?.data.orEmpty()
    private fun DiagnosisViewModel.messages(): List<DiagnosisMessageInfo> = uiState.value.shownMessages()

    private companion object {
        const val RULE = "ads.example"
        const val OTHER_RULE = "tracker.example"
        const val HOST = "10.0.0.1 nas.home"
        const val OTHER_HOST = "10.0.0.2 tv.home"
    }
}
