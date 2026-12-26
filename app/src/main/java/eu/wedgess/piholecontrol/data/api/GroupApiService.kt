package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.requests.PiHoleGroupRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleProcessedResponseData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity

interface GroupApiService {
    suspend fun fetchAllGroups(
        connection: ConnectionEntity
    ): Result<PiHoleGroupsResponseData>

    suspend fun addGroup(
        connection: ConnectionEntity,
        group: PiHoleGroupRequestData
    ): Result<PiHoleProcessedResponseData>

    /** [name] is the name the group has now. [group] can give it another one. */
    suspend fun updateGroup(
        connection: ConnectionEntity,
        name: String,
        group: PiHoleGroupRequestData
    ): Result<PiHoleProcessedResponseData>

    suspend fun deleteGroup(connection: ConnectionEntity, name: String): Result<Unit>
}
