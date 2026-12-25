package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.fakes.SuccessOrErrorClients
import io.ktor.client.HttpClient
import io.mockk.coEvery
import io.mockk.mockk
import java.io.File

internal fun loadJson(directory: String, fileName: String): String {
    return File("src/test/resources/json/$directory/$fileName").readText(Charsets.UTF_8)
}

/** Sends requests with fixed sessions, for tests of what an API service sends and reads. */
internal fun requestExecutor(
    defaultHttpClient: HttpClient,
    errorHttpClient: HttpClient
): PiHoleRequestExecutor {
    val connectionSessions = mockk<ConnectionSessions>()
    coEvery { connectionSessions.currentSessionId(any()) } returns "session-id"
    coEvery { connectionSessions.renewSession(any(), any()) } returns "renewed-session-id"
    return PiHoleRequestExecutor(SuccessOrErrorClients(defaultHttpClient, errorHttpClient), connectionSessions)
}
