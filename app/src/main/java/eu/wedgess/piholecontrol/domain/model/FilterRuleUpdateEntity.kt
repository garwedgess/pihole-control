package eu.wedgess.piholecontrol.domain.model

import java.util.UUID

/** @property connectionId the Pi-hole the rule was read from. It is changed there, whichever one is selected now. */
data class FilterRuleUpdateEntity(
    val connectionId: UUID,
    val originalDomain: String,
    val domain: String,
    val groups: List<Int>,
    val comment: String?,
    val enabled: Boolean,
    val originalType: FilterRuleTypeEntity,
    val type: FilterRuleTypeEntity
)
