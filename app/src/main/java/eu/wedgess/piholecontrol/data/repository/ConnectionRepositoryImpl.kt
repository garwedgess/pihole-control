package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.mappers.toData
import eu.wedgess.piholecontrol.data.mappers.toEntity
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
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
    private val dispatcherProvider: DispatcherProvider
) : ConnectionRepository {

    override suspend fun insert(
        connection: ConnectionEntity,
        sessionId: String
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            connectionDao.insert(connection.toData(sessionId))
            Unit
        }
    }

    override fun fetchAll(): Flow<Result<List<ConnectionEntity>>> =
        connectionDao.fetchAllAsFlow().map { list -> list.map { it.toEntity() } }
            .distinctUntilChanged()
            .resultOf()

    override fun fetchActiveFlow(): Flow<Result<ConnectionEntity>> =
        connectionDao.fetchActiveFlow()
            .map { it?.toEntity() ?: ConnectionEntity.default }
            // Storing a renewed session changes the table but not the connection. It must not restart all polling.
            .distinctUntilChanged()
            .resultOf()

    override suspend fun checkHasConnections(): Result<Boolean> =
        withContext(dispatcherProvider.io) {
            resultOf { connectionDao.checkNotEmpty() }
        }

    override suspend fun fetchById(id: UUID): Result<ConnectionEntity> =
        withContext(dispatcherProvider.io) {
            resultOf { connectionDao.fetchById(id).toEntity() }
        }

    override suspend fun fetchActive(): Result<ConnectionEntity> =
        withContext(dispatcherProvider.io) {
            resultOf { connectionDao.fetchActive()?.toEntity() ?: ConnectionEntity.default }
        }

    override suspend fun replace(
        original: ConnectionEntity,
        replacement: ConnectionEntity,
        sessionId: String
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            val isReplaced = connectionDao.replace(original.toData(), replacement.toData(sessionId))
            if (!isReplaced) throw ConnectionChanged()
            connectionSessions.forgetRefusedSignIn(original.id)
        }
    }

    override suspend fun rename(
        original: ConnectionEntity,
        name: String
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            if (!connectionDao.rename(original.toData(), name)) throw ConnectionChanged()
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
            Unit
        }
    }

    override suspend fun deleteAllMarkedForDeletion(): Result<Unit> =
        withContext(dispatcherProvider.io) {
            resultOf {
                val removedConnections = connectionDao.fetchAll().filter { it.IsDeleted }
                connectionDao.deleteMarkedForDeletion()
                removedConnections.forEach { connectionSessions.forgetRefusedSignIn(it.Id) }
                Unit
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
