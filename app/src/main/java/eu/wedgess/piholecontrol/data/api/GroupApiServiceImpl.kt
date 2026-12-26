package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.requests.PiHoleGroupRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleProcessedResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.data.utils.toPathSegment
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
    ): Result<PiHoleGroupsResponseData> {
        return requestExecutor.execute(connection, GROUPS_ENDPOINT)
    }

    override suspend fun addGroup(
        connection: ConnectionEntity,
        group: PiHoleGroupRequestData
    ): Result<PiHoleProcessedResponseData> {
        return requestExecutor.execute(connection, GROUPS_ENDPOINT) {
            method = HttpMethod.Post
            contentType(ContentType.Application.Json)
            setBody(group)
        }
    }

    override suspend fun updateGroup(
        connection: ConnectionEntity,
        name: String,
        group: PiHoleGroupRequestData
    ): Result<PiHoleProcessedResponseData> {
        return requestExecutor.execute(connection, "$GROUPS_ENDPOINT/${name.toPathSegment()}") {
            method = HttpMethod.Put
            contentType(ContentType.Application.Json)
            setBody(group)
        }
    }

    override suspend fun deleteGroup(connection: ConnectionEntity, name: String): Result<Unit> {
        return requestExecutor.execute(connection, "$GROUPS_ENDPOINT/${name.toPathSegment()}") {
            method = HttpMethod.Delete
        }
    }

    companion object {
        private const val GROUPS_ENDPOINT = "/groups"
    }
}
