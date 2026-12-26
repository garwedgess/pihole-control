package eu.wedgess.piholecontrol.data.model.responses

import kotlinx.serialization.Serializable

/** What a Pi-hole says it did with each item of a change. It answers 201 also when an item failed. */
@Serializable
data class PiHoleProcessedResponseData(val processed: Processed) {

    @Serializable
    data class Processed(val success: List<Success>, val errors: List<Error>)

    @Serializable
    data class Success(val item: String)

    @Serializable
    data class Error(val item: String, val error: String)
}
