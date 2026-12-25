package eu.wedgess.piholecontrol.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import eu.wedgess.piholecontrol.domain.model.LogAnswerCategoryEntity
import eu.wedgess.piholecontrol.domain.model.LogAnswerCategoryEntity.ALLOW
import eu.wedgess.piholecontrol.domain.model.LogAnswerCategoryEntity.BLOCK
import eu.wedgess.piholecontrol.domain.model.LogAnswerCategoryEntity.CACHE
import eu.wedgess.piholecontrol.domain.model.LogAnswerCategoryEntity.UNKNOWN
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.QueryLog
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryStatus
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Reads query logs over HTTP that hold more than this version of the app knows, or that are damaged. */
@RunWith(AndroidJUnit4::class)
class QueryLogCompatibilityTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private fun entry(
        id: Int = 1,
        type: String = "\"A\"",
        status: String = "\"FORWARDED\"",
        reply: String = "\"IP\"",
        dnssec: String = "\"INSECURE\"",
        time: String = "1766563200.5"
    ) = """{"id":$id,"time":$time,"type":$type,"status":$status,"dnssec":$dnssec,"domain":"$id.example",
        "upstream":null,"reply":{"type":$reply,"time":0.1},"client":{"ip":"192.0.2.1","name":null},"list_id":null,
        "ede":{"code":-1,"text":null},"cname":null}"""

    private suspend fun read(
        vararg entries: String,
        status: LogEntryStatus = LogEntryStatus.ALL,
        cursor: String = "1",
        type: String? = null
    ): Result<QueryLog> {
        answerWith("""{"queries":[${entries.joinToString()}],"cursor":$cursor,"recordsTotal":1,"took":0.1}""")
        return read(status, type)
    }

    private fun answerWith(body: String) {
        piHoles.home.server.answerSignedIn = { json(200, body) }
    }

    private suspend fun read(
        status: LogEntryStatus = LogEntryStatus.ALL,
        type: String? = null
    ) = piHoles.logs.fetchLogs(
        connection = piHoles.home.connection,
        limit = 50,
        status = status,
        query = "",
        clientIp = null,
        clientName = null,
        queryType = type,
        advancedStatus = null,
        from = null,
        until = null
    )

    @Test
    fun `every status of FTL 6_9 counts as FTL counts it`(): Unit = runBlocking {
        val expected: Map<String, LogAnswerCategoryEntity> = mapOf(
            "UNKNOWN" to UNKNOWN,
            "GRAVITY" to BLOCK,
            "FORWARDED" to ALLOW,
            "CACHE" to CACHE,
            "REGEX" to BLOCK,
            "DENYLIST" to BLOCK,
            "EXTERNAL_BLOCKED_IP" to BLOCK,
            "EXTERNAL_BLOCKED_NULL" to BLOCK,
            "EXTERNAL_BLOCKED_NXRA" to BLOCK,
            "GRAVITY_CNAME" to BLOCK,
            "REGEX_CNAME" to BLOCK,
            "DENYLIST_CNAME" to BLOCK,
            "RETRIED" to ALLOW,
            "RETRIED_DNSSEC" to ALLOW,
            "IN_PROGRESS" to ALLOW,
            "DBBUSY" to BLOCK,
            "SPECIAL_DOMAIN" to BLOCK,
            "CACHE_STALE" to CACHE,
            "EXTERNAL_BLOCKED_EDE15" to BLOCK
        )
        val entries = expected.keys.mapIndexed { id, status -> entry(id, status = "\"$status\"") }

        val log = read(*entries.toTypedArray()).getOrThrow()

        assertThat(log.entries.associate { it.reportedStatus to it.status.category }).isEqualTo(expected)
    }

    @Test
    fun `values from a newer Pi-hole are kept as they are`(): Unit = runBlocking {
        val log = read(
            entry(1),
            entry(2, type = "\"TYPE257\""),
            entry(3, type = "\"TYPE65000\""),
            entry(4, status = "\"FUTURE_STATUS\""),
            entry(5, reply = "\"FUTURE_REPLY\"", dnssec = "\"FUTURE_DNSSEC\""),
            entry(6, status = "null", reply = "null", dnssec = "null")
        ).getOrThrow()

        assertThat(log.unreadableEntries).isEqualTo(0)
        assertThat(log.entries.map { it.queryType.displayName })
            .containsExactly("A", "CAA (TYPE257)", "TYPE65000", "A", "A", "A").inOrder()
        val futureStatus = log.entries.single { it.id == 4 }
        assertThat(futureStatus.reportedStatus).isEqualTo("FUTURE_STATUS")
        assertThat(futureStatus.status.category).isEqualTo(UNKNOWN)
        val futureReply = log.entries.single { it.id == 5 }
        assertThat(futureReply.replyType).isEqualTo("FUTURE_REPLY")
        assertThat(futureReply.dnssec).isEqualTo("FUTURE_DNSSEC")
        assertThat(log.entries.single { it.id == 6 }.status.category).isEqualTo(UNKNOWN)
    }

    @Test
    fun `an unknown status is neither blocked nor allowed`(): Unit = runBlocking {
        val entries = arrayOf(
            entry(1, status = "\"GRAVITY\""),
            entry(2, status = "\"FORWARDED\""),
            entry(3, status = "\"FUTURE\"")
        )

        suspend fun shown(status: LogEntryStatus) = read(*entries, status = status).getOrThrow().entries.map { it.id }

        assertThat(shown(LogEntryStatus.ALL)).containsExactly(1, 2, 3)
        assertThat(shown(LogEntryStatus.BLOCKED)).containsExactly(1)
        assertThat(shown(LogEntryStatus.ALLOWED)).containsExactly(2)
    }

    @Test
    fun `the Pi-hole is asked for a type by the name that it gave`(): Unit = runBlocking {
        var askedFor: String? = null
        piHoles.home.server.answerSignedIn = {
            askedFor = it.url.queryParameter("type")
            json(200, """{"queries":[]}""")
        }

        assertThat(read(type = "TYPE257").getOrThrow().entries).isEmpty()

        assertThat(askedFor).isEqualTo("TYPE257")
    }

    @Test
    fun `an entry needs only what the app cannot do without`(): Unit = runBlocking {
        val sparse = """{"id":1,"time":1766563200.5,"type":"A","domain":"a.example","reply":{"time":0.1},
            "client":{"ip":"192.0.2.1"}}"""

        val log = read(sparse).getOrThrow()

        assertThat(log.unreadableEntries).isEqualTo(0)
        assertThat(log.entries.single().status.category).isEqualTo(UNKNOWN)
    }

    @Test
    fun `an entry that makes no sense is left out and counted`(): Unit = runBlocking {
        val damaged = listOf(
            entry(type = "null"),
            entry(time = "\"yesterday\""),
            """{"id":7}""",
            "null",
            "[]",
            "\"text\""
        )

        damaged.forEach { damagedEntry ->
            val log = read(entry(1), damagedEntry, entry(2)).getOrThrow()

            assertWithMessage(damagedEntry).that(log.entries.map { it.id }).containsExactly(1, 2).inOrder()
            assertWithMessage(damagedEntry).that(log.unreadableEntries).isEqualTo(1)
        }
    }

    @Test
    fun `the count does not depend on the filter`(): Unit = runBlocking {
        val log = read(entry(1), "null", status = LogEntryStatus.BLOCKED).getOrThrow()

        assertThat(log).isEqualTo(QueryLog(emptyList(), unreadableEntries = 1))
    }

    @Test
    fun `an answer that is no query log is a failure`(): Unit = runBlocking {
        assertThat(read("null", "{}").exceptionOrNull())
            .isInstanceOf(PiHoleRequestException.UnexpectedAnswer::class.java)

        listOf("""{"took":0.1}""", """{"queries":null}""", """{"queries":{}}""", """{"queries":[{""").forEach {
            answerWith(it)
            assertWithMessage(it).that(read().isFailure).isTrue()
        }
    }

    @Test
    fun `numbers beside the entries may be missing or null`(): Unit = runBlocking {
        assertThat(read(entry(1), cursor = "null").getOrThrow().entries).hasSize(1)
        answerWith("""{"queries":[${entry(1)}]}""")
        assertThat(read().getOrThrow().entries).hasSize(1)
    }

    @Test
    fun `statistics keep a type from a newer Pi-hole`(): Unit = runBlocking {
        answerWith("""{"types":{"A":3,"FUTURE":1},"took":0.1}""")

        val shares = piHoles.statistics.fetchQueryTypes(piHoles.home.connection).getOrThrow()

        assertThat(shares.associate { it.type to it.percentage }).containsExactly("A (IPv4)", 75f, "FUTURE", 25f)
    }
}
