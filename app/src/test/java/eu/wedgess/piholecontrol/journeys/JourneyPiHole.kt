package eu.wedgess.piholecontrol.journeys

import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.ManagedPiHole

/** A [ManagedPiHole] that also has figures and a query log, from the recorded answers of a Pi-hole. */
fun journeyPiHole(name: String): ManagedPiHole {
    val piHole = ManagedPiHole(name)
    val managed = piHole.server.answerSignedIn
    piHole.server.answerSignedIn = { request ->
        recorded[request.url.encodedPath]?.let { json(200, fixture(it)) } ?: managed(request)
    }
    return piHole
}

private val recorded = mapOf(
    "/api/stats/summary" to "dashboard/v6/summary",
    "/api/history" to "dashboard/v6/overtime_data_10mins",
    "/api/history/clients" to "dashboard/v6/overtime_clients",
    "/api/stats/top_domains" to "statistics/v6/top_items",
    "/api/stats/top_clients" to "statistics/v6/top_clients",
    "/api/stats/query_types" to "statistics/v6/query_types",
    "/api/stats/upstreams" to "statistics/v6/forward_destinations",
    "/api/queries" to "logs/v6/logs",
    "/api/queries/suggestions" to "logs/v6/suggestions"
)

private fun fixture(name: String): String =
    checkNotNull(object {}.javaClass.getResource("/json/$name.json")) { "No fixture $name" }.readText()
