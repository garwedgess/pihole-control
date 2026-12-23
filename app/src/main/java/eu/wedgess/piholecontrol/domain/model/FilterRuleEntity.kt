package eu.wedgess.piholecontrol.domain.model

import java.util.UUID

/** @property connectionId the Pi-hole this rule was read from, and the only one it may be changed on. */
data class FilterRuleEntity(
    val connectionId: UUID,
    val id: Int,
    val enabled: Boolean,
    val comment: String?,
    val dateAdded: String,
    val dateModified: String,
    val domain: String,
    val groups: List<Int>,
    val type: FilterRuleTypeEntity
)
