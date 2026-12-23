package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Keeps connections in memory. The first one starts as the active connection. */
class FakeConnectionRepository(vararg connections: ConnectionEntity) : ConnectionRepository {

    private val storedConnections = MutableStateFlow(connections.toList())
    private val activeConnectionId = MutableStateFlow(connections.first().id)

    override suspend fun insert(connection: ConnectionEntity, sessionId: String): Result<Unit> =
        Result.success(storedConnections.run { value = value + connection })

    override fun fetchAll(): Flow<Result<List<ConnectionEntity>>> = storedConnections.map { Result.success(it) }

    override fun fetchActiveFlow(): Flow<Result<ConnectionEntity>> = activeConnectionId.map { find(it) }

    override suspend fun checkHasConnections(): Result<Boolean> = Result.success(storedConnections.value.isNotEmpty())

    override suspend fun fetchById(id: UUID): Result<ConnectionEntity> = find(id)

    override suspend fun fetchActive(): Result<ConnectionEntity> = find(activeConnectionId.value)

    override suspend fun update(connection: ConnectionEntity): Result<Unit> = Result.success(
        storedConnections.run { value = value.map { if (it.id == connection.id) connection else it } }
    )

    override suspend fun setActiveById(id: UUID): Result<Unit> = Result.success(activeConnectionId.run { value = id })

    override suspend fun deleteById(id: UUID): Result<Unit> =
        Result.success(storedConnections.run { value = value.filterNot { it.id == id } })

    override suspend fun deleteAllMarkedForDeletion(): Result<Unit> = Result.success(Unit)

    override suspend fun markForDeletion(id: UUID): Result<Unit> = Result.success(Unit)

    override suspend fun unmarkForDeletion(id: UUID): Result<Unit> = Result.success(Unit)

    private fun find(id: UUID): Result<ConnectionEntity> = runCatching {
        storedConnections.value.first { it.id == id }
    }
}
