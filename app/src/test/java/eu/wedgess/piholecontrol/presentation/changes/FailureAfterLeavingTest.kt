package eu.wedgess.piholecontrol.presentation.changes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.DENY
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.fakes.awaitFirst
import eu.wedgess.piholecontrol.fakes.awaitUntil
import eu.wedgess.piholecontrol.fakes.onMainThread
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.diagnosis.DiagnosisContract
import eu.wedgess.piholecontrol.presentation.filters.FiltersContract
import eu.wedgess.piholecontrol.presentation.filters.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract
import eu.wedgess.piholecontrol.presentation.lists.ListsContract
import eu.wedgess.piholecontrol.presentation.localdns.LocalDnsContract
import eu.wedgess.piholecontrol.presentation.logs.LogsContract
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryInfo
import eu.wedgess.piholecontrol.utils.UiText
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Each kind of confirmed change that fails when its screen is gone says what failed. */
@RunWith(AndroidJUnit4::class)
class FailureAfterLeavingTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val home get() = piHoles.home

    private companion object {
        const val MAX_WAIT_SECONDS = 20L
        const val ADDRESS = "https://lists.example/block"
        const val FIRST_HOST = "10.0.0.1 one.home"
        const val SECOND_HOST = "10.0.0.2 two.home"
    }

    @Test
    fun `a group form`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel()
        viewModel.uiState.awaitFirst { it.groups is UIResult.Loaded }
        onMainThread { viewModel.onEvent(GroupsContract.Event.OnAddClick) }
        onMainThread { viewModel.onEvent(GroupsContract.Event.OnNameChanged("Visitors")) }

        val told = toldAfterLeaving(viewModel, "POST") { viewModel.onEvent(GroupsContract.Event.OnFormConfirmed) }

        assertThat(told).isEqualTo(R.string.groups_toast_save_failed)
    }

    @Test
    fun `a group deletion`(): Unit = runBlocking {
        home.groups.add(5, "Shared")
        val viewModel = piHoles.groupsViewModel()
        val shown = viewModel.uiState.awaitFirst { it.groups is UIResult.Loaded }
        val shared = (shown.groups as UIResult.Loaded).data.items.single { it.name == "Shared" }
        onMainThread { viewModel.onEvent(GroupsContract.Event.OnGroupClick(shared)) }
        onMainThread { viewModel.onEvent(GroupsContract.Event.OnDeleteClick) }

        val told = toldAfterLeaving(viewModel, "DELETE") { viewModel.onEvent(GroupsContract.Event.OnDeleteConfirmed) }

        assertThat(told).isEqualTo(R.string.groups_toast_delete_failed)
    }

    @Test
    fun `a list switch`(): Unit = runBlocking {
        val (viewModel, list) = shownList()

        val told = toldAfterLeaving(viewModel, "PUT") {
            viewModel.onEvent(ListsContract.Event.OnSwitch(list, enabled = false))
        }

        assertThat(told).isEqualTo(R.string.lists_toast_change_failed)
    }

    @Test
    fun `a list form`(): Unit = runBlocking {
        val (viewModel, list) = shownList()
        onMainThread { viewModel.onEvent(ListsContract.Event.OnListClick(list)) }
        onMainThread { viewModel.onEvent(ListsContract.Event.OnCommentChanged("ads")) }
        viewModel.uiState.awaitFirst { (it.dialog as? ListsContract.Dialog.Form)?.canConfirm == true }

        val told = toldAfterLeaving(viewModel, "PUT") { viewModel.onEvent(ListsContract.Event.OnFormConfirmed) }

        assertThat(told).isEqualTo(R.string.lists_toast_save_failed)
    }

    @Test
    fun `a list deletion`(): Unit = runBlocking {
        val (viewModel, list) = shownList()
        onMainThread { viewModel.onEvent(ListsContract.Event.OnListClick(list)) }
        onMainThread { viewModel.onEvent(ListsContract.Event.OnDeleteClick) }

        val told = toldAfterLeaving(viewModel, "DELETE") { viewModel.onEvent(ListsContract.Event.OnDeleteConfirmed) }

        assertThat(told).isEqualTo(R.string.lists_toast_delete_failed)
    }

    @Test
    fun `a new Local DNS record`(): Unit = runBlocking {
        val viewModel = piHoles.localDnsViewModel()
        viewModel.uiState.awaitFirst { it.recordsResult !is UIResult.Loading }
        onMainThread { viewModel.onEvent(LocalDnsContract.Event.OnAddLocalDnsRecordClick) }
        onMainThread { viewModel.onEvent(LocalDnsContract.Event.OnLocalDnsRecordIpAddressChanged("10.0.0.9")) }
        onMainThread { viewModel.onEvent(LocalDnsContract.Event.OnLocalDnsRecordDomainChanged("new.home")) }

        val told = toldAfterLeaving(viewModel, "PUT") {
            viewModel.onEvent(LocalDnsContract.Event.OnRecordFormConfirmed)
        }

        assertThat(told).isEqualTo(R.string.local_dns_toast_record_add_failed)
    }

    @Test
    fun `a Local DNS record deletion`(): Unit = runBlocking {
        home.hosts += FIRST_HOST
        val viewModel = piHoles.localDnsViewModel()
        val shown = viewModel.uiState.awaitFirst { (it.recordsResult as? UIResult.Loaded)?.data?.isNotEmpty() == true }
        val record = (shown.recordsResult as UIResult.Loaded).data.single()
        onMainThread { viewModel.onEvent(LocalDnsContract.Event.OnDeleteLocalDnsRecordClick(record)) }

        val told = toldAfterLeaving(viewModel, "DELETE") {
            viewModel.onEvent(LocalDnsContract.Event.OnDeleteLocalDnsRecordConfirmed)
        }

        assertThat(told).isEqualTo(R.string.local_dns_toast_record_delete_failed)
    }

    @Test
    fun `selected Local DNS records`(): Unit = runBlocking {
        home.hosts += listOf(FIRST_HOST, SECOND_HOST)
        val viewModel = piHoles.localDnsViewModel()
        val shown = viewModel.uiState.awaitFirst { (it.recordsResult as? UIResult.Loaded)?.data?.isNotEmpty() == true }
        (shown.recordsResult as UIResult.Loaded).data.forEach {
            onMainThread { viewModel.onEvent(LocalDnsContract.Event.OnLocalDnsRecordLongClick(it)) }
        }
        onMainThread { viewModel.onEvent(LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsClick) }

        val told = toldAfterLeaving(viewModel, "DELETE") {
            viewModel.onEvent(LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsConfirmed)
        }

        assertThat(told).isEqualTo(R.string.local_dns_toast_selected_records_delete_failed)
    }

    @Test
    fun `a diagnosis message dismissal`(): Unit = runBlocking {
        home.messages[1] = "first"
        val viewModel = piHoles.diagnosisViewModel()
        val shown = viewModel.uiState.awaitFirst { (it.messagesResult as? UIResult.Loaded)?.data?.isNotEmpty() == true }
        val message = (shown.messagesResult as UIResult.Loaded).data.single()
        onMainThread { viewModel.onEvent(DiagnosisContract.Event.OnDismissDiagnosisMessageClick(message)) }

        val told = toldAfterLeaving(viewModel, "DELETE") {
            viewModel.onEvent(DiagnosisContract.Event.OnDismissDiagnosisMessageConfirmed)
        }

        assertThat(told).isEqualTo(R.string.diagnosis_toast_message_dismiss_failed)
    }

    @Test
    fun `a rule deletion`(): Unit = runBlocking {
        home.rules.store(DENY, "ads.example")
        val rule = piHoles.rulesOf(home, FilterRuleTypeEntity.DENY).single().toInfo()
        val viewModel = piHoles.filtersViewModel()
        onMainThread { viewModel.onEvent(FiltersContract.Event.OnDeleteFilterRuleClick(rule)) }

        val told = toldAfterLeaving(viewModel, "DELETE") {
            viewModel.onEvent(FiltersContract.Event.OnDeleteFilterRuleConfirmed)
        }

        assertThat(told).isEqualTo(R.string.filters_toast_rule_removal_failed)
    }

    @Test
    fun `selected rules`(): Unit = runBlocking {
        home.rules.store(DENY, "ads.example", "tracker.example")
        val rules = piHoles.rulesOf(home, FilterRuleTypeEntity.DENY).map { it.toInfo() }
        val viewModel = piHoles.filtersViewModel()
        // A selection made before the screen knows the selected Pi-hole ends when it learns of it.
        awaitUntil {
            onMainThread { viewModel.onEvent(FiltersContract.Event.AddFilterRuleClick) }
            viewModel.uiState.value.dialogType is FilterDialogType.RuleForm
        }
        onMainThread { viewModel.onEvent(FiltersContract.Event.OnDismissDialog) }
        rules.forEach { onMainThread { viewModel.onEvent(FiltersContract.Event.OnFilterRuleItemLongClick(it)) } }
        onMainThread { viewModel.onEvent(FiltersContract.Event.OnDeleteSelectedFilterRulesClick) }

        val told = toldAfterLeaving(viewModel, "DELETE") {
            viewModel.onEvent(FiltersContract.Event.OnDeleteSelectedFilterRulesConfirmed)
        }

        assertThat(told).isEqualTo(R.string.filters_toast_selected_rules_removal_failed)
    }

    @Test
    fun `a rule form`(): Unit = runBlocking {
        val viewModel = piHoles.filtersViewModel()
        // The form opens once the selected Pi-hole is known.
        awaitUntil {
            onMainThread { viewModel.onEvent(FiltersContract.Event.AddFilterRuleClick) }
            viewModel.uiState.value.dialogType is FilterDialogType.RuleForm
        }
        onMainThread { viewModel.onEvent(FiltersContract.Event.OnFilterRuleDomainChanged("new.example")) }
        viewModel.uiState.awaitFirst { (it.dialogType as? FilterDialogType.RuleForm)?.canConfirm == true }

        val told = toldAfterLeaving(viewModel, "POST") {
            viewModel.onEvent(FiltersContract.Event.OnRuleFormConfirmed)
        }

        assertThat(told).isEqualTo(R.string.filters_toast_rule_add_failed)
    }

    @Test
    fun `a domain added from the query log`(): Unit = runBlocking {
        val viewModel = piHoles.logsViewModel()
        val loggedOn = home.connection
        val log = mockk<LogEntryInfo> {
            every { connection } returns loggedOn
            every { domain } returns "logged.example"
        }

        val told = toldAfterLeaving(viewModel, "POST") {
            viewModel.onEvent(LogsContract.Event.AddToBlockList(log))
        }

        assertThat(told).isEqualTo(R.string.logs_adding_to_deny_list_failed)
    }

    /** Leaves the screen while the request that [confirm] sends is on its way, and then has it refused. */
    private suspend fun toldAfterLeaving(viewModel: ViewModel, method: String, confirm: () -> Unit): Int {
        val hasLeft = CountDownLatch(1)
        home.server.answerInstead = { request ->
            if (request.method == method) {
                hasLeft.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)
                json(500, """{"error":{"key":"internal_error","message":"Not possible","hint":null},"took":0.1}""")
            } else {
                null
            }
        }
        onMainThread(confirm)
        awaitUntil { home.server.requests.any { it.startsWith(method) } }
        onMainThread { viewModel.viewModelScope.cancel() }
        hasLeft.countDown()
        return (piHoles.confirmedChanges.unseenFailures.awaitFirst() as UiText.StringResourceWithArgs).id
    }

    private suspend fun shownList() = home.lists.add(ADDRESS).let {
        val viewModel = piHoles.listsViewModel()
        val shown = viewModel.uiState.awaitFirst { state ->
            (state.lists as? UIResult.Loaded)?.data?.items?.isNotEmpty() == true
        }
        viewModel to (shown.lists as UIResult.Loaded).data.items.single()
    }
}
