package eu.wedgess.piholecontrol.data.mappers

import eu.wedgess.piholecontrol.data.model.responses.PiHoleAdlistsResponseData.AdlistData
import eu.wedgess.piholecontrol.domain.model.AdlistDownload
import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.AdlistType

val AdlistType.apiName: String get() = name.lowercase()

fun AdlistData.toAdlistEntity() = AdlistEntity(
    id = id,
    address = address,
    type = if (type == AdlistType.ALLOW.apiName) AdlistType.ALLOW else AdlistType.BLOCK,
    comment = comment.orEmpty(),
    enabled = enabled,
    groups = groups,
    domains = number,
    invalidDomains = invalidDomains,
    download = status.toAdlistDownload()
)

/** The numbers of Pi-hole's list database. A number that this app does not know says nothing about a download. */
private fun Int.toAdlistDownload() = when (this) {
    STATUS_DOWNLOADED -> AdlistDownload.DOWNLOADED
    STATUS_UNCHANGED -> AdlistDownload.UNCHANGED
    STATUS_FAILED_USING_COPY -> AdlistDownload.FAILED_USING_COPY
    STATUS_FAILED -> AdlistDownload.FAILED
    else -> AdlistDownload.NOT_YET
}

private const val STATUS_DOWNLOADED = 1
private const val STATUS_UNCHANGED = 2
private const val STATUS_FAILED_USING_COPY = 3
private const val STATUS_FAILED = 4
