package eu.wedgess.piholecontrol.data.model.responses

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** @property queryTypes how many queries there were of each type. Which types there are depends on the Pi-hole. */
@Serializable
data class PiHoleQueryTypesResponseData(
    @SerialName("types")
    val queryTypes: Map<String, Int>
)
