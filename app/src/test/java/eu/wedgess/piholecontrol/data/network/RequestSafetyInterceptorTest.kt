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

    private fun answerOf(url: String, status: Int = 307, location: String? = null): Response {
        val request = Request.Builder().url(url).build()
        val answer = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("")
            .apply { if (location != null) header("Location", location) }
            .build()
        val chain = mockk<Interceptor.Chain> {
            every { request() } returns request
            every { withRetryOnConnectionFailure(any()) } returns this@mockk
            every { proceed(request) } returns answer
        }
        return RequestSafetyInterceptor.intercept(chain)
    }

    @Test
    fun `a redirect may stay on the server or move to HTTPS on the same host`() {
        listOf("/api/auth/", "http://192.0.2.1/other", "https://192.0.2.1/api", "https://192.0.2.1:8443/api").forEach {
            assertThat(answerOf("http://192.0.2.1/api/auth", location = it).code).isEqualTo(307)
        }
    }

    @Test
    fun `a redirect to another host or port, or away from HTTPS, is refused`() {
        mapOf(
            "http://192.0.2.1/api" to "http://192.0.2.2/api",
            "http://192.0.2.1/api/" to "http://192.0.2.1:8080/api",
            "https://192.0.2.1/api" to "http://192.0.2.1/api",
            "https://192.0.2.1/api/" to "https://192.0.2.1:8443/api",
            "https://192.0.2.1/" to "//192.0.2.2/api"
        ).forEach { (url, location) ->
            assertThrows(IOException::class.java) { answerOf(url, location = location) }
        }
    }

    @Test
    fun `a redirect that names no usable address goes nowhere, and is left as it is`() {
        assertThat(answerOf("http://192.0.2.1/api").code).isEqualTo(307)
        assertThat(answerOf("http://192.0.2.1/api", location = "ftp://192.0.2.2/").code).isEqualTo(307)
    }

    @Test
    fun `the address in an answer that is no redirect does not matter`() {
        assertThat(answerOf("http://192.0.2.1/api", status = 201, location = "http://192.0.2.2/").code).isEqualTo(201)
    }
}
