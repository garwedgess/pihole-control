package eu.wedgess.piholecontrol.data.mappers

import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopQueriesCombinedResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopQueryData
import eu.wedgess.piholecontrol.domain.model.TopDomainEntity
import eu.wedgess.piholecontrol.domain.model.TopQueriesEntity

fun PiHoleTopQueriesCombinedResponseData.toEntity() = TopQueriesEntity(
    allowed = permitted.domains.toRankedEntities(total = permitted.totalQueries),
    blocked = blocked.domains.toRankedEntities(total = blocked.blockedQueries)
)

/** @param total all queries of this kind, not only those of the domains in the list. */
private fun List<PiHoleTopQueryData>.toRankedEntities(total: Int) = groupBy { it.domain }
    .map { (domain, entries) ->
        val hits = entries.sumOf { it.count }
        TopDomainEntity(domain = domain, hits = hits, percentage = shareOfQueries(hits, total))
    }
    .sortedByDescending { it.hits }
