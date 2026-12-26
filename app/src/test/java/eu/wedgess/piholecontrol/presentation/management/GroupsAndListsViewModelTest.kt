package eu.wedgess.piholecontrol.presentation.management

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.fakes.awaitFirst
import eu.wedgess.piholecontrol.fakes.awaitUntil
import eu.wedgess.piholecontrol.fakes.onMainThread
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract
import eu.wedgess.piholecontrol.presentation.groups.viewmodel.GroupsViewModel
import eu.wedgess.piholecontrol.presentation.lists.ListsContract
import eu.wedgess.piholecontrol.presentation.lists.viewmodel.ListsViewModel
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract.Dialog as GroupDialog
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract.Event as GroupEvent
import eu.wedgess.piholecontrol.presentation.lists.ListsContract.Dialog as ListDialog
import eu.wedgess.piholecontrol.presentation.lists.ListsContract.Event as ListEvent

/**
 * Both Pi-holes have a group and a list of the same number and name, so only the Pi-hole that receives a request tells
 * whether an action went where the user meant it.
 */
@RunWith(AndroidJUnit4::class)
class GroupsAndListsViewModelTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val home get() = piHoles.home
    private val office get() = piHoles.office

    @Before
    fun giveBothTheSameItems() = listOf(home, office).forEach {
        it.groups.add(5, "Shared")
        it.lists.add(ADDRESS)
    }

    // Groups

    @Test
    fun `a group form saves to the Pi-hole it was opened for`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded("Home")
        viewModel.send(GroupEvent.OnAddClick)
        viewModel.send(GroupEvent.OnNameChanged("  Visitors "))
        piHoles.select(office)
        viewModel.loaded("Office")

        viewModel.send(GroupEvent.OnFormConfirmed)

        viewModel.uiState.awaitFirst { it.dialog == GroupDialog.None }
        assertThat(home.groups.named("Visitors")).isNotNull()
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `a refused group keeps the form with the reason`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded("Home")
        viewModel.send(GroupEvent.OnAddClick)
        viewModel.send(GroupEvent.OnNameChanged("Shared"))

        viewModel.send(GroupEvent.OnFormConfirmed)

        val form = viewModel.uiState.awaitFirst { (it.dialog as? GroupDialog.Form)?.problem != null }
            .dialog as GroupDialog.Form
        assertThat(form.problem).isEqualTo(UiText.StringResource(R.string.failure_already_exists))
        assertThat(form.name).isEqualTo("Shared")
        assertThat(form.canConfirm).isTrue()
    }

    @Test
    fun `the Default group is only turned off after a confirmation`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded("Home")
        val default = viewModel.group("Default")

        viewModel.send(GroupEvent.OnSwitch(default, enabled = false))

        assertThat(viewModel.uiState.awaitFirst { it.dialog != GroupDialog.None }.dialog)
            .isInstanceOf(GroupDialog.ConfirmDisableDefault::class.java)
        assertThat(home.server.changes).isEmpty()

        viewModel.send(GroupEvent.OnDisableDefaultConfirmed)

        awaitUntil { home.groups.named("Default")?.enabled == false }
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `the Default group is not turned off by its form without a confirmation`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded("Home")
        viewModel.send(GroupEvent.OnGroupClick(viewModel.group("Default")))
        viewModel.send(GroupEvent.OnCommentChanged("everyone"))
        viewModel.send(GroupEvent.OnEnabledChanged(false))

        viewModel.send(GroupEvent.OnFormConfirmed)

        viewModel.uiState.awaitFirst { it.dialog is GroupDialog.ConfirmDisableDefault }
        assertThat(home.server.changes).isEmpty()

        viewModel.send(GroupEvent.OnDismissDialog)
        val form = viewModel.uiState.awaitFirst { it.dialog is GroupDialog.Form }.dialog as GroupDialog.Form
        assertThat(form.comment).isEqualTo("everyone")

        viewModel.send(GroupEvent.OnFormConfirmed)
        viewModel.send(GroupEvent.OnDisableDefaultConfirmed)

        awaitUntil { home.groups.named("Default")?.enabled == false }
        assertThat(home.groups.named("Default")?.comment).isEqualTo("everyone")
        viewModel.uiState.awaitFirst { it.dialog == GroupDialog.None }
    }

    @Test
    fun `another group is switched off at once`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded("Home")

        viewModel.send(GroupEvent.OnSwitch(viewModel.group("Shared"), enabled = false))

        awaitUntil { home.groups.named("Shared")?.enabled == false }
        assertThat(office.groups.named("Shared")?.enabled).isTrue()
    }

    @Test
    fun `a group cannot be changed again while a change of it is on its way`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded("Home")
        val shared = viewModel.group("Shared")
        viewModel.send(GroupEvent.OnGroupClick(shared))
        viewModel.send(GroupEvent.OnNameChanged("Renamed"))
        home.hold("/api/groups/Shared")
        viewModel.send(GroupEvent.OnFormConfirmed)
        viewModel.send(GroupEvent.OnDismissDialog)

        viewModel.send(GroupEvent.OnGroupClick(shared))
        viewModel.send(GroupEvent.OnSwitch(shared, enabled = false))
        home.release()

        val settled = viewModel.uiState.awaitFirst { state ->
            state.changing.isEmpty() &&
                (state.groups as? UIResult.Loaded)?.data?.items?.any { it.name == "Renamed" } == true
        }
        assertThat(settled.dialog).isEqualTo(GroupDialog.None)
        assertThat(home.server.changes).containsExactly("PUT /api/groups/Shared")
    }

    @Test
    fun `a group is deleted once, from the Pi-hole of the confirmation`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded("Home")
        viewModel.send(GroupEvent.OnGroupClick(viewModel.group("Shared")))
        viewModel.send(GroupEvent.OnDeleteClick)
        piHoles.select(office)
        viewModel.loaded("Office")

        viewModel.send(GroupEvent.OnDeleteConfirmed)
        viewModel.send(GroupEvent.OnDeleteConfirmed)

        awaitUntil { home.groups.named("Shared") == null }
        assertThat(home.server.changes).containsExactly("DELETE /api/groups/Shared")
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `the Default group cannot be deleted`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded("Home")
        viewModel.send(GroupEvent.OnGroupClick(viewModel.group("Default")))

        viewModel.uiState.awaitFirst { it.dialog is GroupDialog.Form }
        viewModel.send(GroupEvent.OnDeleteClick)

        assertThat(viewModel.uiState.awaitFirst { it.dialog != GroupDialog.None }.dialog)
            .isInstanceOf(GroupDialog.Form::class.java)
    }

    // Lists

    @Test
    fun `a list is added with the chosen groups of its own Pi-hole`(): Unit = runBlocking {
        val viewModel = piHoles.listsViewModel().loaded("Home")
        viewModel.send(ListEvent.OnTabSelected(AdlistType.ALLOW))
        viewModel.send(ListEvent.OnAddClick)
        val form = viewModel.formWithGroups()
        viewModel.send(ListEvent.OnAddressChanged(" https://lists.example/allow "))
        viewModel.send(ListEvent.OnGroupsChanged(form.offered().filter { it.name == "Kids" }.toSet()))
        piHoles.select(office)
        viewModel.loaded("Office")

        viewModel.send(ListEvent.OnFormConfirmed)

        viewModel.uiState.awaitFirst { it.dialog == ListDialog.None }
        assertThat(home.lists.find("https://lists.example/allow", "allow")?.groups).containsExactly(1)
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `an address with a space is not two lists`(): Unit = runBlocking {
        val viewModel = piHoles.listsViewModel().loaded("Home")
        viewModel.send(ListEvent.OnAddClick)
        viewModel.formWithGroups()

        viewModel.send(ListEvent.OnAddressChanged("https://one.example https://two.example"))

        val form = viewModel.uiState.awaitFirst { (it.dialog as? ListDialog.Form)?.address?.isNotEmpty() == true }
        assertThat((form.dialog as ListDialog.Form).canConfirm).isFalse()
    }

    @Test
    fun `a list keeps its groups when they could not be read`(): Unit = runBlocking {
        home.lists.replace(checkNotNull(home.lists.find(ADDRESS)).copy(groups = listOf(5)))
        val viewModel = piHoles.listsViewModel().loaded("Home")
        home.server.answerInstead = { request ->
            json(500, "broken").takeIf { request.url.encodedPath == "/api/groups" }
        }
        viewModel.send(ListEvent.OnListClick(viewModel.list()))
        viewModel.uiState.awaitFirst { (it.dialog as? ListDialog.Form)?.groups == RuleGroups.Unavailable }
        viewModel.send(ListEvent.OnCommentChanged("changed"))

        viewModel.send(ListEvent.OnFormConfirmed)

        awaitUntil { home.lists.find(ADDRESS)?.comment == "changed" }
        assertThat(home.lists.find(ADDRESS)?.groups).containsExactly(5)
    }

    @Test
    fun `switching and deleting a list reach only the selected Pi-hole`(): Unit = runBlocking {
        val viewModel = piHoles.listsViewModel().loaded("Home")

        viewModel.send(ListEvent.OnSwitch(viewModel.list(), enabled = false))
        awaitUntil { home.lists.find(ADDRESS)?.enabled == false }
        viewModel.uiState.awaitFirst { it.changing.isEmpty() && !viewModel.listOf(it).enabled }

        viewModel.send(ListEvent.OnListClick(viewModel.list()))
        viewModel.send(ListEvent.OnDeleteClick)
        viewModel.send(ListEvent.OnDeleteConfirmed)

        awaitUntil { home.lists.all.isEmpty() }
        assertThat(office.lists.find(ADDRESS)?.enabled).isTrue()
        assertThat(office.server.changes).isEmpty()
    }

    @Test
    fun `a change that fails is told, and the list shows what the Pi-hole has`(): Unit = runBlocking {
        val viewModel = piHoles.listsViewModel().loaded("Home")
        val shown = viewModel.list()
        home.lists.remove(shown.id)
        val effects = mutableListOf<ListsContract.Effect>()
        val collecting = launch { viewModel.sideEffect.collect { effects += it } }

        viewModel.send(ListEvent.OnSwitch(shown, enabled = false))

        awaitUntil { effects.isNotEmpty() }
        collecting.cancel()
        assertThat(effects.single()).isEqualTo(
            ListsContract.Effect.Toast.ChangeFailed("Home", UiText.StringResource(R.string.failure_not_found))
        )
        viewModel.uiState.awaitFirst { (it.lists as? UIResult.Loaded)?.data?.items?.isEmpty() == true }
    }

    // What the user is told when something goes wrong

    @Test
    fun `an edited group is saved, and a failed switch or delete is told`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded("Home")
        viewModel.send(GroupEvent.OnGroupClick(viewModel.group("Shared")))
        viewModel.send(GroupEvent.OnCommentChanged("upstairs"))
        viewModel.send(GroupEvent.OnEnabledChanged(true))
        viewModel.send(GroupEvent.OnFormConfirmed)
        viewModel.uiState.awaitFirst { it.dialog == GroupDialog.None && it.changing.isEmpty() }
        assertThat(home.groups.named("Shared")?.comment).isEqualTo("upstairs")

        val shown = viewModel.group("Shared")
        val effects = mutableListOf<GroupsContract.Effect>()
        val collecting = launch { viewModel.sideEffect.collect { effects += it } }
        home.server.answerInstead = { request -> json(500, "broken").takeIf { request.method != "GET" } }

        viewModel.send(GroupEvent.OnSwitch(shown, enabled = false))
        awaitUntil { effects.size == 1 }
        viewModel.uiState.awaitFirst { it.changing.isEmpty() }
        viewModel.send(GroupEvent.OnGroupClick(shown))
        viewModel.send(GroupEvent.OnDeleteClick)
        viewModel.send(GroupEvent.OnDeleteConfirmed)
        awaitUntil { effects.size == 2 }

        collecting.cancel()
        assertThat(effects[0]).isInstanceOf(GroupsContract.Effect.Toast.ChangeFailed::class.java)
        assertThat(effects[1]).isInstanceOf(GroupsContract.Effect.Toast.DeleteFailed::class.java)
    }

    @Test
    fun `a save that fails after its form was closed is still told`(): Unit = runBlocking {
        val groups = piHoles.groupsViewModel().loaded("Home")
        val lists = piHoles.listsViewModel().loaded("Home")
        val told = mutableListOf<Any>()
        val collecting = listOf(
            launch { groups.sideEffect.collect { told += it } },
            launch { lists.sideEffect.collect { told += it } }
        )
        home.server.answerInstead = { request -> json(500, "broken").takeIf { request.method == "POST" } }

        home.hold("/api/groups")
        groups.send(GroupEvent.OnAddClick)
        groups.send(GroupEvent.OnNameChanged("Visitors"))
        groups.send(GroupEvent.OnFormConfirmed)
        groups.send(GroupEvent.OnDismissDialog)
        home.release()
        awaitUntil { told.size == 1 }

        lists.send(ListEvent.OnAddClick)
        lists.formWithGroups()
        lists.send(ListEvent.OnAddressChanged("https://lists.example/new"))
        lists.send(ListEvent.OnCommentChanged("mine"))
        lists.send(ListEvent.OnEnabledChanged(false))
        lists.send(ListEvent.OnFormConfirmed)
        lists.send(ListEvent.OnDismissDialog)
        awaitUntil { told.size == 2 }

        collecting.forEach { it.cancel() }
        assertThat(told[0]).isInstanceOf(GroupsContract.Effect.Toast.SaveFailed::class.java)
        assertThat(told[1]).isInstanceOf(ListsContract.Effect.Toast.SaveFailed::class.java)
    }

    @Test
    fun `an edited list is saved, a refused one keeps its form, and a failed delete is told`(): Unit = runBlocking {
        val viewModel = piHoles.listsViewModel().loaded("Home")
        viewModel.send(ListEvent.OnListClick(viewModel.list()))
        viewModel.formWithGroups()
        viewModel.send(ListEvent.OnCommentChanged("ads"))
        viewModel.send(ListEvent.OnFormConfirmed)
        viewModel.uiState.awaitFirst { it.dialog == ListDialog.None && it.changing.isEmpty() }
        assertThat(home.lists.find(ADDRESS)?.comment).isEqualTo("ads")

        val effects = mutableListOf<ListsContract.Effect>()
        val collecting = launch { viewModel.sideEffect.collect { effects += it } }
        home.server.answerInstead = { request -> json(500, "broken").takeIf { request.method != "GET" } }
        val shown = viewModel.list()
        viewModel.send(ListEvent.OnListClick(shown))
        viewModel.formWithGroups()
        viewModel.send(ListEvent.OnFormConfirmed)
        viewModel.uiState.awaitFirst { (it.dialog as? ListDialog.Form)?.problem != null && it.changing.isEmpty() }
        viewModel.send(ListEvent.OnDeleteClick)
        viewModel.send(ListEvent.OnDeleteConfirmed)

        awaitUntil { effects.isNotEmpty() }
        collecting.cancel()
        assertThat(effects.single()).isInstanceOf(ListsContract.Effect.Toast.DeleteFailed::class.java)
    }

    @Test
    fun `a list saved without a removed group closes its form and says so`(): Unit = runBlocking {
        val viewModel = piHoles.listsViewModel().loaded("Home")
        viewModel.send(ListEvent.OnAddClick)
        val offered = viewModel.formWithGroups().offered()
        viewModel.send(ListEvent.OnAddressChanged("https://lists.example/new"))
        viewModel.send(ListEvent.OnGroupsChanged(offered.filter { it.name == "Shared" }.toSet()))
        home.groups.remove(5)
        val effects = mutableListOf<ListsContract.Effect>()
        val collecting = launch { viewModel.sideEffect.collect { effects += it } }

        viewModel.send(ListEvent.OnFormConfirmed)

        awaitUntil { effects.isNotEmpty() }
        collecting.cancel()
        viewModel.uiState.awaitFirst { it.dialog == ListDialog.None }
        assertThat(effects.single()).isEqualTo(
            ListsContract.Effect.Toast.SaveFailed(
                "Home",
                UiText.StringResource(R.string.failure_list_groups_not_saved)
            )
        )
    }

    @Test
    fun `unreadable groups and lists can be asked for again`(): Unit = runBlocking {
        home.server.answerInstead = { request -> json(500, "broken").takeIf { request.method == "GET" } }
        val groups = piHoles.groupsViewModel()
        val lists = piHoles.listsViewModel()
        groups.uiState.awaitFirst { it.groups is UIResult.Error }
        lists.uiState.awaitFirst { it.lists is UIResult.Error }

        home.server.answerInstead = { null }
        groups.send(GroupEvent.OnRefresh)
        lists.send(ListEvent.OnRefresh)
        groups.loaded("Home")
        lists.loaded("Home")

        home.server.answerInstead = { request -> json(500, "broken").takeIf { request.method == "GET" } }
        val told = mutableListOf<Any>()
        val collecting = listOf(
            launch { groups.sideEffect.collect { told += it } },
            launch { lists.sideEffect.collect { told += it } }
        )
        groups.send(GroupEvent.OnRefresh)
        lists.send(ListEvent.OnRefresh)
        awaitUntil { told.size == 2 }
        collecting.forEach { it.cancel() }

        assertThat(told).containsExactly(
            GroupsContract.Effect.Toast.RefreshFailed,
            ListsContract.Effect.Toast.RefreshFailed
        )
        assertThat(groups.uiState.first().groups).isInstanceOf(UIResult.Loaded::class.java)
    }

    @Test
    fun `the groups of a list form can be read again`(): Unit = runBlocking {
        val viewModel = piHoles.listsViewModel().loaded("Home")
        home.server.answerInstead = { request ->
            json(500, "broken").takeIf { request.url.encodedPath == "/api/groups" }
        }
        viewModel.send(ListEvent.OnAddClick)
        viewModel.uiState.awaitFirst { (it.dialog as? ListDialog.Form)?.groups == RuleGroups.Unavailable }

        home.server.answerInstead = { null }
        viewModel.send(ListEvent.OnRetryLoadingGroups)

        assertThat(viewModel.formWithGroups().offered().map { it.name }).containsExactly("Default", "Kids", "Shared")
    }

    private suspend fun GroupsViewModel.send(event: GroupEvent) = onMainThread { onEvent(event) }

    private suspend fun ListsViewModel.send(event: ListEvent) = onMainThread { onEvent(event) }

    private suspend fun GroupsViewModel.loaded(piHole: String): GroupsViewModel = also {
        uiState.awaitFirst { (it.groups as? UIResult.Loaded)?.data?.connection?.name == piHole }
    }

    private suspend fun ListsViewModel.loaded(piHole: String): ListsViewModel = also {
        uiState.awaitFirst { (it.lists as? UIResult.Loaded)?.data?.connection?.name == piHole }
    }

    private suspend fun GroupsViewModel.group(name: String): GroupEntity =
        (uiState.first().groups as UIResult.Loaded).data.items.single { it.name == name }

    private suspend fun ListsViewModel.list() = listOf(uiState.first())

    private fun ListsViewModel.listOf(state: ListsContract.UiState) =
        (state.lists as UIResult.Loaded).data.items.single()

    private suspend fun ListsViewModel.formWithGroups(): ListDialog.Form =
        uiState.awaitFirst { (it.dialog as? ListDialog.Form)?.groups is RuleGroups.Loaded }.dialog as ListDialog.Form

    private fun ListDialog.Form.offered() = (groups as RuleGroups.Loaded).groups

    private companion object {
        const val ADDRESS = "https://lists.example/hosts"
    }
}
