package eu.wedgess.piholecontrol.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.SummaryEntity
import eu.wedgess.piholecontrol.domain.model.TopClientEntity
import eu.wedgess.piholecontrol.domain.model.TopDomainEntity
import eu.wedgess.piholecontrol.domain.model.UpstreamDestinationEntity
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Reads recorded answers of Pi-hole 6 over HTTP, with the app's own client and repositories. */
@RunWith(AndroidJUnit4::class)
class DashboardAnswersTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val connection get() = piHoles.home.connection

    private fun recorded(file: String) =
        checkNotNull(javaClass.classLoader?.getResource("json/$file")) { "$file is missing" }.readText()

    /** Answers only this path, so that a request to another one does not get a usable answer. */
    private fun answer(path: String, body: String, blockedBody: String = body) {
        piHoles.home.server.answerSignedIn = { request ->
            when {
                request.url.encodedPath != "/api$path" -> json(404, "{}")
                request.url.queryParameter("blocked") == "true" -> json(200, blockedBody)
                else -> json(200, body)
            }
        }
    }

    @Test
    fun `the summary shows the numbers that Pi-hole counted`(): Unit = runBlocking {
        answer("/stats/summary", recorded("dashboard/v6/summary.json"))

        assertThat(piHoles.dashboard.fetchStatusSummary(connection).getOrThrow()).isEqualTo(
            SummaryEntity(
                dnsQueries = 11_253,
                adsBlocked = 446,
                domainsBlocked = 1_661_653,
                adsPercentage = 3.9633875f,
                uniqueClients = 23
            )
        )
    }

    @Test
    fun `a summary with a new query type, status and reply is still read`(): Unit = runBlocking {
        val body = recorded("dashboard/v6/summary.json")
            .replace("\"ANY\": 0", "\"ANY\": 0, \"NEW_TYPE\": 1")
            .replace("\"GRAVITY\": 436", "\"GRAVITY\": 436, \"NEW_STATUS\": 1")
            .replace("\"NODATA\": 405", "\"NODATA\": 405, \"NEW_REPLY\": 1")
        assertThat(body.split("NEW_")).hasSize(4)
        answer("/stats/summary", body)

        assertThat(piHoles.dashboard.fetchStatusSummary(connection).getOrThrow().dnsQueries).isEqualTo(11_253)
    }

    @Test
    fun `a summary with an unreadable number fails and does not show zero`(): Unit = runBlocking {
        answer("/stats/summary", recorded("dashboard/v6/summary.json").replace("11253", "\"many\""))

        assertThat(piHoles.dashboard.fetchStatusSummary(connection).exceptionOrNull())
            .isInstanceOf(PiHoleRequestException::class.java)
    }

    @Test
    fun `the client chart holds every client with its total and the busiest first`(): Unit = runBlocking {
        answer("/history/clients", recorded("dashboard/v6/overtime_clients.json"))

        val clients = piHoles.dashboard.fetchOverTimeDataClients(connection).getOrThrow()

        assertThat(clients.map { it.clientIp to it.clientActivity.sumOf { slot -> slot.hits } }).containsExactly(
            "192.169.1.117" to 2_952L,
            "192.169.1.10" to 2_927L,
            "192.169.1.144" to 2_070L,
            "192.169.1.119" to 1_492L,
            "192.169.1.177" to 802L,
            "192.169.1.239" to 496L,
            "127.0.0.1" to 258L,
            "others" to 114L,
            "192.169.1.174" to 111L,
            "192.169.1.165" to 53L
        ).inOrder()
        assertThat(clients.map { it.clientActivity.size }.distinct()).containsExactly(145)
        assertThat(clients.first().clientName).isEmpty()
    }

    @Test
    fun `upstreams are ordered by their share of all answers`(): Unit = runBlocking {
        answer("/stats/upstreams", recorded("statistics/v6/forward_destinations.json"))

        assertThat(piHoles.statistics.fetchUpstreamDestinations(connection).getOrThrow()).containsExactly(
            UpstreamDestinationEntity("cache", 79.18f),
            UpstreamDestinationEntity("localhost|127.0.0.1", 14.01f),
            UpstreamDestinationEntity("blocklist", 5.22f),
            UpstreamDestinationEntity("Router|192.168.1.12", 1.58f)
        ).inOrder()
    }

    @Test
    fun `one server on two ports counts as one upstream`(): Unit = runBlocking {
        fun upstream(port: Int, count: Int) = """{"ip":"192.0.2.53","name":"192.0.2.53","port":$port,"count":$count,
            "statistics":{"response":0.1,"variance":0.0}}"""
        answer(
            "/stats/upstreams",
            """{"upstreams":[${upstream(53, 1)},${upstream(5353, 3)}],"total_queries":4,"forwarded_queries":4,
                "took":0.1}"""
        )

        assertThat(piHoles.statistics.fetchUpstreamDestinations(connection).getOrThrow())
            .containsExactly(UpstreamDestinationEntity("192.0.2.53", 100f))
    }

    @Test
    fun `the top clients of all and of blocked queries are kept apart`(): Unit = runBlocking {
        answer(
            "/stats/top_clients",
            recorded("statistics/v6/top_clients.json"),
            """{"clients":[{"name":"Printer","ip":"192.0.2.9","count":3}],"total_queries":9,"blocked_queries":3,
                "took":0.1}"""
        )

        val topClients = piHoles.statistics.fetchTopClients(connection).getOrThrow()

        assertThat(topClients.all).hasSize(10)
        assertThat(topClients.all.first()).isEqualTo(TopClientEntity("192.169.1.10", 2_993, 23.35f))
        assertThat(topClients.all[2].client).isEqualTo("Printer|192.169.1.119")
        assertThat(topClients.blocked).containsExactly(TopClientEntity("Printer|192.0.2.9", 3, 100f))
    }

    @Test
    fun `the top domains of allowed and of blocked queries are kept apart`(): Unit = runBlocking {
        answer(
            "/stats/top_domains",
            recorded("statistics/v6/top_items.json"),
            """{"domains":[{"domain":"ads.example","count":1},{"domain":"tracker.example","count":3}],
                "total_queries":9,"blocked_queries":4,"took":0.1}"""
        )

        val topDomains = piHoles.statistics.fetchTopQueries(connection).getOrThrow()

        assertThat(topDomains.allowed).hasSize(10)
        assertThat(topDomains.allowed.first()).isEqualTo(TopDomainEntity("chat.avatar.ext.hp.com", 2_640, 25.35f))
        assertThat(topDomains.blocked).containsExactly(
            TopDomainEntity("tracker.example", 3, 75f),
            TopDomainEntity("ads.example", 1, 25f)
        ).inOrder()
    }

    @Test
    fun `a Pi-hole that has answered nothing yet has empty lists`(): Unit = runBlocking {
        val counts = "\"total_queries\":0,\"blocked_queries\":0,\"took\":0.1"
        answer("/stats/top_domains", """{"domains":[],$counts}""")
        val topDomains = piHoles.statistics.fetchTopQueries(connection).getOrThrow()
        answer("/stats/top_clients", """{"clients":[],$counts}""")
        val topClients = piHoles.statistics.fetchTopClients(connection).getOrThrow()

        assertThat(topDomains.allowed + topDomains.blocked).isEmpty()
        assertThat(topClients.all + topClients.blocked).isEmpty()
    }
}
