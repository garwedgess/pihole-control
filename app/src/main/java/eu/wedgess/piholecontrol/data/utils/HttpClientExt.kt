package eu.wedgess.piholecontrol.data.utils

import eu.wedgess.piholecontrol.data.model.responses.ApiErrorResponse
import eu.wedgess.piholecontrol.data.model.responses.PiHoleErrorResponseData
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException

/** Turns the answer into [T], or every failure into an exception whose message can be shown. */
internal suspend inline fun <reified T> apiResult(sendRequest: () -> HttpResponse): Result<T> = try {
    Result.success(sendRequest().handleResponse<T>())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e.toShowableException())
}

@PublishedApi
internal suspend fun Exception.toShowableException(): Throwable = when (this) {
    is PiHoleRequestException, is ApiErrorThrowable -> this
    is ResponseException -> toApiError()
    is IOException -> PiHoleRequestException.Unreachable(this)
    else -> PiHoleRequestException.UnexpectedAnswer("The Pi-hole sent an answer the app cannot read.", this)
}

private suspend fun ResponseException.toApiError(): Throwable =
    response.errorBodyOrNull()?.let { ApiErrorThrowable(ApiErrorResponse(it)) }
        ?: PiHoleRequestException.UnexpectedAnswer("The server answered with HTTP ${response.status.value}.", this)

@PublishedApi
internal suspend inline fun <reified T> HttpResponse.handleResponse(): T = when (status) {
    HttpStatusCode.NoContent -> Unit as T
    HttpStatusCode.OK, HttpStatusCode.Created -> body()
    else -> throw ResponseException(this, cachedResponseText = "")
}

/** The error in Pi-hole's own format, or null when this is not from a Pi-hole. */
internal suspend fun HttpResponse.errorBodyOrNull(): PiHoleErrorResponseData? = try {
    body<PiHoleErrorResponseData>()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
