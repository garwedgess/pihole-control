package eu.wedgess.piholecontrol.data.network

import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okio.IOException
import org.junit.Assert.assertThrows
import org.junit.Test

class RequestSafetyInterceptorTest {

    private fun answerOf(url: String, status: Int = 307, vararg locations: String): Response {
        val request = Request.Builder().url(url).build()
        val answer = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("")
            .apply { locations.forEach { addHeader("Location", it) } }
            .build()
        val chain = mockk<Interceptor.Chain> {
            every { request() } returns request
            every { withRetryOnConnectionFailure(any()) } returns this@mockk
            every { proceed(request) } returns answer
        }
        return RequestSafetyInterceptor.intercept(chain)
    }

    @Test
    fun `a redirect may add or drop a trailing slash and move to HTTPS on the same host`() {
        listOf(
            "/api/auth/",
            "http://192.0.2.1/api/auth?again=1",
            "https://192.0.2.1/api/auth",
            "https://192.0.2.1:8443/api/auth/"
        ).forEach {
            assertThat(answerOf("http://192.0.2.1/api/auth", locations = arrayOf(it)).code).isEqualTo(307)
        }
    }

    @Test
    fun `a redirect to another host or port, or away from HTTPS, is refused`() {
        mapOf(
            "http://192.0.2.1/api" to "http://192.0.2.2/api",
            "http://192.0.2.1/api/" to "http://192.0.2.1:8080/api",
            "https://192.0.2.1/api" to "http://192.0.2.1/api",
            "https://192.0.2.1:8443/api" to "http://192.0.2.1:8443/api",
            "https://192.0.2.1/api/" to "https://192.0.2.1:8443/api",
            "https://192.0.2.1/" to "//192.0.2.2/api"
        ).forEach { (url, location) ->
            assertThrows(url, IOException::class.java) { answerOf(url, locations = arrayOf(location)) }
        }
    }

    /** A proxy can serve other things beside the Pi-hole, which must not be handed its session or password. */
    @Test
    fun `a redirect to another path on the same server is refused`() {
        listOf("/other", "https://192.0.2.1/other/api/auth", "/api", "/api/auth/more").forEach {
            assertThrows(it, IOException::class.java) { answerOf("http://192.0.2.1/api/auth", locations = arrayOf(it)) }
        }
    }

    /** What cannot be checked is not followed: another library may read it as an address after all. */
    @Test
    fun `a redirect without exactly one usable address is refused`() {
        listOf(
            emptyArray(),
            arrayOf("ftp://192.0.2.2/"),
            arrayOf("ws://192.0.2.2/api"),
            arrayOf("wss://192.0.2.2/api"),
            arrayOf("http://192.0.2.2/api", "/api"),
            arrayOf("/api", "/api")
        ).forEach {
            assertThrows(it.joinToString(), IOException::class.java) {
                answerOf("http://192.0.2.1/api", locations = it)
            }
        }
    }

    @Test
    fun `an allowed redirect is passed on as the one address that was checked`() {
        val answer = answerOf("http://192.0.2.1/api/auth", locations = arrayOf("/api/auth/"))

        assertThat(answer.headers("Location")).containsExactly("http://192.0.2.1/api/auth/")
    }

    @Test
    fun `the address in an answer that is no redirect does not matter`() {
        val answer = answerOf("http://192.0.2.1/api", status = 201, locations = arrayOf("http://192.0.2.2/"))

        assertThat(answer.code).isEqualTo(201)
    }
}
