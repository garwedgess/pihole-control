package eu.wedgess.piholecontrol.data.network

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.di.NetworkModule
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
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
        val clients = listOf(
            NetworkModule.provideHttpClient(NetworkModule.provideOkHttpClient()),
            NetworkModule.provideAllowSelfSignedCertsHttpClient(NetworkModule.provideOkHttpClient())
        )
        MockWebServer().use { server ->
            server.start()
            clients.forEach { client ->
                repeat(2) {
                    server.enqueue(
                        MockResponse.Builder().addHeader("Cache-Control", "max-age=600").body("private").build()
                    )
                    assertThat(client.get(server.url("/api/queries").toString()).bodyAsText()).isEqualTo("private")
                }
            }

            assertThat(server.requestCount).isEqualTo(4)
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
