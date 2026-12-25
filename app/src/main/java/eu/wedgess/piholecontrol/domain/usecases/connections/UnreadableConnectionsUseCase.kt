package eu.wedgess.piholecontrol.domain.usecases.connections

import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Saved connections that are damaged: the user can only be told about them and remove them. */
class UnreadableConnectionsUseCase @Inject constructor(private val repository: ConnectionRepository) {

    /** Zero also when they cannot be counted: the list of connections reports a database that cannot be read. */
    fun count(): Flow<Int> = repository.countUnreadable().map { it.getOrDefault(0) }

    suspend fun remove(): Result<Unit> = repository.deleteUnreadable()
}
