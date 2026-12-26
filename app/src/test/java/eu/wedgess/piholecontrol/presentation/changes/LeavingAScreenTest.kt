package eu.wedgess.piholecontrol.presentation.changes

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.fakes.awaitFirst
import eu.wedgess.piholecontrol.fakes.awaitUntil
import eu.wedgess.piholecontrol.fakes.onMainThread
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract
import eu.wedgess.piholecontrol.presentation.groups.viewmodel.GroupsViewModel
import eu.wedgess.piholecontrol.presentation.localdns.LocalDnsContract
import eu.wedgess.piholecontrol.presentation.management.ItemKey
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds

/** A change the user confirmed is made, also when they leave the screen before the Pi-hole answered. */
@RunWith(AndroidJUnit4::class)
class LeavingAScreenTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val home get() = piHoles.home

    private companion object {
        const val MAX_WAIT_SECONDS = 20L
    }

    @Before
    fun giveHomeAGroup() = home.groups.add(5, "Shared")

    @Test
    fun `a group switched just before leaving is still switched`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded()
        val shared = viewModel.group("Shared")
        // Holds the read that precedes the change, so nothing has been changed yet when the screen goes.
        home.hold("/api/groups")
        onMainThread { viewModel.onEvent(GroupsContract.Event.OnSwitch(shared, enabled = false)) }

        onMainThread { viewModel.viewModelScope.cancel() }
        home.release()

        awaitUntil { home.groups.named("Shared")?.enabled == false }
    }

    @Test
    fun `a change that fails after leaving is told`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded()
        val shared = viewModel.group("Shared")
        home.server.answerInstead = { request -> json(500, "broken").takeIf { request.method == "PUT" } }
        home.hold("/api/groups")
        onMainThread { viewModel.onEvent(GroupsContract.Event.OnSwitch(shared, enabled = false)) }
        onMainThread { viewModel.viewModelScope.cancel() }
        home.release()

        val told = piHoles.confirmedChanges.unseenFailures.awaitFirst() as UiText.StringResourceWithArgs

        assertThat(told.id).isEqualTo(R.string.groups_toast_change_failed)
    }

    @Test
    fun `a change that fails while its screen is shown is told only there`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded()
        val shared = viewModel.group("Shared")
        home.server.answerInstead = { request -> json(500, "broken").takeIf { request.method == "PUT" } }
        onMainThread { viewModel.onEvent(GroupsContract.Event.OnSwitch(shared, enabled = false)) }

        viewModel.sideEffect.awaitFirst()

        assertThat(withTimeoutOrNull(200.milliseconds) { piHoles.confirmedChanges.unseenFailures.first() }).isNull()
    }

    @Test
    fun `a change that succeeds after leaving says nothing`(): Unit = runBlocking {
        val viewModel = piHoles.groupsViewModel().loaded()
        val shared = viewModel.group("Shared")
        home.hold("/api/groups")
        onMainThread { viewModel.onEvent(GroupsContract.Event.OnSwitch(shared, enabled = false)) }
        onMainThread { viewModel.viewModelScope.cancel() }
        home.release()
        awaitUntil { piHoles.confirmedChanges.busy.value.isEmpty() }

        assertThat(withTimeoutOrNull(200.milliseconds) { piHoles.confirmedChanges.unseenFailures.first() }).isNull()
    }

    @Test
    fun `an item still being changed takes no other change on return, and is then read again`(): Unit = runBlocking {
        val first = piHoles.groupsViewModel().loaded()
        val shared = first.group("Shared")
        home.hold("/api/groups/Shared")
        onMainThread { first.onEvent(GroupsContract.Event.OnSwitch(shared, enabled = false)) }
        onMainThread { first.viewModelScope.cancel() }

        val second = piHoles.groupsViewModel().loaded()
        val key = ItemKey(home.connection.id, shared.id)
        second.uiState.awaitFirst { key in it.changing }
        onMainThread { second.onEvent(GroupsContract.Event.OnSwitch(shared, enabled = false)) }
        onMainThread { second.onEvent(GroupsContract.Event.OnGroupClick(shared)) }
        home.release()

        val settled = second.uiState.awaitFirst { state ->
            key !in state.changing &&
                (state.groups as? UIResult.Loaded)?.data?.items?.any { it.name == "Shared" && !it.enabled } == true
        }
        assertThat(settled.dialog).isEqualTo(GroupsContract.Dialog.None)
        assertThat(home.server.changes).containsExactly("PUT /api/groups/Shared")
    }

    @Test
    fun `records confirmed for deletion are all deleted after leaving`(): Unit = runBlocking {
        home.hosts += listOf("10.0.0.1 one.home", "10.0.0.2 two.home")
        val viewModel = piHoles.localDnsViewModel()
        val shown = viewModel.uiState.awaitFirst { (it.recordsResult as? UIResult.Loaded)?.data?.isNotEmpty() == true }
        val records = (shown.recordsResult as UIResult.Loaded).data
        records.forEach {
            onMainThread { viewModel.onEvent(LocalDnsContract.Event.OnLocalDnsRecordLongClick(it)) }
        }
        onMainThread { viewModel.onEvent(LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsClick) }
        val hasLeft = CountDownLatch(1)
        home.server.answerInstead = { request ->
            if (request.method == "DELETE") hasLeft.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)
            null
        }
        onMainThread { viewModel.onEvent(LocalDnsContract.Event.OnDeleteSelectedLocalDnsRecordsConfirmed) }
        awaitUntil { home.server.requests.any { it.startsWith("DELETE") } }

        onMainThread { viewModel.viewModelScope.cancel() }
        hasLeft.countDown()

        awaitUntil { home.hosts.isEmpty() }
    }

    private suspend fun GroupsViewModel.loaded(): GroupsViewModel = also {
        uiState.awaitFirst { it.groups is UIResult.Loaded }
    }

    private suspend fun GroupsViewModel.group(name: String) =
        (uiState.first().groups as UIResult.Loaded).data.items.single { it.name == name }
}
