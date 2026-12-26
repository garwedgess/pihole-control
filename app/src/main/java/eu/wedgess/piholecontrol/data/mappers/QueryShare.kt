package eu.wedgess.piholecontrol.data.mappers

import kotlin.math.floor

private const val PERCENT = 100.0
private const val HUNDREDTHS = 100

/** The share of [total] in percent, cut to two decimals so that the shares never add up to more than 100. */
internal fun shareOfQueries(count: Int, total: Int): Float {
    if (total <= 0) return 0f
    return floor(count * PERCENT * HUNDREDTHS / total).toFloat() / HUNDREDTHS
}
