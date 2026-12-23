package eu.wedgess.piholecontrol.data.model.responses.exceptions

import eu.wedgess.piholecontrol.data.model.responses.ApiErrorResponse

class ApiErrorThrowable(val apiErrorResponse: ApiErrorResponse) : Exception() {
    override val message: String = with(apiErrorResponse.serverError) {
        error?.run { listOfNotNull(message, hint).joinToString(": ") } ?: session?.message ?: "Unknown"
    }
}
