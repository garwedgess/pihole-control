package eu.wedgess.piholecontrol.domain.repository

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity

interface GroupRepository {
    suspend fun fetchAllGroups(connection: ConnectionEntity): Result<List<GroupEntity>>
}
