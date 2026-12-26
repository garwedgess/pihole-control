package eu.wedgess.piholecontrol.presentation.management

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.AdlistDownload
import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract
import eu.wedgess.piholecontrol.presentation.groups.view.GroupForm
import eu.wedgess.piholecontrol.presentation.groups.view.GroupsScreen
import eu.wedgess.piholecontrol.presentation.lists.ListsContract
import eu.wedgess.piholecontrol.presentation.lists.view.ListForm
import eu.wedgess.piholecontrol.presentation.lists.view.ListsScreen
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupsAndListsScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val connection = ConnectionEntity.default.copy(name = "Living room")
    private val default = group(GroupEntity.DEFAULT_ID, "Default")
    private val kids = group(1, "Kids", enabled = false, comment = "upstairs")
    private val adlist = AdlistEntity(
        id = 1,
        address = "https://lists.example/hosts",
        type = AdlistType.BLOCK,
        comment = "ads",
        enabled = true,
        groups = listOf(0),
        domains = 1234,
        invalidDomains = 2,
        download = AdlistDownload.DOWNLOADED
    )
    private val groupEvents = mutableListOf<GroupsContract.Event>()
    private val listEvents = mutableListOf<ListsContract.Event>()

    @Test
    fun `a group opens when tapped and has a switch with its name`() {
        showGroups(GroupsContract.UiState(groups = loaded(default, kids)))

        compose.onNodeWithText("upstairs").assertIsDisplayed()
        compose.onNodeWithContentDescription("Group Kids").assertIsOff().performClick()
        compose.onNodeWithText("Kids").performClick()
        compose.onNodeWithContentDescription("Add group").performClick()

        assertThat(groupEvents).containsExactly(
            GroupsContract.Event.OnSwitch(kids, enabled = true),
            GroupsContract.Event.OnGroupClick(kids),
            GroupsContract.Event.OnAddClick
        ).inOrder()
    }

    @Test
    fun `the add button leaves the switch of the last row free`() {
        val many = (1..20).map { group(it, "Group $it") }
        showGroups(GroupsContract.UiState(groups = loaded(*many.toTypedArray())))

        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(many.lastIndex)

        val switch = compose.onNodeWithContentDescription("Group Group 20").getUnclippedBoundsInRoot()
        val button = compose.onNodeWithContentDescription("Add group").getUnclippedBoundsInRoot()
        assertThat(switch.bottom.value).isAtMost(button.top.value)
    }

    @Test
    fun `the switch of a group that is being changed cannot be used`() {
        showGroups(
            GroupsContract.UiState(groups = loaded(kids), changing = setOf(ItemKey(connection.id, kids.id)))
        )

        compose.onNodeWithContentDescription("Group Kids").assertIsNotEnabled()
    }

    @Test
    fun `deleting a group and turning off the Default group name the Pi-hole and wait for a confirmation`() {
        val state = MutableStateFlow(
            GroupsContract.UiState(dialog = GroupsContract.Dialog.ConfirmDelete(connection, kids))
        )
        compose.setContent {
            val shown by state.collectAsState()
            PiHoleControlTheme { GroupsScreen(shown, groupEvents::add) }
        }

        compose.onNodeWithText("Delete the group Kids from Living room?", substring = true).assertIsDisplayed()
        compose.onNode(hasText("Delete group") and hasAnyAncestor(isDialog()) and hasClickAction()).performClick()

        state.value = GroupsContract.UiState(
            dialog = GroupsContract.Dialog.ConfirmDisableDefault(connection, default)
        )
        compose.onNodeWithText("Every device on Living room", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Turn off").performClick()

        assertThat(groupEvents).containsExactly(
            GroupsContract.Event.OnDeleteConfirmed,
            GroupsContract.Event.OnDisableDefaultConfirmed
        ).inOrder()
    }

    @Test
    fun `the Default group has no delete button and a blank name cannot be saved`() {
        compose.setContent {
            PiHoleControlTheme {
                GroupForm(GroupsContract.Dialog.Form(connection, original = default, name = "  "), groupEvents::add)
            }
        }

        compose.onNodeWithText("Delete group").assertDoesNotExist()
        compose.onNodeWithText("On Living room").assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun `an empty Pi-hole says that there are no lists of the tab`() {
        showLists(ListsContract.UiState(lists = loaded(adlist), tab = AdlistType.ALLOW))

        compose.onNodeWithText("No allow lists").assertIsDisplayed()
        compose.onNodeWithText("Block lists").performClick()
        compose.onNodeWithContentDescription("Add allow list").performClick()

        assertThat(listEvents).containsExactly(
            ListsContract.Event.OnTabSelected(AdlistType.BLOCK),
            ListsContract.Event.OnAddClick
        ).inOrder()
    }

    @Test
    fun `a list shows how its last download went`() {
        val notYet = adlist.copy(id = 2, address = "https://lists.example/new", download = AdlistDownload.NOT_YET)
        val failed = adlist.copy(id = 3, address = "https://lists.example/gone", download = AdlistDownload.FAILED)
        val stale = adlist.copy(
            id = 4,
            address = "https://lists.example/old",
            download = AdlistDownload.FAILED_USING_COPY
        )

        showLists(ListsContract.UiState(lists = loaded(adlist, notYet, failed, stale)))

        compose.onNodeWithText("Domains: 1234").assertIsDisplayed()
        compose.onNodeWithText("Not downloaded yet").assertIsDisplayed()
        compose.onNodeWithText("Download failed, and there is no older copy").assertIsDisplayed()
        compose.onNodeWithText("an older copy is used", substring = true).assertIsDisplayed()
    }

    @Test
    fun `an existing list shows its address and offers to delete it`() {
        compose.setContent {
            PiHoleControlTheme {
                ListForm(
                    ListsContract.Dialog.Form(
                        connection,
                        AdlistType.BLOCK,
                        original = adlist,
                        groups = RuleGroups.Unavailable
                    ),
                    listEvents::add
                )
            }
        }

        compose.onNodeWithText(adlist.address).assertIsDisplayed()
        compose.onNodeWithText("Lines that were not domains: 2").assertIsDisplayed()
        compose.onNodeWithText("The list keeps the ones it has", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("Save").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Delete list").performClick()

        assertThat(listEvents).containsExactly(
            ListsContract.Event.OnRetryLoadingGroups,
            ListsContract.Event.OnDeleteClick
        ).inOrder()
    }

    @Test
    fun `a list without a group says that it applies to nobody`() {
        compose.setContent {
            PiHoleControlTheme {
                ListForm(
                    ListsContract.Dialog.Form(
                        connection,
                        AdlistType.ALLOW,
                        groups = RuleGroups.Loaded(listOf(default)),
                        chosenIds = emptySet()
                    ),
                    listEvents::add
                )
            }
        }

        compose.onNodeWithText("Without a group, the list applies to nobody.").assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun `a list opens when tapped and its switch turns it off`() {
        showLists(ListsContract.UiState(lists = loaded(adlist)))

        compose.onNodeWithContentDescription("List ${adlist.address}").performClick()
        compose.onNodeWithText(adlist.address).performClick()

        assertThat(listEvents).containsExactly(
            ListsContract.Event.OnSwitch(adlist, enabled = false),
            ListsContract.Event.OnListClick(adlist)
        ).inOrder()
    }

    @Test
    fun `deleting a list names it and the Pi-hole and waits for a confirmation`() {
        showLists(ListsContract.UiState(dialog = ListsContract.Dialog.ConfirmDelete(connection, adlist)))

        compose.onNodeWithText("Delete ${adlist.address} from Living room?", substring = true).assertIsDisplayed()
        compose.onNode(hasText("Delete list") and hasAnyAncestor(isDialog()) and hasClickAction()).performClick()

        assertThat(listEvents).containsExactly(ListsContract.Event.OnDeleteConfirmed)
    }

    @Test
    fun `what is typed into a new list is reported, and its groups can be chosen`() {
        compose.setContent {
            PiHoleControlTheme {
                ListForm(
                    ListsContract.Dialog.Form(
                        connection,
                        AdlistType.BLOCK,
                        groups = RuleGroups.Loaded(listOf(default, kids))
                    ),
                    listEvents::add
                )
            }
        }

        compose.onNodeWithText("Address").performTextInput("a")
        compose.onNodeWithText("Comment").performTextInput("b")
        compose.onNodeWithText("Enabled").performScrollTo().performClick()
        compose.onNodeWithText("Default").performScrollTo().performClick()
        compose.onNode(hasText("Kids", substring = true) and hasClickAction()).performClick()

        assertThat(listEvents).containsAtLeast(
            ListsContract.Event.OnAddressChanged("a"),
            ListsContract.Event.OnCommentChanged("b"),
            ListsContract.Event.OnEnabledChanged(false),
            ListsContract.Event.OnGroupsChanged(setOf(default, kids))
        ).inOrder()
    }

    @Test
    fun `what is typed into a group form is reported`() {
        compose.setContent {
            PiHoleControlTheme {
                GroupForm(GroupsContract.Dialog.Form(connection, original = kids), groupEvents::add)
            }
        }

        compose.onNodeWithText("upstairs").performTextReplacement("attic")
        compose.onNodeWithText("Kids").performTextReplacement("Teens")
        compose.onNodeWithText("Enabled").performScrollTo().performClick()
        compose.onNodeWithText("Delete group").performClick()
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Cancel").performClick()

        // A field that is left reports what it still shows, since nothing here holds the input.
        assertThat(groupEvents).containsAtLeast(
            GroupsContract.Event.OnCommentChanged("attic"),
            GroupsContract.Event.OnNameChanged("Teens"),
            GroupsContract.Event.OnEnabledChanged(true),
            GroupsContract.Event.OnDeleteClick,
            GroupsContract.Event.OnFormConfirmed,
            GroupsContract.Event.OnDismissDialog
        ).inOrder()
    }

    private fun showGroups(state: GroupsContract.UiState) =
        compose.setContent { PiHoleControlTheme { GroupsScreen(state, groupEvents::add) } }

    private fun showLists(state: ListsContract.UiState) =
        compose.setContent { PiHoleControlTheme { ListsScreen(state, listEvents::add) } }

    private fun <T> loaded(vararg items: T) = UIResult.Loaded(Listing(connection, items.toList()))

    private fun group(id: Int, name: String, enabled: Boolean = true, comment: String? = null) =
        GroupEntity(name, comment, enabled, id, dateAdded = "", dateModified = "")
}
