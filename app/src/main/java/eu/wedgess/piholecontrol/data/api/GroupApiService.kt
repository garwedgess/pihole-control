package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity

interface GroupApiService {
    suspend fun fetchAllGroups(
        connection: ConnectionEntity
    ): Result<PiHoleGroupsResponseData>
}
