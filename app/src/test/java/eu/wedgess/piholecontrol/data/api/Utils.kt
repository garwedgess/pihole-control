package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.client.HttpClient
import io.mockk.coEvery
import io.mockk.mockk
import java.io.File

internal fun loadJson(directory: String, fileName: String): String {
    return File("src/test/resources/json/$directory/$fileName").readText(Charsets.UTF_8)
}

fun ConnectionEntity.toConnection() = Connection(
    Id = this.id,
    Name = this.name,
    Protocol = this.protocol,
    Host = this.host,
    Port = this.port,
    Password = this.password,
    ApiPath = this.apiPath,
    Sid = "",
    AuthUserName = this.authUsername,
    AuthPassword = this.authPassword,
    AuthRealm = this.authRealm,
    TrustAllCerts = this.trustAllCerts,
    IsDeleted = this.isDeleted,
    Active = this.isActive
)

/** Sends requests with fixed sessions, for tests of what an API service sends and reads. */
internal fun requestExecutor(
    defaultHttpClient: HttpClient,
    trustAllCertsHttpClient: HttpClient
): PiHoleRequestExecutor {
    val connectionSessions = mockk<ConnectionSessions>()
    coEvery { connectionSessions.currentSessionId(any()) } returns "session-id"
    coEvery { connectionSessions.renewSession(any(), any()) } returns "renewed-session-id"
    return PiHoleRequestExecutor(defaultHttpClient, trustAllCertsHttpClient, connectionSessions)
}
