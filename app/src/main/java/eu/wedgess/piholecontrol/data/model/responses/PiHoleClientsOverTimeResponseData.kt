package eu.wedgess.piholecontrol.data.model.responses

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PiHoleClientsOverTimeResponseData(
    @SerialName("history") val history: List<PiHoleClientsOverTimeHistoryData> = listOf(),
    @SerialName("clients") val clients: Map<String, PiHoleClientsOverTimeClientData>,
    @SerialName("took") val took: Double? = null
) {

    @Serializable
    data class PiHoleClientsOverTimeHistoryData(
        /** In seconds. The API documentation says "number", so it may have decimals. */
        @SerialName("timestamp") val timestamp: Double,
        @SerialName("data") val data: Map<String, Int> = emptyMap()
    )

    @Serializable
    data class PiHoleClientsOverTimeClientData(
        val name: String? = null,
        val total: Int
    )
}
