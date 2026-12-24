package eu.wedgess.piholecontrol.data.model.responses.exceptions

import eu.wedgess.piholecontrol.data.model.responses.ApiErrorResponse
import eu.wedgess.piholecontrol.domain.model.HttpFailure
import kotlin.time.Duration

class ApiErrorThrowable(
    val apiErrorResponse: ApiErrorResponse,
    override val httpStatus: Int? = null,
    override val retryAfter: Duration? = null
) : Exception(), HttpFailure {
    override val message: String = with(apiErrorResponse.serverError) {
        error?.run { listOfNotNull(message, hint).joinToString(": ") } ?: session?.message ?: "Unknown"
    }
}
