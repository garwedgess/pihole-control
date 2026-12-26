package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.data.network.tls.HttpClientProvider
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ConnectionChanged
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

class ConnectionRepositoryImpl @Inject constructor(
    private val connectionDao: ConnectionDao,
    private val connectionSessions: ConnectionSessions,
    private val httpClients: HttpClientProvider,
    private val dispatcherProvider: DispatcherProvider
) : ConnectionRepository {

    override suspend fun insert(
        connection: ConnectionEntity,
        sessionId: String
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            connectionDao.insert(connection, sessionId)
            Unit
        }
    }

    override fun fetchAll(): Flow<Result<List<ConnectionEntity>>> =
        connectionDao.fetchAllAsFlow()
            .distinctUntilChanged()
            .resultOf()

    override suspend fun fetchEvery(): Result<List<ConnectionEntity>> =
        withContext(dispatcherProvider.io) {
            resultOf { connectionDao.fetchEvery() }
        }

    override fun countUnreadable(): Flow<Result<Int>> =
        connectionDao.countUnreadableAsFlow()
            .distinctUntilChanged()
            .resultOf()

    override suspend fun deleteUnreadable(): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf { connectionDao.deleteUnreadable() }
    }

    override fun fetchActiveFlow(): Flow<Result<ConnectionEntity>> =
        connectionDao.fetchActiveFlow()
            .map { it ?: ConnectionEntity.default }
            // Storing a renewed session changes the table but not the connection. It must not restart all polling.
            .distinctUntilChanged()
            .resultOf()

    override suspend fun checkHasConnections(): Result<Boolean> =
        withContext(dispatcherProvider.io) {
            resultOf { connectionDao.checkNotEmpty() }
        }

    override suspend fun fetchById(id: UUID): Result<ConnectionEntity> =
        withContext(dispatcherProvider.io) {
            resultOf { connectionDao.fetchById(id) }
        }

    override suspend fun fetchActive(): Result<ConnectionEntity> =
        withContext(dispatcherProvider.io) {
            resultOf { connectionDao.fetchActive() ?: ConnectionEntity.default }
        }

    override suspend fun replace(
        original: ConnectionEntity,
        replacement: ConnectionEntity,
        sessionId: String
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            val isReplaced = connectionDao.replace(original, replacement, sessionId)
            if (!isReplaced) throw ConnectionChanged()
            connectionSessions.forgetRefusedSignIn(original.id)
            httpClients.forget(original.id)
        }
    }

    override suspend fun rename(
        original: ConnectionEntity,
        name: String
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            if (!connectionDao.rename(original, name)) throw ConnectionChanged()
        }
    }

    override suspend fun setActiveById(
        id: UUID
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            connectionDao.setActive(id)
            Unit
        }
    }

    override suspend fun deleteById(id: UUID): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            connectionDao.delete(id)
            connectionSessions.forgetRefusedSignIn(id)
            httpClients.forget(id)
            Unit
        }
    }

    override suspend fun deleteAllMarkedForDeletion(): Result<Unit> =
        withContext(dispatcherProvider.io) {
            resultOf {
                val removedIds = connectionDao.idsMarkedForDeletion()
                connectionDao.deleteMarkedForDeletion()
                removedIds.forEach(connectionSessions::forgetRefusedSignIn)
                removedIds.forEach(httpClients::forget)
                Unit
            }
        }

    override suspend fun deleteClearTextPasswords(id: UUID): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            connectionDao.deleteClearTextPasswords(id)
            connectionSessions.forgetRefusedSignIn(id)
        }
    }

    override suspend fun markForDeletion(id: UUID): Result<Unit> =
        withContext(dispatcherProvider.io) {
            resultOf {
                connectionDao.markAsDeleted(id)
                Unit
            }
        }

    override suspend fun unmarkForDeletion(id: UUID): Result<Unit> =
        withContext(dispatcherProvider.io) {
            resultOf {
                connectionDao.unmarkAsDeleted(id)
                Unit
            }
        }
}
