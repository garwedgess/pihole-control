package eu.wedgess.piholecontrol.domain.model

/**
 * @property connection the Pi-hole the rule was read from. It is changed there, whichever one is selected now.
 * @property groups null keeps the groups the rule has on the Pi-hole.
 */
data class FilterRuleUpdateEntity(
    val connection: ConnectionEntity,
    val originalDomain: String,
    val domain: String,
    val groups: List<Int>?,
    val comment: String?,
    val enabled: Boolean,
    val originalType: FilterRuleTypeEntity,
    val type: FilterRuleTypeEntity
)
