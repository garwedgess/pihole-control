package eu.wedgess.piholecontrol.presentation.filters.model

import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import java.util.UUID

data class FilterRuleIdentity(
    val connectionId: UUID,
    val domain: String,
    val type: FilterRuleTypeEntity
)
