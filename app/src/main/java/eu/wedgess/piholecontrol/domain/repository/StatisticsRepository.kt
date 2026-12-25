package eu.wedgess.piholecontrol.domain.repository

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.QueryTypeEntity
import eu.wedgess.piholecontrol.domain.model.TopClientQueriesEntity
import eu.wedgess.piholecontrol.domain.model.TopQueriesEntity
import eu.wedgess.piholecontrol.domain.model.UpstreamDestinationEntity

interface StatisticsRepository {
    suspend fun fetchQueryTypes(
        activeConnection: ConnectionEntity
    ): Result<List<QueryTypeEntity>>

    suspend fun fetchUpstreamDestinations(
        activeConnection: ConnectionEntity
    ): Result<List<UpstreamDestinationEntity>>

    suspend fun fetchTopQueries(
        activeConnection: ConnectionEntity
    ): Result<TopQueriesEntity>

    suspend fun fetchTopClients(
        activeConnection: ConnectionEntity
    ): Result<TopClientQueriesEntity>
}
