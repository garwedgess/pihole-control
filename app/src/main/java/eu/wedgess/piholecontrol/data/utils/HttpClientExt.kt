package eu.wedgess.piholecontrol.data.utils

import eu.wedgess.piholecontrol.data.model.responses.ApiErrorResponse
import eu.wedgess.piholecontrol.data.model.responses.PiHoleErrorResponseData
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.data.network.RedirectRefused
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.HttpRequest
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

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
    is RedirectRefused -> PiHoleRequestException.Redirected(this)
    is IOException -> PiHoleRequestException.Unreachable(this)
    else -> PiHoleRequestException.UnexpectedAnswer("The Pi-hole sent an answer the app cannot read.", this)
}

private suspend fun ResponseException.toApiError(): Throwable {
    val explanation = response.errorBodyOrNull()?.takeIf { it.error != null || it.session != null }
    val retryAfter = response.retryAfter()
    val isChange = response.request.changesThePiHole()
    return when {
        explanation != null -> ApiErrorThrowable(ApiErrorResponse(explanation), response.status.value, retryAfter)
        isChange && response.status == HttpStatusCode.NotFound -> PiHoleRequestException.NotFound(this)
        else -> PiHoleRequestException.UnexpectedAnswer(
            message = "The server answered with HTTP ${response.status.value}.",
            cause = this,
            httpStatus = response.status.value,
            retryAfter = retryAfter,
            // A refusal is certain. A failure on the way back says nothing about what was done.
            isAboutChange = isChange && response.status.value >= HttpStatusCode.InternalServerError.value
        )
    }
}

/** The header can also hold a date, which would need the clocks of both sides to agree. That form is ignored. */
private fun HttpResponse.retryAfter(): Duration? =
    headers[HttpHeaders.RetryAfter]?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.seconds

@PublishedApi
internal suspend inline fun <reified T> HttpResponse.handleResponse(): T = when (status) {
    HttpStatusCode.NoContent -> Unit as T
    HttpStatusCode.OK, HttpStatusCode.Created -> {
        // A Pi-hole confirms every deletion with 204. Another answer comes from something in between.
        if (request.method == HttpMethod.Delete) {
            throw PiHoleRequestException.UnexpectedAnswer(
                "The Pi-hole did not confirm the deletion.",
                isAboutChange = true
            )
        }
        readBody()
    }
    else -> throw ResponseException(this, cachedResponseText = "")
}

@PublishedApi
internal suspend inline fun <reified T> HttpResponse.readBody(): T = try {
    body()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    if (!request.changesThePiHole()) throw e
    throw PiHoleRequestException.UnexpectedAnswer(
        "The Pi-hole sent an answer the app cannot read.",
        e,
        isAboutChange = true
    )
}

/**
 * Signing in is sent with POST too, but changes nothing that the user asked for. Only that POST is left out: a rule
 * can be called "auth", and its path then ends the same way.
 */
@PublishedApi
internal fun HttpRequest.changesThePiHole(): Boolean =
    method != HttpMethod.Get && !(method == HttpMethod.Post && url.encodedPath.endsWith("/auth"))

/** The error in Pi-hole's own format, or null when this is not from a Pi-hole. */
internal suspend fun HttpResponse.errorBodyOrNull(): PiHoleErrorResponseData? = try {
    body<PiHoleErrorResponseData>()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
