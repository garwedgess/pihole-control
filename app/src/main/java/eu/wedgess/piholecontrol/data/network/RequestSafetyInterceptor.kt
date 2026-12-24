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
 * - Ktor follows redirects with the same headers and body, so a redirect elsewhere would hand it the session or the
 *   password. It may only add or drop a trailing slash, or move to HTTPS on the same host. Another path can be another
 *   service behind the same proxy, so that is refused too.
 */
object RequestSafetyInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val isChange = request.method != "GET"
        if (isChange) chain.connectionPool.evictAll()
        val response = chain.withRetryOnConnectionFailure(!isChange).proceed(request)
        if (response.isRedirectElsewhere(request)) {
            response.close()
            throw IOException("Redirect to another address refused")
        }
        return response
    }

    private fun Response.isRedirectElsewhere(request: Request): Boolean {
        if (!isRedirect) return false
        val target = header("Location")?.let(request.url::resolve) ?: return false
        return !request.url.isSameServerAs(target) || !request.url.isSamePathAs(target)
    }

    /** From HTTPS only to the same port over HTTPS. From HTTP also to HTTPS, on any port. */
    private fun HttpUrl.isSameServerAs(target: HttpUrl): Boolean {
        if (host != target.host) return false
        return if (isHttps) target.isHttps && port == target.port else target.isHttps || port == target.port
    }

    private fun HttpUrl.isSamePathAs(target: HttpUrl): Boolean =
        encodedPath.removeSuffix("/") == target.encodedPath.removeSuffix("/")
}
