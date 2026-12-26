package eu.wedgess.piholecontrol.data.model.requests

import kotlinx.serialization.Serializable

/** @property address only sent when adding. A Pi-hole keeps the address of a list for good. */
@Serializable
data class PiHoleAdlistRequestData(
    val address: String? = null,
    val comment: String,
    val groups: List<Int>,
    val enabled: Boolean
)
