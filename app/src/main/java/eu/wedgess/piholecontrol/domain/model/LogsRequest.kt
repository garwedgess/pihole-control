package eu.wedgess.piholecontrol.domain.model

import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryStatus

/** Which queries to show. Null and "ALL" both mean that something does not matter. */
data class LogsRequest(
    val limit: Int,
    val status: LogEntryStatus,
    val query: String,
    val clientIp: String?,
    val clientName: String?,
    val queryType: String?,
    val advancedStatus: String?,
    val from: Long?,
    val until: Long?
)
