package eu.wedgess.piholecontrol.data.network

import TestDispatcherProvider
import android.app.Application
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import eu.wedgess.piholecontrol.data.api.AuthApiServiceImpl
import eu.wedgess.piholecontrol.data.api.FilterRulesApiServiceImpl
import eu.wedgess.piholecontrol.data.api.LocalDnsApiServiceImpl
import eu.wedgess.piholecontrol.data.api.LogsApiServiceImpl
import eu.wedgess.piholecontrol.data.api.StatusApiServiceImpl
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.mappers.toData
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.InMemoryDatabase
import eu.wedgess.piholecontrol.utils.PrivateLogTree
import io.ktor.http.URLProtocol
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Credentials
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import timber.log.Timber

/**
 * PHC-003. Sends real requests through the app's own HTTP clients with a marker in every secret, then searches
 * everything that reached the system log. Failures are logged the way the app does it.
 */
@RunWith(AndroidJUnit4::class)
class LogPrivacyTest {

    private val server = MockWebServer()
    private lateinit var connection: ConnectionEntity
    private lateinit var requestExecutor: PiHoleRequestExecutor

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val httpClient = NetworkModule.provideHttpClient(NetworkModule.provideOkHttpClient(), context)
    private val authApi = AuthApiServiceImpl(httpClient, httpClient)
    private val inMemoryDatabase = InMemoryDatabase()
    private val connectionDao = ConnectionDao(inMemoryDatabase.database, TestDispatcherProvider())

    @Before
    fun setUp() {
        server.start()
        connection = ConnectionEntity.default.copy(
            name = "marker-name",
            protocol = URLProtocol.HTTP,
            host = server.hostName,
            port = server.port,
            password = "marker-password",
            authUsername = "marker-user",
            authPassword = "marker-proxy-password"
        )
        connectionDao.insert(connection.toData(sessionId = "marker-old-session"))
        requestExecutor = PiHoleRequestExecutor(
            defaultHttpClient = httpClient,
            trustAllCertificatesHttpClient = httpClient,
            connectionSessions = ConnectionSessions(connectionDao, authApi, TestDispatcherProvider())
        )
    }

    @After
    fun tearDown() {
        Timber.uprootAll()
        server.close()
        inMemoryDatabase.driver.close()
    }

    @Test
    fun `a successful login is logged without credentials`() = runBlocking {
        plantDebugLog()
        server.enqueue(sessionResponse())

        val session = authApi.generateSessionId(connection)

        assertThat(session.isSuccess).isTrue()
        assertRequestReachedServerWithSecrets()
        assertLogIsPrivate()
        assertThat(log()).contains("POST /api/auth returned 200")
    }

    @Test
    fun `a refused login is logged without credentials`() = runBlocking {
        plantDebugLog()
        server.enqueue(errorResponse(code = 401))

        authApi.generateSessionId(connection).logFailure()

        assertRequestReachedServerWithSecrets()
        assertLogIsPrivate()
        assertThat(log()).contains("POST /api/auth returned 401")
    }

    @Test
    fun `renewing an expired session is logged without either session id`() = runBlocking {
        plantDebugLog()
        server.enqueue(FakePiHole.unauthorized())
        server.enqueue(sessionResponse())
        server.enqueue(jsonResponse("""{"blocking":"enabled","timer":null,"took":0.1}"""))

        StatusApiServiceImpl(requestExecutor).fetchStatus(connection)

        assertThat(server.requestCount).isEqualTo(3)
        assertThat(connectionDao.fetchById(connection.id).Sid).isEqualTo("marker-session")
        assertLogIsPrivate()
        assertThat(log()).contains("GET /api/dns/blocking returned 200")
    }

    @Test
    fun `rules, DNS records and log filters are left out of logged addresses`() = runBlocking {
        plantDebugLog()
        repeat(3) { server.enqueue(errorResponse(code = 400)) }

        FilterRulesApiServiceImpl(requestExecutor)
            .removeFilterRule(connection, "marker-domain.example", PiHoleFilterRuleType.DENY).logFailure()
        LocalDnsApiServiceImpl(requestExecutor)
            .addLocalDnsRecord(connection, "192.0.2.1 marker-host.example").logFailure()
        LogsApiServiceImpl(requestExecutor).fetchLogs(
            connection = connection,
            limit = 10,
            domain = "marker-domain.example",
            clientIp = "192.0.2.7",
            clientName = "marker-client",
            queryType = null,
            advancedStatus = null,
            from = null,
            until = null
        ).logFailure()

        assertLogIsPrivate()
        assertThat(log()).contains("DELETE /api/domains/deny/exact/* returned 400")
        assertThat(log()).contains("PUT /api/config/dns/hosts/* returned 400")
        assertThat(log()).contains("GET /api/queries returned 400")
    }

    @Test
    fun `an answer that cannot be read is logged without its content`() = runBlocking {
        plantDebugLog()
        server.enqueue(jsonResponse("""{"session":{"sid":"marker-session","valid":"marker-domain.example"}}"""))

        val session = authApi.generateSessionId(connection)

        assertThat(session.exceptionOrNull()).hasMessageThat().doesNotContain("marker")
        assertThat(session.exceptionOrNull()).hasCauseThat().hasMessageThat().contains("marker")
        session.logFailure()
        assertLogIsPrivate()
        assertThat(log()).contains("JsonDecodingException")
    }

    @Test
    fun `a lost connection is logged with its type and without the address`() = runBlocking {
        plantDebugLog()
        server.close()

        authApi.generateSessionId(connection).logFailure()

        assertLogIsPrivate()
        assertThat(log()).contains("POST /api/auth failed after")
        assertThat(log()).contains("ConnectException")
    }

    @Test
    fun `a release build logs failures only`() = runBlocking {
        Timber.plant(PrivateLogTree(Log.WARN))
        server.enqueue(sessionResponse())
        server.enqueue(errorResponse(code = 401))

        authApi.generateSessionId(connection)
        assertThat(log()).doesNotContain("/api/auth")
        authApi.generateSessionId(connection).logFailure()

        assertLogIsPrivate()
        assertThat(log()).contains("POST /api/auth returned 401")
    }

    @Test
    fun `printing a connection shows no credentials`() {
        assertThat(connection.toString()).doesNotContain("marker")
    }

    private fun plantDebugLog() = Timber.plant(PrivateLogTree(Log.VERBOSE))

    private fun Result<*>.logFailure() {
        Timber.e(checkNotNull(exceptionOrNull()), "Request failed")
    }

    private fun log(): String = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }

    private fun assertLogIsPrivate() {
        val secrets = listOf(
            "marker",
            Credentials.basic("marker-user", "marker-proxy-password").removePrefix("Basic "),
            "192.0.2.",
            "${server.hostName}:${server.port}"
        )
        secrets.forEach { assertWithMessage("log").that(log()).doesNotContain(it) }
    }

    private fun assertRequestReachedServerWithSecrets() {
        val request = server.takeRequest()
        assertThat(request.body?.utf8()).contains("marker-password")
        assertThat(request.headers["Authorization"]).isNotNull()
    }

    private fun sessionResponse() = jsonResponse(
        """{"session":{"valid":true,"totp":false,"sid":"marker-session","csrf":"marker-csrf","validity":300}}"""
    ).newBuilder().addHeader("Set-Cookie", "sid=marker-session").build()

    private fun errorResponse(code: Int) =
        jsonResponse("""{"error":{"key":"error","message":"marker-message","hint":"marker-domain.example"}}""")
            .newBuilder().code(code).build()

    private fun jsonResponse(body: String) =
        MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build()
}
