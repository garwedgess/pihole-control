package eu.wedgess.piholecontrol.domain.repository

import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.AdlistInput
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity

interface AdlistRepository {
    suspend fun fetchLists(connection: ConnectionEntity): Result<List<AdlistEntity>>

    suspend fun addList(
        connection: ConnectionEntity,
        type: AdlistType,
        address: String,
        input: AdlistInput
    ): Result<Unit>

    suspend fun updateList(connection: ConnectionEntity, original: AdlistEntity, input: AdlistInput): Result<Unit>

    suspend fun deleteList(connection: ConnectionEntity, list: AdlistEntity): Result<Unit>
}
