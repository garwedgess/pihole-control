package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.requests.PiHoleAdlistRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAdlistsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleProcessedResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.data.utils.toPathSegment
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.client.request.parameter
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import javax.inject.Inject

class AdlistApiServiceImpl @Inject constructor(
    private val requestExecutor: PiHoleRequestExecutor
) : AdlistApiService {

    override suspend fun fetchLists(connection: ConnectionEntity): Result<PiHoleAdlistsResponseData> {
        return requestExecutor.execute(connection, LISTS_ENDPOINT)
    }

    override suspend fun addList(
        connection: ConnectionEntity,
        type: String,
        list: PiHoleAdlistRequestData
    ): Result<PiHoleProcessedResponseData> {
        return requestExecutor.execute(connection, LISTS_ENDPOINT) {
            method = HttpMethod.Post
            parameter(TYPE_PARAMETER, type)
            contentType(ContentType.Application.Json)
            setBody(list)
        }
    }

    override suspend fun updateList(
        connection: ConnectionEntity,
        address: String,
        type: String,
        list: PiHoleAdlistRequestData
    ): Result<PiHoleProcessedResponseData> {
        return requestExecutor.execute(connection, "$LISTS_ENDPOINT/${address.toPathSegment()}") {
            method = HttpMethod.Put
            parameter(TYPE_PARAMETER, type)
            contentType(ContentType.Application.Json)
            setBody(list)
        }
    }

    override suspend fun deleteList(connection: ConnectionEntity, address: String, type: String): Result<Unit> {
        return requestExecutor.execute(connection, "$LISTS_ENDPOINT/${address.toPathSegment()}") {
            method = HttpMethod.Delete
            parameter(TYPE_PARAMETER, type)
        }
    }

    private companion object {
        const val LISTS_ENDPOINT = "/lists"
        const val TYPE_PARAMETER = "type"
    }
}
