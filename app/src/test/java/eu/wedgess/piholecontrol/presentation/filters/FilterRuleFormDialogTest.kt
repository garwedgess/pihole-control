package eu.wedgess.piholecontrol.presentation.filters

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.presentation.filters.extensions.toDraft
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.filters.model.FilterRuleDraft
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.filters.tab.model.FilterRuleInfo
import eu.wedgess.piholecontrol.presentation.filters.view.components.FilterDialogs
import eu.wedgess.piholecontrol.presentation.filters.view.components.dialogs.FilterRuleForm
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.utils.UiText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PHC-014, PHC-029. What the form and the dialogs say, and what can be tapped. The form is shown without its dialog,
 * because a labelled text field in a dialog never settles in this test environment.
 */
@RunWith(AndroidJUnit4::class)
class FilterRuleFormDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val connection = ConnectionEntity.default.copy(name = "Living room")
    private val events = mutableListOf<FiltersContract.Event>()
    private val form = FilterDialogType.RuleForm(
        connection = connection,
        draft = FilterRuleDraft(type = FilterRuleTypeEntity.DENY, domain = "ads.example", groups = setOf(0)),
        groups = RuleGroups.Loaded(listOf(group(0, "Default"), group(1, "Kids", isEnabled = false)))
    )
    private val rule = FilterRuleInfo(
        connection = connection,
        id = 1,
        enabled = true,
        comment = null,
        dateAdded = "",
        dateModified = "",
        domain = "ads.example",
        groups = listOf(0),
        type = FilterRuleTypeEntity.DENY
    )

    @Test
    fun `the form names its Pi-hole and can be confirmed`() {
        show(form)

        composeRule.onNodeWithText("On Living room").assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertIsEnabled().performClick()
        assertThat(events).containsExactly(FiltersContract.Event.OnRuleFormConfirmed)
    }

    @Test
    fun `while groups load the form says so and cannot be confirmed`() {
        show(form.copy(groups = RuleGroups.Loading))

        composeRule.onNodeWithText("Loading groups…").assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertIsNotEnabled()
    }

    @Test
    fun `groups that could not be loaded can be tried again`() {
        show(form.copy(groups = RuleGroups.Unavailable))

        composeRule.onNodeWithText("Add").assertIsNotEnabled()
        composeRule.onNodeWithText("Retry").performClick()
        assertThat(events).containsExactly(FiltersContract.Event.OnRetryLoadingGroups)
    }

    @Test
    fun `without a group the form says what that means`() {
        show(form.copy(draft = form.draft.copy(groups = emptySet())))

        composeRule.onNodeWithText("No group is chosen. A rule without a group applies to no client.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertIsNotEnabled()
    }

    @Test
    fun `a group that is off is named so, with what that means`() {
        show(form.copy(draft = form.draft.copy(groups = setOf(1))))

        composeRule.onNodeWithText("Kids (off)").assertIsDisplayed()
        composeRule.onNodeWithText("All chosen groups are off, so the rule has no effect.").assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertIsEnabled()
    }

    @Test
    fun `while saving nothing can be confirmed again`() {
        show(form.copy(isSaving = true))

        composeRule.onNodeWithText("Saving…").assertIsNotEnabled()
    }

    @Test
    fun `a problem is shown next to the input`() {
        show(form.copy(problem = UiText.DynamicString("The Pi-hole cannot be reached.")))

        composeRule.onNodeWithText("The Pi-hole cannot be reached.").assertIsDisplayed()
        composeRule.onNodeWithText("ads.example").assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertIsEnabled()
    }

    @Test
    fun `the details name the Pi-hole and the groups`() {
        showDialog(FilterDialogType.ShowFilterRuleInfo(rule, form.groups))

        composeRule.onNodeWithText("Living room").assertIsDisplayed()
        composeRule.onNodeWithText("Default").assertIsDisplayed()
    }

    @Test
    fun `the details of a rule without a group say that it has no effect`() {
        showDialog(FilterDialogType.ShowFilterRuleInfo(rule.copy(groups = emptyList()), form.groups))

        composeRule.onNodeWithText("No group. Applies to no client.").assertIsDisplayed()
    }

    @Test
    fun `the details say so when the groups of the rule are gone`() {
        showDialog(FilterDialogType.ShowFilterRuleInfo(rule.copy(groups = listOf(99)), form.groups))

        composeRule.onNodeWithText("Its groups no longer exist on this Pi-hole. Applies to no client.")
            .assertIsDisplayed()
    }

    @Test
    fun `groups that cannot be loaded do not hide that a rule has none`() {
        val rule = rule.copy(groups = emptyList())
        show(form.copy(original = rule, draft = rule.toDraft(), groups = RuleGroups.Unavailable))

        composeRule.onNodeWithText("The groups could not be loaded. The rule has none, so it applies to no client.")
            .assertIsDisplayed()
    }

    @Test
    fun `deleting several rules names their number and their Pi-hole`() {
        val rules = setOf(rule.identity, rule.copy(domain = "tracker.example").identity)
        showDialog(FilterDialogType.OnConfirmSelectedFiltersDelete(rules))

        composeRule.onNodeWithText("Delete the 2 selected rules from Living room? This cannot be undone.")
            .assertIsDisplayed()
    }

    private fun show(form: FilterDialogType.RuleForm) {
        val domainFocus = FocusRequester()
        composeRule.setContent {
            PiHoleControlTheme { FilterRuleForm(form, domainFocus = domainFocus, onEvent = events::add) }
        }
    }

    private fun showDialog(dialog: FilterDialogType) = composeRule.setContent {
        PiHoleControlTheme { FilterDialogs(dialogType = dialog, onEvent = events::add) }
    }

    private fun group(id: Int, name: String, isEnabled: Boolean = true) =
        GroupEntity(name = name, comment = null, enabled = isEnabled, id = id, dateAdded = "", dateModified = "")
}
