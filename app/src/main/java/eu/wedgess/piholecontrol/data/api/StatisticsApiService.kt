package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.responses.PiHoleQueryTypesResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopClientsCombinedResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopQueriesCombinedResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleUpstreamsResponseData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity

interface StatisticsApiService {
    suspend fun fetchQueryTypes(
        connection: ConnectionEntity
    ): Result<PiHoleQueryTypesResponseData>

    suspend fun fetchUpstreams(
        connection: ConnectionEntity
    ): Result<PiHoleUpstreamsResponseData>

    suspend fun fetchTopCombinedQueries(
        connection: ConnectionEntity
    ): Result<PiHoleTopQueriesCombinedResponseData>

    suspend fun fetchTopCombinedClients(
        connection: ConnectionEntity
    ): Result<PiHoleTopClientsCombinedResponseData>
}
