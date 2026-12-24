package eu.wedgess.piholecontrol.data.api

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.fakes.AuthMockHttpClient
import eu.wedgess.piholecontrol.data.model.responses.ApiErrorResponse
import eu.wedgess.piholecontrol.data.model.responses.PiHoleErrorResponseData
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.fakes.FAILING_CONNECTION
import eu.wedgess.piholecontrol.fakes.SuccessOrErrorClients
import io.ktor.client.HttpClient
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class AuthApiServiceImplTest {

    private lateinit var defaultHttpClient: HttpClient
    private lateinit var errorHttpClient: HttpClient
    private lateinit var target: AuthApiService

    @Before
    fun setup() {
        defaultHttpClient = AuthMockHttpClient.mockSuccessHttpClient()
        errorHttpClient = AuthMockHttpClient.mockErrorHttpClient()
        target = AuthApiServiceImpl(SuccessOrErrorClients(defaultHttpClient, errorHttpClient))
    }

    @Test
    fun `generateSessionId - returns success`() = runTest {
        val connection = ConnectionEntity.default

        val result = target.generateSessionId(connection)

        assertThat(result.isSuccess).isTrue()
    }

    @Test
    fun `generateSessionId - returns failure`() = runTest {
        val connection = ConnectionEntity.default.copy(name = FAILING_CONNECTION)

        val result = target.generateSessionId(connection)

        assertThat(result.isFailure).isTrue()
        val exception = result.exceptionOrNull()
        assertThat(exception).isInstanceOf(ApiErrorThrowable::class.java)
        assertThat((exception as ApiErrorThrowable).apiErrorResponse)
            .isInstanceOf(ApiErrorResponse::class.java)
        assertThat(exception.apiErrorResponse.serverError)
            .isEqualTo(PiHoleErrorResponseData.unauthorized)
    }
}
