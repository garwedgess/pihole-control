package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.api.AuthApiService
import eu.wedgess.piholecontrol.data.mappers.toEntity
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.domain.model.AuthSessionStatusEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val api: AuthApiService,
    private val connectionSessions: ConnectionSessions,
    private val dispatcherProvider: DispatcherProvider
) : AuthRepository {

    override suspend fun generateSessionId(
        connection: ConnectionEntity
    ): Result<AuthSessionStatusEntity> = withContext(dispatcherProvider.io) {
        api.generateSessionId(connection).map { it.toEntity() }
    }

    override fun allowSignInAgain(connectionId: UUID) = connectionSessions.forgetRefusedSignIn(connectionId)
}
