package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.responses.PiHoleApiResult
import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import javax.inject.Inject

class GroupApiServiceImpl @Inject constructor(
    private val requestExecutor: PiHoleRequestExecutor
) : GroupApiService {

    override suspend fun fetchAllGroups(
        connection: ConnectionEntity
    ): PiHoleApiResult<PiHoleGroupsResponseData> {
        return requestExecutor.execute(connection, GROUPS_ENDPOINT)
    }

    companion object {
        private const val GROUPS_ENDPOINT = "/groups"
    }
}
