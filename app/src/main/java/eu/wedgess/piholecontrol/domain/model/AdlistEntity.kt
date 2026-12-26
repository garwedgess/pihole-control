package eu.wedgess.piholecontrol.domain.model

/** A list of domains that a Pi-hole downloads and blocks, or allows. */
data class AdlistEntity(
    val id: Int,
    val address: String,
    val type: AdlistType,
    val comment: String,
    val enabled: Boolean,
    val groups: List<Int>,
    val domains: Int,
    val invalidDomains: Int,
    val download: AdlistDownload
)

/** A Pi-hole can hold the same address once as a block list and once as an allow list. */
enum class AdlistType { BLOCK, ALLOW }

/** How the last download of a list went. It happens when the Pi-hole updates its lists, not when one is added. */
enum class AdlistDownload { NOT_YET, DOWNLOADED, UNCHANGED, FAILED_USING_COPY, FAILED }
