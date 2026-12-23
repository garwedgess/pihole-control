package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.AuthApiService
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAuthSessionStatusResponseData
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Test

class AuthRepositoryImplTest {

    private val api = mockk<AuthApiService>()
    private val connectionSessions = mockk<ConnectionSessions>(relaxed = true)
    private val repository = AuthRepositoryImpl(api, connectionSessions, TestDispatcherProvider())
    private val connection = ConnectionEntity.default

    @Test
    fun `generateSessionId - returns the new session`() = runTest {
        val answer = Json.decodeFromString<PiHoleAuthSessionStatusResponseData>(
            """{"session":{"valid":true,"totp":false,"sid":"session-id","csrf":"csrf","validity":1800},"took":0.1}"""
        )
        coEvery { api.generateSessionId(connection) } returns Result.success(answer)

        assertThat(repository.generateSessionId(connection).getOrThrow().sid).isEqualTo("session-id")
    }

    @Test
    fun `generateSessionId - passes the failure on`() = runTest {
        val error = Exception("refused")
        coEvery { api.generateSessionId(connection) } returns Result.failure(error)

        assertThat(repository.generateSessionId(connection).exceptionOrNull()).isEqualTo(error)
    }

    @Test
    fun `allowSignInAgain - forgets the refusal of that connection`() {
        repository.allowSignInAgain(connection.id)

        verify(exactly = 1) { connectionSessions.forgetRefusedSignIn(connection.id) }
    }
}
