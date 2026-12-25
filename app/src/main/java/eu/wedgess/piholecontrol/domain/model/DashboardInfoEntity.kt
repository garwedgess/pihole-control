package eu.wedgess.piholecontrol.domain.model

/** The parts are read independently, so each has its own age and its own failure. */
data class DashboardInfoEntity(
    val summary: Refreshed<SummaryEntity>,
    val queriesOverTime: Refreshed<QueriesOverTimeEntity>,
    val clientQueriesOverTime: Refreshed<List<ClientOverTimeEntity>>
)
