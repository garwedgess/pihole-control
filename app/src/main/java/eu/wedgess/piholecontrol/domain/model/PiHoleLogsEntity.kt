package eu.wedgess.piholecontrol.domain.model

/**
 * @property connection the Pi-hole that answered this query.
 * @property reportedStatus what the Pi-hole called the status. [status] is what the app knows about it.
 */
data class PiHoleLogsEntity(
    val connection: ConnectionEntity,
    val timestamp: Long,
    val client: String,
    val domain: String,
    val time: String,
    val replyTime: Double,
    val queryType: DnsQueryType,
    val id: Int,
    val reportedStatus: String?,
    val dnssec: String?,
    val replyType: String?,
    val listId: Int?,
    val edeCode: Int,
    val edeText: String?,
    val cname: String?
) {
    val status: LogEntryStatusEntity = LogEntryStatusEntity.of(reportedStatus)

    /** Whether each of them is blocked is decided as in FTL 6.9 (`is_blocked`), so that the app agrees with it. */
    enum class LogEntryStatusEntity(val key: String, val category: LogAnswerCategoryEntity) {
        /** Also every status that this version of the app does not know. It must not count as blocked or allowed. */
        UNKNOWN("UNKNOWN", LogAnswerCategoryEntity.UNKNOWN),
        GRAVITY("GRAVITY", LogAnswerCategoryEntity.BLOCK),
        FORWARDED("FORWARDED", LogAnswerCategoryEntity.ALLOW),
        CACHE("CACHE", LogAnswerCategoryEntity.CACHE),
        REGEX("REGEX", LogAnswerCategoryEntity.BLOCK),
        DENYLIST("DENYLIST", LogAnswerCategoryEntity.BLOCK),
        EXTERNAL_BLOCKED_IP("EXTERNAL_BLOCKED_IP", LogAnswerCategoryEntity.BLOCK),
        EXTERNAL_BLOCKED_NULL("EXTERNAL_BLOCKED_NULL", LogAnswerCategoryEntity.BLOCK),
        EXTERNAL_BLOCKED_NXRA("EXTERNAL_BLOCKED_NXRA", LogAnswerCategoryEntity.BLOCK),
        GRAVITY_CNAME("GRAVITY_CNAME", LogAnswerCategoryEntity.BLOCK),
        REGEX_CNAME("REGEX_CNAME", LogAnswerCategoryEntity.BLOCK),
        DENYLIST_CNAME("DENYLIST_CNAME", LogAnswerCategoryEntity.BLOCK),
        RETRIED("RETRIED", LogAnswerCategoryEntity.ALLOW),
        RETRIED_DNSSEC("RETRIED_DNSSEC", LogAnswerCategoryEntity.ALLOW),
        IN_PROGRESS("IN_PROGRESS", LogAnswerCategoryEntity.ALLOW),
        DBBUSY("DBBUSY", LogAnswerCategoryEntity.BLOCK),
        SPECIAL_DOMAIN("SPECIAL_DOMAIN", LogAnswerCategoryEntity.BLOCK),
        CACHE_STALE("CACHE_STALE", LogAnswerCategoryEntity.CACHE),
        EXTERNAL_BLOCKED_EDE15("EXTERNAL_BLOCKED_EDE15", LogAnswerCategoryEntity.BLOCK);

        companion object {
            fun of(reportedStatus: String?) = entries.find { it.key == reportedStatus } ?: UNKNOWN
        }
    }
}
