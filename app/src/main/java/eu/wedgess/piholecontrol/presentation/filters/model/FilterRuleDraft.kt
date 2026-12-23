package eu.wedgess.piholecontrol.presentation.filters.model

import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity

data class FilterRuleDraft(
    val type: FilterRuleTypeEntity,
    val domain: String = "",
    val groups: Set<Int> = emptySet(),
    val comment: String = "",
    val enabled: Boolean = true
)
