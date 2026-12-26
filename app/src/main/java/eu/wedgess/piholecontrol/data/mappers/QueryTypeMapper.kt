package eu.wedgess.piholecontrol.data.mappers

import eu.wedgess.piholecontrol.data.model.responses.PiHoleQueryTypesResponseData
import eu.wedgess.piholecontrol.domain.model.DnsQueryType
import eu.wedgess.piholecontrol.domain.model.QueryTypeEntity
import kotlin.math.floor

private const val PERCENT = 100
private const val HUNDREDTHS = 100

/** The share of each type that was asked for, in percent with two decimals. */
fun PiHoleQueryTypesResponseData.toEntityList(): List<QueryTypeEntity> {
    val total = queryTypes.values.sum().toFloat()
    return queryTypes
        .map { (reportedName, count) ->
            QueryTypeEntity(statisticsLabel(reportedName), percentage = percentageOf(count, total))
        }
        .filter { it.percentage > 0f }
}

private fun percentageOf(count: Int, total: Float): Float = floor(count / total * PERCENT * HUNDREDTHS) / HUNDREDTHS

private fun statisticsLabel(reportedName: String): String = when (reportedName) {
    "A" -> "A (IPv4)"
    "AAAA" -> "AAAA (IPv6)"
    else -> DnsQueryType(reportedName).displayName
}
