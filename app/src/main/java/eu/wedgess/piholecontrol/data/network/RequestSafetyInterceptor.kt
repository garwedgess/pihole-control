package eu.wedgess.piholecontrol.data.network

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okio.IOException

/**
 * Keeps a request with the Pi-hole it is for.
 *
 * - OkHttp repeats a request when a connection breaks. For a change that may already have been made, it must not.
 *   A connection that the Pi-hole closed while it was idle would then fail the change, so a change gets a new one.
 * - Ktor follows redirects with the same headers and body, so a redirect to another server would hand it the session or
 *   the password. Only a move to HTTPS on the same host is allowed.
 */
object RequestSafetyInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val isChange = request.method != "GET"
        if (isChange) chain.connectionPool.evictAll()
        val response = chain.withRetryOnConnectionFailure(!isChange).proceed(request)
        if (response.isRedirectToAnotherServer(request)) {
            response.close()
            throw IOException("Redirect to another server refused")
        }
        return response
    }

    private fun Response.isRedirectToAnotherServer(request: Request): Boolean {
        if (!isRedirect) return false
        val target = header("Location")?.let(request.url::resolve) ?: return false
        return !request.url.isSameServerAs(target)
    }

    private fun HttpUrl.isSameServerAs(target: HttpUrl): Boolean =
        host == target.host && (port == target.port || (!isHttps && target.isHttps))
}
