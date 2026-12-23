package eu.wedgess.piholecontrol.domain.model

/** @property connection the Pi-hole this was read from, and the only one it may be changed on. */
data class FilterRuleEntity(
    val connection: ConnectionEntity,
    val id: Int,
    val enabled: Boolean,
    val comment: String?,
    val dateAdded: String,
    val dateModified: String,
    val domain: String,
    val groups: List<Int>,
    val type: FilterRuleTypeEntity
)
