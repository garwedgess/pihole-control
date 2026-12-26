package eu.wedgess.piholecontrol.journeys

import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.net.HttpURLConnection
import java.net.URL

/** Reads a disposable Pi-hole over its API, with a session of its own, to check what the app did to it. */
class DisposablePiHole(private val api: String, password: String) : Closeable {

    data class Group(val id: Int, val comment: String, val enabled: Boolean)

    data class Adlist(val comment: String, val enabled: Boolean, val groups: Set<Int>)

    private var session: String? = null

    init {
        session = send("POST", "/auth", JSONObject().put("password", password).toString())
            .getJSONObject("session")
            .getString("sid")
    }

    fun group(name: String): Group? = send("GET", "/groups").getJSONArray("groups").objects()
        .find { it.getString("name") == name }
        ?.let { Group(it.getInt("id"), it.text("comment"), it.getBoolean("enabled")) }

    fun list(address: String, type: String): Adlist? = send("GET", "/lists").getJSONArray("lists").objects()
        .find { it.getString("address") == address && it.getString("type") == type }
        ?.let { list ->
            val groups = list.getJSONArray("groups")
            Adlist(
                list.text("comment"),
                list.getBoolean("enabled"),
                (0 until groups.length()).map(groups::getInt).toSet()
            )
        }

    override fun close() {
        send("DELETE", "/auth")
    }

    private fun send(method: String, path: String, body: String? = null): JSONObject {
        val connection = URL(api + path).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = method
            session?.let { connection.setRequestProperty("sid", it) }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            check(connection.responseCode < HttpURLConnection.HTTP_BAD_REQUEST) {
                "$method $path answered ${connection.responseCode}"
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text.ifEmpty { "{}" })
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)

    /** A missing comment is null in the answer. */
    private fun JSONObject.text(name: String) = if (isNull(name)) "" else getString(name)
}
