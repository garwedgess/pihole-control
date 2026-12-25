package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.UUID

/** Keeps connections in memory. The first one starts as the active connection. */
class FakeConnectionRepository(vararg connections: ConnectionEntity) : ConnectionRepository {

    private val storedConnections = MutableStateFlow(connections.toList())
    private val activeConnectionId = MutableStateFlow(connections.first().id)

    /** Until this is completed, reading the list of connections takes as long. */
    var listGate: CompletableDeferred<Unit> = CompletableDeferred(Unit)

    /** While true, the list of connections cannot be read. The selected one still can. */
    var isListUnreadable = false

    override suspend fun insert(connection: ConnectionEntity, sessionId: String): Result<Unit> =
        Result.success(storedConnections.run { value = value + connection })

    override fun fetchAll(): Flow<Result<List<ConnectionEntity>>> = storedConnections.map {
        listGate.await()
        if (isListUnreadable) Result.failure(IOException("The list cannot be read")) else Result.success(it)
    }

    override suspend fun fetchEvery(): Result<List<ConnectionEntity>> = fetchAll().first()

    val unreadable = MutableStateFlow(0)

    override fun countUnreadable(): Flow<Result<Int>> = unreadable.map { Result.success(it) }

    override suspend fun deleteUnreadable(): Result<Unit> = Result.success(unreadable.run { value = 0 })

    override fun fetchActiveFlow(): Flow<Result<ConnectionEntity>> =
        combine(activeConnectionId, storedConnections) { id, _ -> find(id) }.distinctUntilChanged()

    override suspend fun checkHasConnections(): Result<Boolean> = Result.success(storedConnections.value.isNotEmpty())

    override suspend fun fetchById(id: UUID): Result<ConnectionEntity> = find(id)

    override suspend fun fetchActive(): Result<ConnectionEntity> = find(activeConnectionId.value)

    override suspend fun replace(
        original: ConnectionEntity,
        replacement: ConnectionEntity,
        sessionId: String
    ): Result<Unit> = Result.success(
        storedConnections.run { value = value.map { if (it == original) replacement else it } }
    )

    override suspend fun rename(original: ConnectionEntity, name: String): Result<Unit> =
        replace(original, original.copy(name = name), sessionId = "")

    override suspend fun setActiveById(id: UUID): Result<Unit> = Result.success(activeConnectionId.run { value = id })

    override suspend fun deleteById(id: UUID): Result<Unit> =
        Result.success(storedConnections.run { value = value.filterNot { it.id == id } })

    override suspend fun deleteAllMarkedForDeletion(): Result<Unit> = Result.success(Unit)

    override suspend fun markForDeletion(id: UUID): Result<Unit> = Result.success(Unit)

    override suspend fun unmarkForDeletion(id: UUID): Result<Unit> = Result.success(Unit)

    private fun find(id: UUID): Result<ConnectionEntity> = runCatching {
        storedConnections.value.first { it.id == id }
    }

    override suspend fun deleteClearTextPasswords(id: UUID): Result<Unit> = Result.success(Unit)
}
