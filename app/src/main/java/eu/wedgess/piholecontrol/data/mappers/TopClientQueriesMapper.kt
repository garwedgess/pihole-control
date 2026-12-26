package eu.wedgess.piholecontrol.data.mappers

import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopClientData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopClientsCombinedResponseData
import eu.wedgess.piholecontrol.domain.model.TopClientEntity
import eu.wedgess.piholecontrol.domain.model.TopClientQueriesEntity

fun PiHoleTopClientsCombinedResponseData.toEntity() = TopClientQueriesEntity(
    all = all.clients.toRankedEntities(total = all.totalQueries),
    blocked = blocked.clients.toRankedEntities(total = blocked.blockedQueries)
)

/** @param total all queries of this kind, not only those of the clients in the list. */
private fun List<PiHoleTopClientData>.toRankedEntities(total: Int) = groupBy { it.combinedName }
    .map { (client, entries) ->
        val hits = entries.sumOf { it.count }
        TopClientEntity(client = client, hits = hits, percentage = shareOfQueries(hits, total))
    }
    .sortedByDescending { it.hits }
