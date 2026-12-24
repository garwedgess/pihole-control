package eu.wedgess.piholecontrol.data.network

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.network.tls.PiHoleHttpClients
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.URLProtocol
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** PHC-059. Answers of a Pi-hole hold sessions and query histories, so none of them is kept on disk. */
@RunWith(AndroidJUnit4::class)
class NoDiskCacheTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `an answer that may be cached is still asked for again, and nothing is written`(): Unit = runBlocking {
        // Every kind of client that the app makes.
        val provider = PiHoleHttpClients(
            okHttpClient = NetworkModule.provideOkHttpClient(),
            userAuthorities = { emptyList() },
            buildClient = NetworkModule::buildHttpClient
        )
        val https = ConnectionEntity.default.copy(protocol = URLProtocol.HTTPS)
        val clients = listOf(
            CertificateTrust.Standard,
            CertificateTrust.UserAuthorities,
            CertificateTrust.Approved("synthetic-fingerprint")
        ).map { provider.clientFor(https.copy(certificateTrust = it)) }
        MockWebServer().use { server ->
            server.start()
            assertThat(clients.toSet()).hasSize(clients.size)
            clients.forEach { client ->
                repeat(2) {
                    server.enqueue(
                        MockResponse.Builder().addHeader("Cache-Control", "max-age=600").body("private").build()
                    )
                    assertThat(client.get(server.url("/api/queries").toString()).bodyAsText()).isEqualTo("private")
                }
            }

            assertThat(server.requestCount).isEqualTo(clients.size * 2)
        }
        assertThat(context.cacheDir.walk().filter(File::isFile).toList()).isEmpty()
    }

    @Test
    fun `the cache of an earlier version is removed, and nothing beside it`() {
        val old = File(context.cacheDir, "ktor/journal").apply { parentFile?.mkdirs() }
        old.writeText("private")
        val other = File(context.cacheDir, "other").apply { writeText("kept") }

        removeHttpCacheOfEarlierVersions(context.cacheDir)

        assertThat(old.parentFile?.exists()).isFalse()
        assertThat(other.exists()).isTrue()
    }
}
