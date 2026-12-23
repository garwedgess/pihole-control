package eu.wedgess.piholecontrol.presentation.filters.model

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity

data class FilterRuleIdentity(
    val connection: ConnectionEntity,
    val domain: String,
    val type: FilterRuleTypeEntity
)
