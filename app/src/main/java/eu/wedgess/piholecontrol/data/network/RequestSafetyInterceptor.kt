package eu.wedgess.piholecontrol.data.network

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okio.IOException

/** An answer sent the app to an address it does not follow. Nothing was sent there. */
class RedirectRefused : IOException("Redirect to another address refused")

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
        return if (response.isRedirect) response.withCheckedTarget(request) else response
    }

    /**
     * Ktor reads the address with its own parser, and takes the first of several where OkHttp takes the last. So it is
     * given exactly the one address that was checked, and anything that cannot be checked is refused.
     */
    private fun Response.withCheckedTarget(request: Request): Response {
        val target = headers("Location").singleOrNull()?.let(request.url::resolve)
        if (target == null || !request.url.isSameServerAs(target) || !request.url.isSamePathAs(target)) {
            close()
            throw RedirectRefused()
        }
        return newBuilder().header("Location", target.toString()).build()
    }

    /** From HTTPS only to the same port over HTTPS. From HTTP also to HTTPS, on any port. */
    private fun HttpUrl.isSameServerAs(target: HttpUrl): Boolean {
        if (host != target.host) return false
        return if (isHttps) target.isHttps && port == target.port else target.isHttps || port == target.port
    }

    private fun HttpUrl.isSamePathAs(target: HttpUrl): Boolean =
        encodedPath.removeSuffix("/") == target.encodedPath.removeSuffix("/")
}
