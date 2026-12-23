@file:Suppress("DEPRECATION")

package eu.wedgess.piholecontrol.di

import android.annotation.SuppressLint
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import eu.wedgess.piholecontrol.data.network.RequestLogInterceptor
import eu.wedgess.piholecontrol.data.network.RequestSafetyInterceptor
import eu.wedgess.piholecontrol.data.utils.AllCertsTrustManager
import eu.wedgess.piholecontrol.di.annotations.DefaultHttpClient
import eu.wedgess.piholecontrol.di.annotations.TrustAllCertificatesHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpRedirect
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import org.apache.http.conn.ssl.AllowAllHostnameVerifier
import java.io.File
import java.net.Inet4Address
import java.net.InetAddress
import javax.inject.Singleton
import javax.net.ssl.SSLContext

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private val ip4PreferredDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> =
            Dns.SYSTEM.lookup(hostname).sortedByDescending { it is Inet4Address }
    }

    /** OkHttp repeats any request at once when a proxy answers 503 with "Retry-After: 0". A change must not be. */
    private fun withoutInvitationToRepeat(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (chain.request().method == "GET") return response
        return response.newBuilder().removeHeader("Retry-After").build()
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient
        .Builder()
        .addInterceptor(RequestLogInterceptor)
        .addInterceptor(RequestSafetyInterceptor)
        .addNetworkInterceptor(::withoutInvitationToRepeat)
        .protocols(listOf(Protocol.HTTP_1_1))
        .dns(ip4PreferredDns)
        .build()

    @Provides
    @DefaultHttpClient
    @Singleton
    fun provideHttpClient(
        okHttpClient: OkHttpClient,
        @ApplicationContext context: Context
    ): HttpClient {
        return HttpClient(OkHttp) {
            engine {
                config {
                    cache(Cache(File(context.cacheDir, "ktor"), 10 * 1024 * 1024))
                }
                preconfigured = okHttpClient
            }
            installContentNegotiation()
            installRedirect()
        }
    }

    @SuppressLint("AllowAllHostnameVerifier")
    @Provides
    @TrustAllCertificatesHttpClient
    @Singleton
    fun provideAllowSelfSignedCertsHttpClient(
        okHttpClient: OkHttpClient,
        @ApplicationContext context: Context
    ): HttpClient {
        val trustManager = AllCertsTrustManager()
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(trustManager), null)
        }

        return HttpClient(OkHttp) {
            engine {
                config {
                    cache(Cache(File(context.cacheDir, "ktor"), 10 * 1024 * 1024))
                }
                preconfigured = okHttpClient.newBuilder()
                    .sslSocketFactory(
                        sslSocketFactory = sslContext.socketFactory,
                        trustManager = trustManager
                    )
                    .hostnameVerifier(AllowAllHostnameVerifier())
                    .build()
            }
            installContentNegotiation()
            installRedirect()
        }
    }

    fun <T : HttpClientEngineConfig> HttpClientConfig<T>.installContentNegotiation() =
        install(ContentNegotiation) {
            json(
                Json {
                    prettyPrint = true
                    isLenient = true
                    ignoreUnknownKeys = true
                }
            )
        }

    private fun <T : HttpClientEngineConfig> HttpClientConfig<T>.installRedirect() =
        install(HttpRedirect) {
            checkHttpMethod = false
        }
}
