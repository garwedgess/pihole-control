package eu.wedgess.piholecontrol.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import eu.wedgess.piholecontrol.data.network.RequestLogInterceptor
import eu.wedgess.piholecontrol.data.network.RequestSafetyInterceptor
import eu.wedgess.piholecontrol.data.network.tls.AndroidUserCertificateAuthorities
import eu.wedgess.piholecontrol.data.network.tls.CertificateCheckInterceptor
import eu.wedgess.piholecontrol.data.network.tls.HttpClientProvider
import eu.wedgess.piholecontrol.data.network.tls.PiHoleHttpClients
import eu.wedgess.piholecontrol.data.network.tls.TlsInspector
import eu.wedgess.piholecontrol.domain.repository.CertificateRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpRedirect
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import java.net.Inet4Address
import java.net.InetAddress
import javax.inject.Singleton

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
        .addNetworkInterceptor(CertificateCheckInterceptor())
        .protocols(listOf(Protocol.HTTP_1_1))
        .dns(ip4PreferredDns)
        .build()

    @Provides
    @Singleton
    fun provideHttpClients(okHttpClient: OkHttpClient): HttpClientProvider =
        PiHoleHttpClients(okHttpClient, AndroidUserCertificateAuthorities, ::buildHttpClient)

    @Provides
    @Singleton
    fun provideTlsInspector(okHttpClient: OkHttpClient, dispatcherProvider: DispatcherProvider) =
        TlsInspector(okHttpClient, dispatcherProvider)

    @Provides
    fun provideCertificateRepository(tlsInspector: TlsInspector): CertificateRepository = tlsInspector

    fun buildHttpClient(okHttpClient: OkHttpClient): HttpClient = HttpClient(OkHttp) {
        engine {
            preconfigured = okHttpClient
        }
        installContentNegotiation()
        installRedirect()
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
