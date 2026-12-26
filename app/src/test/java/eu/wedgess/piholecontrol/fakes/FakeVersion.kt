package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse

/** How the answers to changes differ between the oldest supported Pi-hole and later ones. */
class FakeVersion {

    @Volatile
    var isOldest = false

    fun accepted(code: Int, item: String): MockResponse = json(
        code,
        """{"processed":{"errors":[],"success":[{"item":${Json.encodeToString(item)}}]},"took":0.1}"""
    )

    /** What a Pi-hole answers when the name or address is in use. */
    fun taken(item: String, column: String): MockResponse = if (isOldest) {
        json(
            201,
            """{"processed":{"errors":[{"item":${Json.encodeToString(item)},""" +
                """"error":"UNIQUE constraint failed: $column"}],"success":[]},"took":0.1}"""
        )
    } else {
        // FTL replaces what the database said with words of its own.
        databaseError("The item is already present")
    }

    fun databaseError(hint: String): MockResponse = json(
        400,
        """{"error":{"key":"database_error","message":"Could not add to gravity database",""" +
            """"hint":"$hint"},"took":0.1}"""
    )
}
