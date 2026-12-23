package eu.wedgess.piholecontrol.data.model.responses.exceptions

import eu.wedgess.piholecontrol.data.model.responses.ApiErrorResponse

class ApiErrorThrowable(val apiErrorResponse: ApiErrorResponse) : Exception() {
    override val message: String = apiErrorResponse.serverError.error?.message
        ?: apiErrorResponse.serverError.session?.message ?: "Unknown"
}
