package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.data.model.requests.PiHoleAdlistRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAdlistsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAdlistsResponseData.AdlistData
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import java.net.URLDecoder
import java.util.concurrent.ConcurrentSkipListMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * The block and allow lists of a Pi-hole. A list is told apart by its address and its type. It is saved before its
 * groups, and kept when one of them is unknown.
 */
class FakeAdlists(private val versions: FakeVersion, private val knownGroups: () -> Set<Int>) {

    private val stored = ConcurrentSkipListMap<Int, AdlistData>()
    private val lastId = AtomicInteger()

    val all: List<AdlistData> get() = ArrayList(stored.values)

    fun find(address: String, type: String = "block"): AdlistData? =
        stored.values.find { it.address == address && it.type == type }

    fun add(
        address: String,
        type: String = "block",
        comment: String = "",
        groups: List<Int> = listOf(0),
        status: Int = 0
    ): AdlistData {
        val id = lastId.incrementAndGet()
        val list = AdlistData(id, address, type, comment, enabled = true, groups = groups, status = status)
        stored[id] = list
        return list
    }

    fun replace(list: AdlistData) {
        stored[list.id] = list
    }

    fun remove(id: Int) {
        stored.remove(id)
    }

    fun answer(request: RecordedRequest): MockResponse? {
        val path = request.url.encodedPath
        if (path != PATH && !path.startsWith("$PATH/")) return null
        val address = URLDecoder.decode(path.removePrefix(PATH).removePrefix("/"), "UTF-8")
        val type = request.url.queryParameter("type").orEmpty()
        return when (request.method) {
            "GET" -> json(200, Json.encodeToString(PiHoleAdlistsResponseData(all)))
            "POST" -> create(type, request.list())
            "PUT" -> change(address, type, request.list())
            "DELETE" -> delete(address, type)
            else -> error("Unexpected ${request.method}")
        }
    }

    private fun create(type: String, list: PiHoleAdlistRequestData): MockResponse {
        val address = checkNotNull(list.address)
        if (find(address, type) != null) return versions.taken(address, "adlist.address, adlist.type")
        return save(add(address, type), list, 201)
    }

    private fun change(address: String, type: String, list: PiHoleAdlistRequestData): MockResponse =
        save(find(address, type) ?: add(address, type), list, 200)

    private fun save(current: AdlistData, list: PiHoleAdlistRequestData, code: Int): MockResponse {
        val savedGroups = list.groups.filter { it in knownGroups() }
        replace(current.copy(comment = list.comment, enabled = list.enabled, groups = savedGroups))
        return if (savedGroups.size == list.groups.size) {
            versions.accepted(code, current.address)
        } else {
            versions.databaseError("FOREIGN KEY constraint failed")
        }
    }

    private fun delete(address: String, type: String): MockResponse {
        val list = find(address, type) ?: return json(404, """{"took":0.1}""")
        remove(list.id)
        return MockResponse(code = 204)
    }

    private fun RecordedRequest.list() = Json.decodeFromString<PiHoleAdlistRequestData>(body?.utf8().orEmpty())

    private companion object {
        const val PATH = "/api/lists"
    }
}
