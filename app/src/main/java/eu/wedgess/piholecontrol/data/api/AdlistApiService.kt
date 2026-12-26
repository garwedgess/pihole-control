package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.requests.PiHoleAdlistRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAdlistsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleProcessedResponseData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity

/** A type is "block" or "allow". A Pi-hole needs it to tell two lists with the same address apart. */
interface AdlistApiService {
    suspend fun fetchLists(connection: ConnectionEntity): Result<PiHoleAdlistsResponseData>

    suspend fun addList(
        connection: ConnectionEntity,
        type: String,
        list: PiHoleAdlistRequestData
    ): Result<PiHoleProcessedResponseData>

    suspend fun updateList(
        connection: ConnectionEntity,
        address: String,
        type: String,
        list: PiHoleAdlistRequestData
    ): Result<PiHoleProcessedResponseData>

    suspend fun deleteList(connection: ConnectionEntity, address: String, type: String): Result<Unit>
}
