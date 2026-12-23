package eu.wedgess.piholecontrol.data.api

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.fakes.StatusMockHttpClient
import eu.wedgess.piholecontrol.data.model.requests.PiHoleStatusRequestData
import eu.wedgess.piholecontrol.data.model.responses.ApiErrorResponse
import eu.wedgess.piholecontrol.data.model.responses.PiHoleErrorResponseData
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class StatusApiServiceImplTest {

    private lateinit var defaultHttpClient: HttpClient
    private lateinit var trustAllCertsHttpClient: HttpClient
    private lateinit var target: StatusApiService

    @Before
    fun setup() {
        defaultHttpClient = StatusMockHttpClient.mockSuccessHttpClient()
        trustAllCertsHttpClient = StatusMockHttpClient.mockErrorHttpClient()
        target = StatusApiServiceImpl(requestExecutor(defaultHttpClient, trustAllCertsHttpClient))
    }

    @Test
    fun `fetchStatus - returns success`() = runTest {
        val connection = ConnectionEntity.default.copy(trustAllCerts = false)

        val result = target.fetchStatus(connection)

        assertThat(result.isSuccess).isTrue()
    }

    @Test
    fun `fetchStatus - returns failure`() = runTest {
        val connection = ConnectionEntity.default.copy(trustAllCerts = true)

        val result = target.fetchStatus(connection)

        assertThat(result.isFailure).isTrue()
        val exception = result.exceptionOrNull()
        assertThat(exception).isInstanceOf(ApiErrorThrowable::class.java)
        assertThat((exception as ApiErrorThrowable).apiErrorResponse)
            .isInstanceOf(ApiErrorResponse::class.java)
        assertThat(exception.apiErrorResponse.serverError)
            .isEqualTo(PiHoleErrorResponseData.unauthorized)
    }

    @Test
    fun `enableAdBlocking - returns success`() = runTest {
        val connection = ConnectionEntity.default.copy(trustAllCerts = false)

        val result = target.enableAdBlocking(connection)

        assertThat(result.isSuccess).isTrue()
    }

    @Test
    fun `enableAdBlocking - returns failure`() = runTest {
        val connection = ConnectionEntity.default.copy(trustAllCerts = true)

        val result = target.enableAdBlocking(connection)

        assertThat(result.isFailure).isTrue()
        val exception = result.exceptionOrNull()
        assertThat(exception).isInstanceOf(ApiErrorThrowable::class.java)
        assertThat((exception as ApiErrorThrowable).apiErrorResponse)
            .isInstanceOf(ApiErrorResponse::class.java)
        assertThat(exception.apiErrorResponse.serverError)
            .isEqualTo(PiHoleErrorResponseData.unauthorized)
    }

    @Test
    fun `disableAdBlocking - returns success`() = runTest {
        val connection = ConnectionEntity.default.copy(trustAllCerts = false)

        val result = target.disableAdBlocking(connection, Duration.INFINITE)

        assertThat(result.isSuccess).isTrue()
    }

    @Test
    fun `disableAdBlocking - returns failure`() = runTest {
        val connection = ConnectionEntity.default.copy(trustAllCerts = true)

        val result =
            target.disableAdBlocking(connection, Duration.INFINITE)

        assertThat(result.isFailure).isTrue()
        val exception = result.exceptionOrNull()
        assertThat(exception).isInstanceOf(ApiErrorThrowable::class.java)
        assertThat((exception as ApiErrorThrowable).apiErrorResponse)
            .isInstanceOf(ApiErrorResponse::class.java)
        assertThat(exception.apiErrorResponse.serverError)
            .isEqualTo(PiHoleErrorResponseData.unauthorized)
    }

    @Test
    fun `disableAdBlocking - sends whole seconds, and no timer only for an endless duration`() = runTest {
        assertThat(sentTimerWhenDisabledFor(30.seconds)).isEqualTo(30)
        assertThat(sentTimerWhenDisabledFor(99.hours + 59.minutes)).isEqualTo(359_940)
        assertThat(sentTimerWhenDisabledFor(Duration.INFINITE)).isNull()
    }

    private suspend fun sentTimerWhenDisabledFor(duration: Duration): Long? {
        var sentBody = ""
        val client = HttpClient(
            MockEngine { request ->
                sentBody = request.body.toByteArray().decodeToString()
                respond("{}")
            }
        ) { install(ContentNegotiation) { json() } }

        StatusApiServiceImpl(requestExecutor(client, client)).disableAdBlocking(ConnectionEntity.default, duration)

        val sentRequest = Json.decodeFromString<PiHoleStatusRequestData>(sentBody)
        assertThat(sentRequest.blocking).isFalse()
        return sentRequest.timer
    }
}
