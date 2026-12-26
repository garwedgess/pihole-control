package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.data.model.requests.PiHoleGroupRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData.GroupData
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import java.net.URLDecoder
import java.util.concurrent.ConcurrentSkipListMap

/**
 * The groups of a Pi-hole. It creates a group that is changed but does not exist, as it does with rules, and tells that
 * a name is taken the way the version does: 6.0 in a successful answer, later ones with an error.
 *
 * @param onChange told about each group that now exists or no longer does, for what refers to groups.
 */
class FakeGroups(private val versions: FakeVersion, private val onChange: (id: Int, exists: Boolean) -> Unit) {

    private val stored = ConcurrentSkipListMap<Int, GroupData>()

    val all: List<GroupData> get() = ArrayList(stored.values)

    fun named(name: String): GroupData? = stored.values.find { it.name == name }

    fun add(id: Int, name: String, isEnabled: Boolean = true, comment: String? = null) {
        stored[id] = GroupData(name, comment, isEnabled, id = id, dateAdded = 1, dateModified = 1)
        onChange(id, true)
    }

    fun remove(id: Int) {
        stored.remove(id)
        onChange(id, false)
    }

    fun answer(request: RecordedRequest): MockResponse? {
        val path = request.url.encodedPath
        if (path != PATH && !path.startsWith("$PATH/")) return null
        val name = URLDecoder.decode(path.removePrefix(PATH).removePrefix("/"), "UTF-8")
        return when (request.method) {
            "GET" -> json(200, Json.encodeToString(PiHoleGroupsResponseData(all)))
            "POST" -> create(request.group())
            "PUT" -> change(name, request.group())
            "DELETE" -> delete(name)
            else -> error("Unexpected ${request.method}")
        }
    }

    private fun create(group: PiHoleGroupRequestData): MockResponse {
        if (named(group.name) != null) return versions.taken(group.name, "group.name")
        add(nextId(), group.name, group.enabled, group.comment)
        return versions.accepted(201, group.name)
    }

    private fun change(name: String, group: PiHoleGroupRequestData): MockResponse {
        val id = named(name)?.id ?: nextId()
        if (stored.values.any { it.name == group.name && it.id != id }) {
            return versions.taken(group.name, "group.name")
        }
        add(id, group.name, group.enabled, group.comment)
        return versions.accepted(200, group.name)
    }

    private fun delete(name: String): MockResponse {
        val group = named(name) ?: return json(404, """{"took":0.1}""")
        remove(group.id)
        return MockResponse(code = 204)
    }

    private fun nextId() = (stored.keys.maxOrNull() ?: -1) + 1

    private fun RecordedRequest.group() = Json.decodeFromString<PiHoleGroupRequestData>(body?.utf8().orEmpty())

    private companion object {
        const val PATH = "/api/groups"
    }
}
