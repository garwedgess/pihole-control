package eu.wedgess.piholecontrol.domain.repository

import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import kotlin.time.Duration

interface StatusRepository {
    suspend fun fetchStatus(activeConnection: ConnectionEntity): Result<BlockingStatus>
    suspend fun enableAdBlocking(activeConnection: ConnectionEntity): Result<StatusEntity>
    suspend fun disableAdBlocking(
        activeConnection: ConnectionEntity,
        duration: Duration
    ): Result<StatusEntity>

    /**
     * Whether the Pi-hole is in the state that [change] asks for, as if it had been made. Changes nothing. Fails when
     * the Pi-hole does not say whether it blocks.
     */
    suspend fun isInEffect(connection: ConnectionEntity, change: BlockingChange): Result<Boolean>
}
