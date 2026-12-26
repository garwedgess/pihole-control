package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.enums.TopQueriesType
import eu.wedgess.piholecontrol.data.model.responses.PiHoleQueryTypesResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopClientsCombinedResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopClientsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopQueriesCombinedResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopQueriesResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleUpstreamsResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.client.request.parameter
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

class StatisticsApiServiceImpl @Inject constructor(
    private val requestExecutor: PiHoleRequestExecutor
) : StatisticsApiService {

    override suspend fun fetchQueryTypes(
        connection: ConnectionEntity
    ): Result<PiHoleQueryTypesResponseData> {
        return requestExecutor.execute(connection, QUERY_TYPES_ENDPOINT)
    }

    override suspend fun fetchUpstreams(
        connection: ConnectionEntity
    ): Result<PiHoleUpstreamsResponseData> {
        return requestExecutor.execute(connection, UPSTREAM_ENDPOINT)
    }

    override suspend fun fetchTopCombinedQueries(
        connection: ConnectionEntity
    ): Result<PiHoleTopQueriesCombinedResponseData> = coroutineScope {
        val permitted = async { fetchTopQueries(connection, type = TopQueriesType.Permitted) }
        val blocked = async { fetchTopQueries(connection, type = TopQueriesType.Blocked) }
        permitted.await().mapCatching {
            PiHoleTopQueriesCombinedResponseData(it, blocked.await().getOrThrow())
        }
    }

    private suspend fun fetchTopQueries(
        connection: ConnectionEntity,
        type: TopQueriesType
    ): Result<PiHoleTopQueriesResponseData> {
        return requestExecutor.execute(connection, TOP_DOMAINS_ENDPOINT) {
            if (type == TopQueriesType.Blocked) {
                parameter("blocked", true)
            }
        }
    }

    override suspend fun fetchTopCombinedClients(
        connection: ConnectionEntity
    ): Result<PiHoleTopClientsCombinedResponseData> = coroutineScope {
        val permitted = async { fetchTopClients(connection, type = TopQueriesType.Permitted) }
        val blocked = async { fetchTopClients(connection, type = TopQueriesType.Blocked) }
        permitted.await().mapCatching {
            PiHoleTopClientsCombinedResponseData(it, blocked.await().getOrThrow())
        }
    }

    private suspend fun fetchTopClients(
        connection: ConnectionEntity,
        type: TopQueriesType
    ): Result<PiHoleTopClientsResponseData> {
        return requestExecutor.execute(connection, TOP_CLIENTS_ENDPOINT) {
            if (type == TopQueriesType.Blocked) {
                parameter("blocked", true)
            }
        }
    }

    companion object {
        private const val QUERY_TYPES_ENDPOINT = "/stats/query_types"
        private const val UPSTREAM_ENDPOINT = "/stats/upstreams"
        private const val TOP_DOMAINS_ENDPOINT = "/stats/top_domains"
        private const val TOP_CLIENTS_ENDPOINT = "/stats/top_clients"
    }
}
