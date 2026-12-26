package eu.wedgess.piholecontrol.data.model.responses

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PiHoleAdlistsResponseData(val lists: List<AdlistData>) {

    @Serializable
    data class AdlistData(
        val id: Int,
        val address: String,
        val type: String,
        val comment: String? = null,
        val enabled: Boolean,
        val groups: List<Int>,
        val number: Int = 0,
        @SerialName("invalid_domains") val invalidDomains: Int = 0,
        val status: Int = 0
    )
}
