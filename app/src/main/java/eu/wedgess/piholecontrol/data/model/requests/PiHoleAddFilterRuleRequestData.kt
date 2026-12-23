package eu.wedgess.piholecontrol.data.model.requests

import kotlinx.serialization.Serializable

/**
 * @property groups null leaves them out of the request. A Pi-hole then keeps the groups of a rule it changes, and puts
 * a new rule in the Default group.
 */
@Serializable
data class PiHoleAddFilterRuleRequestData(
    val domain: String,
    val comment: String,
    val groups: List<Int>? = null,
    val enabled: Boolean
)
