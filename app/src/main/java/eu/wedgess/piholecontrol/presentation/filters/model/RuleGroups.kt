package eu.wedgess.piholecontrol.presentation.filters.model

import eu.wedgess.piholecontrol.domain.model.GroupEntity

/** The groups of the Pi-hole that a rule belongs to. */
sealed interface RuleGroups {
    data object Loading : RuleGroups
    data object Unavailable : RuleGroups
    data class Loaded(val groups: List<GroupEntity>) : RuleGroups
}
