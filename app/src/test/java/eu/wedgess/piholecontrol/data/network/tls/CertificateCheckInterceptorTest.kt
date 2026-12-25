package eu.wedgess.piholecontrol.data.network.tls

import io.mockk.every
import io.mockk.mockk
import okhttp3.Interceptor
import okhttp3.Request
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.Socket
import javax.net.ssl.SSLHandshakeException

class CertificateCheckInterceptorTest {

    @Test
    fun `an HTTPS request whose certificate cannot be looked at is not sent`() {
        val request = Request.Builder().url("https://192.0.2.1/api").build()
        val chain = mockk<Interceptor.Chain> {
            every { request() } returns request
            every { connection()?.socket() } returns Socket()
            every { proceed(request) } returns mockk()
        }

        assertThrows(SSLHandshakeException::class.java) { CertificateCheckInterceptor().intercept(chain) }
    }
}
