package eu.wedgess.piholecontrol.domain.repository

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

interface ConnectionRepository {
    suspend fun insert(connection: ConnectionEntity, sessionId: String): Result<Unit>
    fun fetchAll(): Flow<Result<List<ConnectionEntity>>>

    /** Unlike [fetchAll], which leaves a damaged connection out, this fails when one of them cannot be read. */
    suspend fun fetchEvery(): Result<List<ConnectionEntity>>

    /** How many stored connections are damaged. No other function returns them. */
    fun countUnreadable(): Flow<Result<Int>>

    suspend fun deleteUnreadable(): Result<Unit>
    fun fetchActiveFlow(): Flow<Result<ConnectionEntity>>
    suspend fun checkHasConnections(): Result<Boolean>
    suspend fun fetchById(id: UUID): Result<ConnectionEntity>
    suspend fun fetchActive(): Result<ConnectionEntity>

    /**
     * Changes how a connection is reached or signed in to. Fails with `ConnectionChanged`, and changes nothing, unless
     * the saved connection is still [original].
     *
     * @param sessionId a session that belongs to [replacement].
     */
    suspend fun replace(original: ConnectionEntity, replacement: ConnectionEntity, sessionId: String): Result<Unit>

    /** Changes only the name, under the same condition as [replace]. The session stays. */
    suspend fun rename(original: ConnectionEntity, name: String): Result<Unit>
    suspend fun setActiveById(id: UUID): Result<Unit>
    suspend fun deleteById(id: UUID): Result<Unit>
    suspend fun deleteAllMarkedForDeletion(): Result<Unit>

    /** Gives up the passwords of an earlier version that could not be encrypted. */
    suspend fun deleteClearTextPasswords(id: UUID): Result<Unit>
    suspend fun markForDeletion(id: UUID): Result<Unit>
    suspend fun unmarkForDeletion(id: UUID): Result<Unit>
}
