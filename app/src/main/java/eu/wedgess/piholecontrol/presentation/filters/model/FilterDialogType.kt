package eu.wedgess.piholecontrol.presentation.filters.model

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.filters.tab.model.FilterRuleInfo
import eu.wedgess.piholecontrol.utils.UiText

/** Every dialog keeps the Pi-hole it was opened for, so selecting another one does not redirect it. */
sealed interface FilterDialogType {
    data object None : FilterDialogType

    /**
     * The form to add a rule, or to change [original] when there is one.
     *
     * @property problem why the last attempt to save it did not succeed.
     */
    data class RuleForm(
        val connection: ConnectionEntity,
        val draft: FilterRuleDraft,
        val original: FilterRuleInfo? = null,
        val groups: RuleGroups = RuleGroups.Loading,
        val isSaving: Boolean = false,
        val problem: UiText? = null
    ) : FilterDialogType {

        /** The chosen groups that exist on this Pi-hole. */
        val chosenGroups
            get() = (groups as? RuleGroups.Loaded)?.groups.orEmpty().filter { it.id in draft.groups }

        /** Leaving the groups alone needs no knowledge of them, so it works when they cannot be loaded. */
        val keepsGroups get() = original != null && draft.groups == original.groups.toSet()

        /** A new choice of groups has to contain one, because a rule without a group applies to nobody. */
        val canConfirm get() = !isSaving && draft.domain.isNotBlank() && (keepsGroups || chosenGroups.isNotEmpty())
    }

    data class ShowFilterRuleInfo(
        val filterRule: FilterRuleInfo,
        val groups: RuleGroups = RuleGroups.Loading
    ) : FilterDialogType

    data class OnConfirmFilterDelete(val filterRule: FilterRuleInfo) : FilterDialogType
    data class OnConfirmSelectedFiltersDelete(val rules: Set<FilterRuleIdentity>) : FilterDialogType
    data class SelectedRulesNotDeleted(val piHole: String, val domains: List<String>) : FilterDialogType
}
