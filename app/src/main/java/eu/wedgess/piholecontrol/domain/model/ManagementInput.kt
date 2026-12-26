package eu.wedgess.piholecontrol.domain.model

/** What the user can say about a group. */
data class GroupInput(val name: String, val comment: String, val enabled: Boolean)

/** @property groups the groups the list applies to, or null to keep the ones it has. */
data class AdlistInput(val comment: String, val enabled: Boolean, val groups: List<Int>?)
