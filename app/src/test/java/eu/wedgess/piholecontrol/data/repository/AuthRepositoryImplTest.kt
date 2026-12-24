package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import eu.wedgess.piholecontrol.data.api.AuthApiService
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test

class AuthRepositoryImplTest {

    private val api = mockk<AuthApiService>()
    private val connectionSessions = mockk<ConnectionSessions>(relaxed = true)
    private val repository = AuthRepositoryImpl(api, connectionSessions, TestDispatcherProvider())
    private val connection = ConnectionEntity.default

    @Test
    fun `allowSignInAgain - forgets the refusal of that connection`() {
        repository.allowSignInAgain(connection.id)

        verify(exactly = 1) { connectionSessions.forgetRefusedSignIn(connection.id) }
    }
}
