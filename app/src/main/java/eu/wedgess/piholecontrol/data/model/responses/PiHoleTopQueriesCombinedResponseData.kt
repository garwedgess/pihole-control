package eu.wedgess.piholecontrol.data.model.responses

/** The two answers one top list needs. Each carries the totals its shares are calculated from. */
data class PiHoleTopQueriesCombinedResponseData(
    val permitted: PiHoleTopQueriesResponseData,
    val blocked: PiHoleTopQueriesResponseData
)
