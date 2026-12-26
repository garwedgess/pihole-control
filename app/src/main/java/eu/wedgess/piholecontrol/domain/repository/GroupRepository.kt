package eu.wedgess.piholecontrol.domain.repository

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.model.GroupInput

interface GroupRepository {
    suspend fun fetchAllGroups(connection: ConnectionEntity): Result<List<GroupEntity>>

    suspend fun addGroup(connection: ConnectionEntity, input: GroupInput): Result<Unit>

    suspend fun updateGroup(connection: ConnectionEntity, original: GroupEntity, input: GroupInput): Result<Unit>

    suspend fun deleteGroup(connection: ConnectionEntity, group: GroupEntity): Result<Unit>
}
