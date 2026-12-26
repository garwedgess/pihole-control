package eu.wedgess.piholecontrol.data.network

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import timber.log.Timber
import java.io.IOException
import kotlin.time.TimeSource

/**
 * Logs the method, endpoint, status and time of each request, and nothing else.
 *
 * Headers, bodies, query values and the host are never read. They hold passwords, session ids, DNS queries and
 * client names. Path segments are written only when they are part of the Pi-hole API, because rules, groups and
 * DNS records put user data in the path. Do not replace this with a general HTTP logger.
 */
internal object RequestLogInterceptor : Interceptor {

    private val apiSegments = setOf(
        "api", "auth",
        "dns", "blocking",
        "domains", "allow", "deny", "exact", "regex",
        "groups",
        "stats", "summary", "query_types", "upstreams", "top_domains", "top_clients",
        "history", "clients",
        "queries", "suggestions",
        "config", "hosts", "dns/hosts",
        "info", "messages"
    )

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val description = "${request.method} ${request.url.endpoint()}"
        val start = TimeSource.Monotonic.markNow()
        val response = try {
            chain.proceed(request)
        } catch (error: IOException) {
            Timber.w("$description failed after ${start.elapsedNow()}: ${error.javaClass.name}")
            throw error
        }
        val result = "$description returned ${response.code} after ${start.elapsedNow()}"
        if (response.isSuccessful) Timber.d(result) else Timber.w(result)
        return response
    }

    private fun HttpUrl.endpoint(): String =
        pathSegments.joinToString(separator = "/", prefix = "/") { if (it in apiSegments) it else "*" }
}
