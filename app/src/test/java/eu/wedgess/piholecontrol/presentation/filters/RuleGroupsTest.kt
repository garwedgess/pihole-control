package eu.wedgess.piholecontrol.presentation.filters

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.ALLOW
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.DENY
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.fakes.FakeFilterRules
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.fakes.awaitFirst
import eu.wedgess.piholecontrol.fakes.awaitUntil
import eu.wedgess.piholecontrol.fakes.onMainThread
import eu.wedgess.piholecontrol.presentation.filters.FiltersContract.Effect
import eu.wedgess.piholecontrol.presentation.filters.FiltersContract.Event
import eu.wedgess.piholecontrol.presentation.filters.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType.RuleForm
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.filters.tab.model.FilterRuleInfo
import kotlinx.coroutines.runBlocking
import mockwebserver3.RecordedRequest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** PHC-014. Which groups a rule ends up in, against Pi-holes that treat groups like FTL 6.9 was measured to. */
@RunWith(AndroidJUnit4::class)
class RuleGroupsTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val home get() = piHoles.home
    private val viewModel by lazy { piHoles.filtersViewModel() }

    @Before
    fun storeRule() = home.rules.store(DENY, RULE)

    // Adding

    @Test
    fun `a new rule goes to the Default group unless the user chooses another`(): Unit = runBlocking {
        val form = openFormToAdd()
        assertThat(form.chosenGroups.map { it.name }).containsExactly("Default")

        send(Event.OnFilterRuleDomainChanged("new.example"))
        send(Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(Effect.Toast.RuleAdded("Home"))
        assertThat(groupsOf("new.example", ALLOW)).containsExactly(0)
    }

    @Test
    fun `a new rule can have several groups`(): Unit = runBlocking {
        openFormToAdd()
        send(Event.OnFilterRuleDomainChanged("new.example"))
        choose(0, 1)
        send(Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(Effect.Toast.RuleAdded("Home"))
        assertThat(groupsOf("new.example", ALLOW)).containsExactly(0, 1)
    }

    @Test
    fun `a new rule cannot be added without a group`(): Unit = runBlocking {
        openFormToAdd()
        send(Event.OnFilterRuleDomainChanged("new.example"))
        choose()

        assertThat(form().canConfirm).isFalse()
        send(Event.OnRuleFormConfirmed)
        assertThat(form().isSaving).isFalse()
        assertThat(home.server.changes).isEmpty()
    }

    @Test
    fun `a Default group that is off is not chosen for the user`(): Unit = runBlocking {
        home.addGroup(0, "Default", isEnabled = false)

        val form = openFormToAdd()

        assertThat(form.chosenGroups).isEmpty()
        assertThat((form.groups as RuleGroups.Loaded).groups.map { it.enabled }).containsExactly(false, true).inOrder()
    }

    @Test
    fun `nothing can be added while the groups are unknown, and trying again loads them`(): Unit = runBlocking {
        home.server.answerInstead = { if (it.isForGroups()) FakePiHole.json(500, "{}") else null }
        awaitUntil {
            send(Event.AddFilterRuleClick)
            viewModel.uiState.value.dialogType is RuleForm
        }
        viewModel.uiState.awaitFirst { (it.dialogType as RuleForm).groups == RuleGroups.Unavailable }
        send(Event.OnFilterRuleDomainChanged("new.example"))
        assertThat(form().canConfirm).isFalse()

        home.server.answerInstead = { null }
        send(Event.OnRetryLoadingGroups)

        assertThat(awaitGroups().canConfirm).isTrue()
        assertThat(form().draft.domain).isEqualTo("new.example")
        assertThat(home.server.changes).isEmpty()
    }

    @Test
    fun `late groups of one Pi-hole do not get into the form of another`(): Unit = runBlocking {
        home.hold("/groups")
        awaitUntil {
            send(Event.AddFilterRuleClick)
            viewModel.uiState.value.dialogType is RuleForm && home.server.requests.isNotEmpty()
        }
        piHoles.select(piHoles.office)
        awaitUntil {
            send(Event.AddFilterRuleClick)
            form().connection.name == "Office"
        }
        home.release()

        assertThat((awaitGroups().groups as RuleGroups.Loaded).groups.map { it.name })
            .containsExactly("Default", "Guests").inOrder()
    }

    // Changing

    @Test
    fun `changing only the comment keeps groups that someone else changed meanwhile`(): Unit = runBlocking {
        val rule = shownRule()
        storeGroups(1)
        openFormToEdit(rule)
        send(Event.OnFilterRuleCommentChanged("new comment"))
        send(Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(Effect.Toast.RuleUpdated("Home"))
        assertThat(groupsOf(RULE)).containsExactly(1)
        assertThat(home.rules.stored.getValue(STORED_RULE).comment).isEqualTo("new comment")
    }

    @Test
    fun `a rule keeps its groups when they cannot be loaded`(): Unit = runBlocking {
        storeGroups(0, 1)
        home.server.answerInstead = { if (it.isForGroups()) FakePiHole.json(500, "{}") else null }
        send(Event.OnEditFilterRuleClick(shownRule()))
        viewModel.uiState.awaitFirst { (it.dialogType as? RuleForm)?.groups == RuleGroups.Unavailable }
        send(Event.OnFilterRuleEnabledChanged(false))
        send(Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(Effect.Toast.RuleUpdated("Home"))
        assertThat(groupsOf(RULE)).containsExactly(0, 1)
        assertThat(home.rules.stored.getValue(STORED_RULE).enabled).isFalse()
    }

    @Test
    fun `the last group of a rule cannot be taken away`(): Unit = runBlocking {
        openFormToEdit(shownRule())
        choose()

        assertThat(form().canConfirm).isFalse()
        send(Event.OnRuleFormConfirmed)
        assertThat(home.server.changes).isEmpty()
        assertThat(groupsOf(RULE)).containsExactly(0)
    }

    @Test
    fun `a rule without a group is shown as having no effect and can be given one`(): Unit = runBlocking {
        storeGroups()
        val rule = shownRule()
        assertThat(rule.isEnabledWithoutGroup).isTrue()

        val form = openFormToEdit(rule)
        assertThat(form.chosenGroups).isEmpty()
        choose(1)
        send(Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(Effect.Toast.RuleUpdated("Home"))
        assertThat(groupsOf(RULE)).containsExactly(1)
    }

    @Test
    fun `the groups in the details are used by the form without asking again`(): Unit = runBlocking {
        val rule = shownRule()
        send(Event.OnFilterRuleItemClick(rule))
        viewModel.uiState.awaitFirst {
            (it.dialogType as? FilterDialogType.ShowFilterRuleInfo)?.groups is RuleGroups.Loaded
        }
        send(Event.OnEditFilterRuleClick(rule))

        assertThat(form().groups).isInstanceOf(RuleGroups.Loaded::class.java)
        assertThat(home.server.requests.count { "/api/groups" in it }).isEqualTo(1)
    }

    // A group that is gone

    @Test
    fun `a group removed before adding leaves the rule in a form that explains it`(): Unit = runBlocking {
        openFormToAdd()
        send(Event.OnFilterRuleDomainChanged("new.example"))
        choose(1)
        home.removeGroup(1)
        send(Event.OnRuleFormConfirmed)

        val form = awaitProblem()
        assertThat(messageOf(form)).startsWith("The rule was saved, but not with all chosen groups.")
        assertThat(form.original?.domain).isEqualTo("new.example")
        assertThat(form.original?.isEnabledWithoutGroup).isTrue()
        assertThat(awaitGroups().canConfirm).isFalse()

        choose(0)
        send(Event.OnRuleFormConfirmed)
        viewModel.sideEffect.awaitFirst { it == Effect.Toast.RuleUpdated("Home") }
        assertThat(groupsOf("new.example", ALLOW)).containsExactly(0)
    }

    @Test
    fun `a group removed before replacing a rule keeps the original and says so`(): Unit = runBlocking {
        openFormToEdit(shownRule())
        send(Event.OnFilterRuleDomainChanged("renamed.example"))
        choose(1)
        home.removeGroup(1)
        send(Event.OnRuleFormConfirmed)

        assertThat(messageOf(awaitProblem())).contains("the original rule still exists")
        assertThat(form().original?.domain).isEqualTo("renamed.example")
        assertThat(home.rules.domains(DENY)).containsExactly(RULE, "renamed.example")
    }

    @Test
    fun `groups removed since the rule was shown are noticed before anything is changed`(): Unit = runBlocking {
        val rule = shownRule()
        openFormToEdit(rule)
        send(Event.OnFilterRuleDomainChanged("renamed.example"))
        storeGroups()
        send(Event.OnRuleFormConfirmed)

        val form = awaitProblem()
        assertThat(messageOf(form)).startsWith("Nothing was changed yet.")
        assertThat(form.draft.domain).isEqualTo("renamed.example")
        assertThat(home.server.changes).isEmpty()
        assertThat(awaitGroups().chosenGroups).isEmpty()

        choose(1)
        send(Event.OnRuleFormConfirmed)
        viewModel.sideEffect.awaitFirst { it == Effect.Toast.RuleUpdated("Home") }
        assertThat(home.rules.domains(DENY)).containsExactly("renamed.example")
        assertThat(groupsOf("renamed.example")).containsExactly(1)
    }

    @Test
    fun `a rule known to have no group can still be changed`(): Unit = runBlocking {
        storeGroups()
        openFormToEdit(shownRule())
        send(Event.OnFilterRuleEnabledChanged(false))
        send(Event.OnRuleFormConfirmed)

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(Effect.Toast.RuleUpdated("Home"))
        assertThat(groupsOf(RULE)).isEmpty()
    }

    // Failures

    @Test
    fun `a refused rule keeps the form with the reason`(): Unit = runBlocking {
        openFormToAdd()
        send(Event.OnFilterRuleDomainChanged("new.example"))
        home.server.answerInstead = {
            if (it.method == "POST") FakePiHole.json(200, FakeFilterRules.refused("new.example", "not valid")) else null
        }
        send(Event.OnRuleFormConfirmed)

        assertThat(messageOf(awaitProblem())).isEqualTo("new.example: not valid")
        assertThat(form().canConfirm).isTrue()
        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(Effect.RefreshRules)
    }

    @Test
    fun `an unconfirmed rule is neither reported as added nor sent again`(): Unit = runBlocking {
        openFormToAdd()
        send(Event.OnFilterRuleDomainChanged("new.example"))
        home.server.answerInstead = { if (it.method == "POST") FakePiHole.lostConnection() else null }
        send(Event.OnRuleFormConfirmed)

        assertThat(messageOf(awaitProblem())).contains("Check whether it was applied")
        assertThat(home.server.requests.count { it.startsWith("POST /api/domains") }).isEqualTo(1)
    }

    @Test
    fun `confirming twice sends one request, and typing meanwhile changes nothing`(): Unit = runBlocking {
        openFormToAdd()
        send(Event.OnFilterRuleDomainChanged("new.example"))
        home.hold("/domains/allow/exact")
        repeat(2) { send(Event.OnRuleFormConfirmed) }
        send(Event.OnFilterRuleDomainChanged("other.example"))
        assertThat(form().draft.domain).isEqualTo("new.example")
        assertThat(form().canConfirm).isFalse()
        home.release()

        assertThat(viewModel.sideEffect.awaitFirst()).isEqualTo(Effect.Toast.RuleAdded("Home"))
        assertThat(home.server.changes).hasSize(1)
        assertThat(viewModel.uiState.value.dialogType).isEqualTo(FilterDialogType.None)
    }

    @Test
    fun `a form closed while it is saved says what was saved and leaves the next form alone`(): Unit = runBlocking {
        openFormToAdd()
        send(Event.OnFilterRuleDomainChanged("new.example"))
        home.removeGroup(0)
        home.hold("/domains/allow/exact")
        send(Event.OnRuleFormConfirmed)
        send(Event.OnDismissDialog)
        send(Event.OnEditFilterRuleClick(shownRule()))
        awaitGroups()
        home.release()

        assertThat(viewModel.sideEffect.awaitFirst()).isInstanceOf(Effect.Toast.RulePartlySaved::class.java)
        assertThat(form().original?.domain).isEqualTo(RULE)
        assertThat(form().problem).isNull()
    }

    private suspend fun send(event: Event) = onMainThread { viewModel.onEvent(event) }

    private fun form() = viewModel.uiState.value.dialogType as RuleForm

    private suspend fun openFormToAdd(): RuleForm {
        awaitUntil {
            send(Event.AddFilterRuleClick)
            viewModel.uiState.value.dialogType is RuleForm
        }
        return awaitGroups()
    }

    private suspend fun openFormToEdit(rule: FilterRuleInfo): RuleForm {
        send(Event.OnEditFilterRuleClick(rule))
        return awaitGroups()
    }

    private suspend fun awaitGroups() =
        viewModel.uiState
            .awaitFirst { (it.dialogType as? RuleForm)?.groups is RuleGroups.Loaded }
            .dialogType as RuleForm

    private suspend fun awaitProblem() =
        viewModel.uiState.awaitFirst { (it.dialogType as? RuleForm)?.problem != null }.dialogType as RuleForm

    private suspend fun choose(vararg ids: Int) {
        val groups = (awaitGroups().groups as RuleGroups.Loaded).groups.filter { it.id in ids }.toSet()
        send(Event.OnFilterRuleGroupsChanged(groups))
    }

    private suspend fun shownRule() =
        piHoles.rulesOf(home, FilterRuleTypeEntity.DENY).single { it.domain == RULE }.toInfo()

    private fun storeGroups(vararg ids: Int) {
        home.rules.stored.computeIfPresent(STORED_RULE) { _, settings -> settings.copy(groups = ids.toList()) }
    }

    private fun groupsOf(domain: String, type: PiHoleFilterRuleType = DENY) =
        home.rules.stored.getValue(FakeFilterRules.Rule(type, domain)).groups

    private fun messageOf(form: RuleForm) = form.problem?.asString(ApplicationProvider.getApplicationContext())

    private fun RecordedRequest.isForGroups() = url.encodedPath == "/api/groups"

    private companion object {
        const val RULE = "ads.example"
        val STORED_RULE = FakeFilterRules.Rule(DENY, RULE)
    }
}
