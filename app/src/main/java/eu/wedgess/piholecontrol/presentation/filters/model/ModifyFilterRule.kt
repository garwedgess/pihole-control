package eu.wedgess.piholecontrol.presentation.filters.model

import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import java.util.UUID

sealed class ModifyFilterRule(val rule: String, val ruleType: FilterRuleTypeEntity) {
    data class Add(
        val domain: String,
        val groups: List<Int>,
        val comment: String?,
        val type: FilterRuleTypeEntity
    ) :
        ModifyFilterRule(domain, type)

    data class Update(
        val connectionId: UUID,
        val originalDomain: String,
        val domain: String,
        val groups: List<Int>,
        val comment: String?,
        val enabled: Boolean,
        val originalType: FilterRuleTypeEntity,
        val type: FilterRuleTypeEntity
    ) : ModifyFilterRule(domain, type)
}
