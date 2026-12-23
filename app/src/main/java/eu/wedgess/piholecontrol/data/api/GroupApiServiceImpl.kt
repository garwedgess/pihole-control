package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.requests.PiHoleGroupRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleApiResult
import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleModifyGroupResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import javax.inject.Inject

class GroupApiServiceImpl @Inject constructor(
    private val requestExecutor: PiHoleRequestExecutor
) : GroupApiService {

    override suspend fun fetchAllGroups(
        connection: ConnectionEntity
    ): PiHoleApiResult<PiHoleGroupsResponseData> {
        return requestExecutor.execute(connection, GROUPS_ENDPOINT)
    }

    override suspend fun updateGroup(
        connection: ConnectionEntity,
        name: String,
        groupRequestData: PiHoleGroupRequestData
    ): PiHoleApiResult<PiHoleModifyGroupResponseData> {
        return requestExecutor.execute(connection, "${GROUPS_ENDPOINT}/$name") {
            method = HttpMethod.Post
            contentType(ContentType.Application.Json)
            setBody(groupRequestData)
        }
    }

    override suspend fun deleteGroup(
        connection: ConnectionEntity,
        name: String
    ): PiHoleApiResult<Unit> {
        return requestExecutor.execute(connection, "${GROUPS_ENDPOINT}/$name") {
            method = HttpMethod.Delete
        }
    }

    companion object {
        private const val GROUPS_ENDPOINT = "/groups"
    }
}
