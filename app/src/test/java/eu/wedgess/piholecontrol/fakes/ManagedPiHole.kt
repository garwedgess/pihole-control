package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData.GroupData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import java.net.URLDecoder
import java.util.concurrent.ConcurrentSkipListMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** A Pi-hole with rules, groups, Local DNS records and diagnosis messages. [groupNames] are its groups 1, 2, 3… */
class ManagedPiHole(name: String, vararg groupNames: String) {

    val server = FakePiHole(name)
    val connection: ConnectionEntity = server.connection()
    val rules = FakeFilterRules()
    val hosts = CopyOnWriteArraySet<String>()
    val messages = ConcurrentSkipListMap<Int, String>()

    private val groups = ConcurrentSkipListMap<Int, GroupData>()

    /** While this is closed, a request whose path ends with [heldPath] waits for its answer. */
    @Volatile
    private var gate = CountDownLatch(0)

    @Volatile
    private var heldPath: String? = null

    init {
        (listOf("Default") + groupNames).forEachIndexed { id, groupName -> addGroup(id, groupName) }
        server.acceptSession("session-id")
        server.answerSignedIn = ::answer
    }

    fun addGroup(id: Int, name: String, isEnabled: Boolean = true) {
        groups[id] = GroupData(name, comment = null, enabled = isEnabled, id = id, dateAdded = 1, dateModified = 1)
        rules.groups += id
    }

    fun removeGroup(id: Int) {
        groups.remove(id)
        rules.groups -= id
    }

    /** Answers to [path] are held back until [release]. */
    fun hold(path: String) {
        gate = CountDownLatch(1)
        heldPath = path
    }

    fun release() {
        heldPath = null
        gate.countDown()
    }

    fun close() {
        release()
        server.close()
    }

    private fun answer(request: RecordedRequest): MockResponse? {
        val path = request.url.encodedPath
        if (heldPath?.let(path::endsWith) == true) gate.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)
        return when {
            path == "/api/groups" -> json(200, Json.encodeToString(PiHoleGroupsResponseData(groups.values.toList())))
            path == "/api/config/dns/hosts" ->
                json(200, """{"config":{"dns":{"hosts":${Json.encodeToString(hosts.toList())}}},"took":0.1}""")
            path.startsWith(HOSTS_PREFIX) -> changeHost(request.method, path.removePrefix(HOSTS_PREFIX))
            path == "/api/info/messages" -> json(200, listOfMessages())
            path.startsWith(MESSAGES_PREFIX) -> dismiss(path.removePrefix(MESSAGES_PREFIX))
            else -> rules.answer(request)
        }
    }

    private fun changeHost(method: String, encodedHost: String): MockResponse {
        val host = URLDecoder.decode(encodedHost, "UTF-8")
        val isChanged = if (method == "DELETE") hosts.remove(host) else hosts.add(host)
        return when {
            !isChanged && method == "DELETE" -> json(404, """{"took":0.1}""")
            method == "DELETE" -> MockResponse(code = 204)
            else -> json(201, """{"took":0.1}""")
        }
    }

    private fun dismiss(ids: String): MockResponse {
        val dismissed = ids.split(",", "%2C").mapNotNull { messages.remove(it.toInt()) }
        return if (dismissed.isEmpty()) json(404, """{"took":0.1}""") else MockResponse(code = 204)
    }

    private fun listOfMessages() = messages.entries.joinToString(prefix = """{"messages":[""", postfix = "]}") {
        """{"id":${it.key},"timestamp":1,"type":"LOAD","plain":"${it.value}","html":""}"""
    }

    private companion object {
        const val HOSTS_PREFIX = "/api/config/dns%2Fhosts/"
        const val MESSAGES_PREFIX = "/api/info/messages/"
        const val MAX_WAIT_SECONDS = 20L
    }
}
