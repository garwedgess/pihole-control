package eu.wedgess.piholecontrol.data.network

import TestDispatcherProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.AuthApiServiceImpl
import eu.wedgess.piholecontrol.data.api.FilterRulesApiServiceImpl
import eu.wedgess.piholecontrol.data.api.GroupApiServiceImpl
import eu.wedgess.piholecontrol.data.api.StatusApiServiceImpl
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType
import eu.wedgess.piholecontrol.data.repository.ConnectionRepositoryImpl
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.toRefreshFailure
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.InMemoryDatabase
import eu.wedgess.piholecontrol.fakes.InterruptedClients
import eu.wedgess.piholecontrol.fakes.SingleClient
import eu.wedgess.piholecontrol.fakes.edit
import eu.wedgess.piholecontrol.fakes.testTlsInspector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

/**
 * PHC-002, PHC-023, PHC-030. The app's own HTTP clients, database and session code against two servers that behave like
 * Pi-holes.
 */
@RunWith(AndroidJUnit4::class)
class SessionRenewalTest {

    private val livingRoom = FakePiHole("living-room")
    private val office = FakePiHole("office")
    private val livingRoomConnection = livingRoom.connection()
    private val officeConnection = office.connection()

    private val inMemoryDatabase = InMemoryDatabase()
    private val dispatchers = TestDispatcherProvider(io = Dispatchers.IO)
    private val connectionDao = inMemoryDatabase.connectionDao(dispatchers)
    private val okHttpClient = NetworkModule.provideOkHttpClient()
    private val httpClient = httpClient(okHttpClient)
    private val sessions =
        ConnectionSessions(connectionDao, AuthApiServiceImpl(SingleClient(httpClient)), testTlsInspector(), dispatchers)
    private val connectionRepository =
        ConnectionRepositoryImpl(connectionDao, sessions, SingleClient(httpClient), dispatchers)
    private val requestExecutor = PiHoleRequestExecutor(SingleClient(httpClient), sessions)
    private val statusApi = StatusApiServiceImpl(requestExecutor)
    private val filterRulesApi = FilterRulesApiServiceImpl(requestExecutor)

    @Before
    fun storeBothWithExpiredSessions() {
        connectionDao.insert(livingRoomConnection, sessionId = "expired")
        connectionDao.insert(officeConnection, sessionId = "expired")
        connectionDao.setActive(officeConnection.id)
    }

    @After
    fun tearDown() {
        httpClient.close()
        livingRoom.close()
        office.close()
        inMemoryDatabase.driver.close()
    }

    // Isolation between Pi-holes

    @Test
    fun `an expired session is renewed on the Pi-hole of the request, not on the selected one`() = runTest {
        val status = statusApi.fetchStatus(livingRoomConnection)

        assertThat(status.isSuccess).isTrue()
        assertThat(livingRoom.signIns.get()).isEqualTo(1)
        assertThat(livingRoom.requests).containsExactly(
            "GET /api/dns/blocking expired",
            "GET /api/dns/blocking session-of-living-room-1"
        ).inOrder()
        assertThat(storedSession(livingRoomConnection)).isEqualTo("session-of-living-room-1")
        assertThat(office.requestCount).isEqualTo(0)
        assertThat(storedSession(officeConnection)).isEqualTo("expired")
    }

    @Test
    fun `selecting another Pi-hole during a renewal changes nothing for the request`() = runTest {
        connectionDao.setActive(livingRoomConnection.id)
        livingRoom.holdSignIns()
        val disabling = async { statusApi.disableAdBlocking(livingRoomConnection, 30.seconds) }
        livingRoom.duringSignIn { connectionDao.setActive(officeConnection.id) }

        assertThat(disabling.await().isSuccess).isTrue()
        assertThat(livingRoom.changes).containsExactly("POST /api/dns/blocking")
        assertThat(office.requestCount).isEqualTo(0)
    }

    @Test
    fun `a connection removed during a renewal is not signed in and does not come back`() = runTest {
        livingRoom.holdSignIns()
        val status = async { statusApi.fetchStatus(livingRoomConnection) }
        livingRoom.duringSignIn { connectionRepository.deleteById(livingRoomConnection.id) }

        assertThat(status.await().exceptionOrNull()).isInstanceOf(PiHoleRequestException.ConnectionChanged::class.java)
        assertThat(connectionDao.fetchByIdOrNull(livingRoomConnection.id)).isNull()
        assertThat(livingRoom.requests).hasSize(1)
    }

    @Test
    fun `a refusal that arrives after the connection was removed is forgotten`() = runTest {
        livingRoom.password = "another password"
        livingRoom.holdSignIns()
        val status = async { statusApi.fetchStatus(livingRoomConnection) }
        assertThat(livingRoom.awaitSignIn()).isTrue()
        connectionRepository.deleteById(livingRoomConnection.id)
        livingRoom.releaseSignIns()
        assertThat(status.await().isFailure).isTrue()

        livingRoom.password = livingRoomConnection.password
        connectionDao.insert(livingRoomConnection, sessionId = "expired")

        assertThat(statusApi.fetchStatus(livingRoomConnection).isSuccess).isTrue()
    }

    @Test
    fun `a connection removed while its client is fetched gets nothing`() = runTest {
        connectionDao.storeSession(livingRoomConnection, "current")
        livingRoom.acceptSession("current")
        val clients = InterruptedClients(httpClient) { connectionDao.delete(livingRoomConnection.id) }
        val api = StatusApiServiceImpl(PiHoleRequestExecutor(clients, sessions))

        val status = api.fetchStatus(livingRoomConnection)

        assertThat(status.exceptionOrNull()).isInstanceOf(PiHoleRequestException.ConnectionChanged::class.java)
        assertThat(livingRoom.requests).isEmpty()
    }

    @Test
    fun `a connection removed just before the sign-in does not send its password`() = runTest {
        val clients = InterruptedClients(httpClient) { connectionDao.delete(livingRoomConnection.id) }
        val signingIn =
            ConnectionSessions(connectionDao, AuthApiServiceImpl(clients), testTlsInspector(), dispatchers)

        val renewed = runCatching { signingIn.renewSession(livingRoomConnection, rejectedSessionId = "expired") }

        assertThat(renewed.exceptionOrNull()).isInstanceOf(PiHoleRequestException.ConnectionChanged::class.java)
        assertThat(livingRoom.signIns.get()).isEqualTo(0)
    }

    @Test
    fun `a session for a connection that was edited during the sign-in is ended`() = runTest {
        livingRoom.holdSignIns()
        val status = async { statusApi.fetchStatus(livingRoomConnection) }
        livingRoom.duringSignIn {
            connectionRepository.edit(livingRoomConnection.copy(password = "new"))
        }

        assertThat(status.await().isFailure).isTrue()
        assertThat(livingRoom.requests).contains("DELETE /api/auth session-of-living-room-1")
        assertThat(livingRoom.sessions).isEmpty()
    }

    /** Ending it would send the session once more under trust that the user has just taken back. */
    @Test
    fun `a session is not ended when trust was changed during the sign-in`() = runTest {
        livingRoom.holdSignIns()
        val status = async { statusApi.fetchStatus(livingRoomConnection) }
        livingRoom.duringSignIn {
            connectionRepository.edit(
                livingRoomConnection.copy(certificateTrust = CertificateTrust.UserAuthorities)
            )
        }

        assertThat(status.await().isFailure).isTrue()
        assertThat(livingRoom.requests.filter { it.startsWith("DELETE") }).isEmpty()
    }

    @Test
    fun `nothing is sent for a connection that was removed before the request`() = runTest {
        connectionRepository.deleteById(livingRoomConnection.id)

        assertThat(statusApi.disableAdBlocking(livingRoomConnection, 30.seconds).exceptionOrNull())
            .isInstanceOf(PiHoleRequestException.ConnectionChanged::class.java)
        assertThat(livingRoom.requestCount).isEqualTo(0)
    }

    @Test
    fun `an address changed during a renewal never receives the request or its session`() = runTest {
        val movedConnection = livingRoomConnection.copy(port = officeConnection.port)
        livingRoom.holdSignIns()
        val disabling = async { statusApi.disableAdBlocking(livingRoomConnection, 30.seconds) }
        livingRoom.duringSignIn { connectionRepository.edit(movedConnection) }

        assertThat(disabling.await().exceptionOrNull())
            .isInstanceOf(PiHoleRequestException.ConnectionChanged::class.java)
        assertThat(livingRoom.changes).isEmpty()
        assertThat(office.requestCount).isEqualTo(0)
        assertThat(storedSession(livingRoomConnection)).isEmpty()
    }

    @Test
    fun `a renewal with the old password does not replace the session of the new one`() = runTest {
        livingRoom.holdSignIns()
        val oldRequest = async { statusApi.fetchStatus(livingRoomConnection) }
        assertThat(livingRoom.awaitSignIn()).isTrue()
        val editedConnection = livingRoomConnection.copy(password = "new-password")
        connectionRepository.edit(editedConnection)
        assertThat(connectionDao.storeSession(editedConnection, "session-with-new-password")).isTrue()
        livingRoom.releaseSignIns()

        assertThat(oldRequest.await().exceptionOrNull())
            .isInstanceOf(PiHoleRequestException.ConnectionChanged::class.java)
        assertThat(storedSession(livingRoomConnection)).isEqualTo("session-with-new-password")
    }

    @Test
    fun `a slow Pi-hole does not delay another one, and late answers stay with their own`() = runTest {
        livingRoom.holdSignIns()
        val slowStatus = async { statusApi.fetchStatus(livingRoomConnection) }
        assertThat(livingRoom.awaitSignIn()).isTrue()

        assertThat(statusApi.fetchStatus(officeConnection).isSuccess).isTrue()
        assertThat(slowStatus.isCompleted).isFalse()
        livingRoom.releaseSignIns()

        assertThat(slowStatus.await().isSuccess).isTrue()
        assertThat(storedSession(livingRoomConnection)).startsWith("session-of-living-room")
        assertThat(storedSession(officeConnection)).startsWith("session-of-office")
    }

    // Signing in

    @Test
    fun `a wrong password is sent once, however often the app polls`() = runTest {
        livingRoom.password = "changed-on-the-server"

        val results = List(5) { statusApi.fetchStatus(livingRoomConnection) }

        results.forEach {
            assertThat(it.exceptionOrNull()).isInstanceOf(PiHoleRequestException.SignInRefused::class.java)
        }
        assertThat(livingRoom.signIns.get()).isEqualTo(1)
        assertThat(statusApi.fetchStatus(officeConnection).isSuccess).isTrue()
    }

    @Test
    fun `after a refusal the user can try again, once each time`() = runTest {
        livingRoom.password = "changed-on-the-server"
        statusApi.fetchStatus(livingRoomConnection)

        sessions.forgetRefusedSignIn(livingRoomConnection.id)
        repeat(3) { statusApi.fetchStatus(livingRoomConnection) }

        assertThat(livingRoom.signIns.get()).isEqualTo(2)
    }

    @Test
    fun `a session that cannot be stored is ended on the Pi-hole`() = runTest {
        inMemoryDatabase.driver.execute(
            null,
            "CREATE TRIGGER refuse_session BEFORE UPDATE OF EncryptedSid ON Connection " +
                "BEGIN SELECT RAISE(ABORT, 'disk full'); END",
            0
        )

        repeat(2) { assertThat(statusApi.fetchStatus(livingRoomConnection).isFailure).isTrue() }

        assertThat(livingRoom.signIns.get()).isEqualTo(2)
        assertThat(livingRoom.sessions).isEmpty()
    }

    @Test
    fun `without a password there is no session to end when nothing can be stored`() = runTest {
        val noSession = """{"session":{"valid":true,"totp":false,"sid":null,"validity":-1},"took":0.1}"""
        livingRoom.answerInstead = { FakePiHole.json(200, noSession).takeIf { _ -> it.url.encodedPath == "/api/auth" } }
        inMemoryDatabase.driver.execute(
            null,
            "CREATE TRIGGER refuse_session BEFORE UPDATE OF EncryptedSid ON Connection " +
                "BEGIN SELECT RAISE(ABORT, 'disk full'); END",
            0
        )

        assertThat(statusApi.fetchStatus(livingRoomConnection).isFailure).isTrue()

        assertThat(livingRoom.requests.filter { it.startsWith("DELETE") }).isEmpty()
    }

    @Test
    fun `correcting the password in the connection restores it`() = runTest {
        livingRoom.password = "changed-on-the-server"
        statusApi.fetchStatus(livingRoomConnection)
        val correctedConnection = livingRoomConnection.copy(password = "changed-on-the-server")

        connectionRepository.edit(correctedConnection)

        assertThat(statusApi.fetchStatus(correctedConnection).isSuccess).isTrue()
    }

    @Test
    fun `a sign-in that fails for another reason is tried again by the next request`() = runTest {
        val temporaryFailures = listOf(
            FakePiHole.json(429, """{"error":{"key":"rate_limiting","message":"Rate-limiting"},"took":0.1}"""),
            FakePiHole.json(429, """{"error":{"key":"api_seats_exceeded","message":"No seats"},"took":0.1}"""),
            FakePiHole.json(503, "starting"),
            FakePiHole.json(200, "{"),
            FakePiHole.lostConnection()
        )
        temporaryFailures.forEachIndexed { index, failure ->
            livingRoom.answerInstead = { failure.takeIf { _ -> it.url.encodedPath == "/api/auth" } }

            val error = statusApi.fetchStatus(livingRoomConnection).exceptionOrNull()

            assertThat(error).isNotNull()
            assertThat(error).isNotInstanceOf(PiHoleRequestException.SignInRefused::class.java)
            assertThat(livingRoom.signIns.get()).isEqualTo(index + 1)
        }
        livingRoom.answerInstead = { null }
        assertThat(statusApi.fetchStatus(livingRoomConnection).isSuccess).isTrue()
    }

    @Test
    fun `a Pi-hole that wants a two-factor code is not asked again`() = runTest {
        val noCode = """{"error":{"key":"bad_request","message":"No 2FA token found in JSON payload"},"took":0.1}"""
        livingRoom.answerInstead = { FakePiHole.json(400, noCode).takeIf { _ -> it.url.encodedPath == "/api/auth" } }

        val errors = List(3) { statusApi.fetchStatus(livingRoomConnection).exceptionOrNull() }

        errors.forEach { assertThat(it).isInstanceOf(PiHoleRequestException.SignInRefused::class.java) }
        assertThat(errors.first()).hasMessageThat().contains("two-factor")
        assertThat(livingRoom.signIns.get()).isEqualTo(1)
    }

    @Test
    fun `a Pi-hole without a password needs no session id`() = runTest {
        val noPassword = """{"session":{"valid":true,"totp":false,"sid":null,"validity":-1,""" +
            """"message":"password incorrect"},"took":0.1}"""
        livingRoom.answerInstead = {
            when {
                it.url.encodedPath == "/api/auth" -> FakePiHole.json(200, noPassword)
                it.headers["sid"] == "" -> FakePiHole.json(200, """{"blocking":"enabled","timer":null,"took":0.1}""")
                else -> null
            }
        }

        assertThat(statusApi.fetchStatus(livingRoomConnection).isSuccess).isTrue()
        assertThat(storedSession(livingRoomConnection)).isEmpty()
    }

    @Test
    fun `a session id that cannot be sent is neither stored nor fatal`() = runTest {
        val unusable = """{"session":{"valid":true,"totp":false,"sid":"caf\u00e9","validity":1800},"took":0.1}"""
        livingRoom.answerInstead = { FakePiHole.json(200, unusable).takeIf { _ -> it.url.encodedPath == "/api/auth" } }

        assertThat(statusApi.fetchStatus(livingRoomConnection).exceptionOrNull())
            .isInstanceOf(PiHoleRequestException.UnexpectedAnswer::class.java)
        livingRoom.answerInstead = { null }

        assertThat(statusApi.fetchStatus(livingRoomConnection).isSuccess).isTrue()
    }

    @Test
    fun `a refusal by something in front of the Pi-hole does not start a sign-in`() = runTest {
        val refusals = listOf(
            MockResponse(code = 401, body = "Authorization Required"),
            FakePiHole.json(403, """{"error":{"key":"forbidden","message":"Forbidden"},"took":0.1}""")
        )
        refusals.forEach { refusal ->
            livingRoom.answerInstead = { refusal }

            assertThat(statusApi.fetchStatus(livingRoomConnection).isFailure).isTrue()
        }

        assertThat(livingRoom.signIns.get()).isEqualTo(0)
        assertThat(livingRoom.requests).hasSize(refusals.size)
    }

    // Several requests at once

    @Test
    fun `twenty requests with one expired session sign in once`() = runTest {
        livingRoom.holdSignIns()
        val statuses = List(20) { async { statusApi.fetchStatus(livingRoomConnection) } }
        assertThat(livingRoom.awaitSignIn()).isTrue()
        livingRoom.releaseSignIns()

        assertThat(statuses.awaitAll().all { it.isSuccess }).isTrue()
        assertThat(livingRoom.signIns.get()).isEqualTo(1)
    }

    @Test
    fun `an answer to the old session that arrives after the renewal does not sign in again`() = runTest {
        statusApi.fetchStatus(livingRoomConnection)

        val sessionId = sessions.renewSession(livingRoomConnection, rejectedSessionId = "expired")

        assertThat(sessionId).isEqualTo("session-of-living-room-1")
        assertThat(livingRoom.signIns.get()).isEqualTo(1)
    }

    @Test
    fun `reading the groups renews an expired session`() = runTest {
        livingRoom.answerInstead = { request ->
            FakePiHole.json(200, """{"groups":[],"took":0.1}""")
                .takeIf { request.headers["sid"] == "session-of-living-room-1" }
        }

        val groups = GroupApiServiceImpl(requestExecutor).fetchAllGroups(livingRoomConnection)

        assertThat(groups.getOrThrow().groups).isEmpty()
        assertThat(livingRoom.requests).containsExactly(
            "GET /api/groups expired",
            "GET /api/groups session-of-living-room-1"
        ).inOrder()
        assertThat(livingRoom.signIns.get()).isEqualTo(1)
    }

    @Test
    fun `every expiry is renewed, not only the first`() = runTest {
        repeat(3) {
            livingRoom.expireSession()
            assertThat(statusApi.fetchStatus(livingRoomConnection).isSuccess).isTrue()
        }

        assertThat(livingRoom.signIns.get()).isEqualTo(3)
    }

    @Test
    fun `cancelling the request that started a renewal does not fail those waiting for it`() = runTest {
        livingRoom.holdSignIns()
        val firstRequest = async { statusApi.fetchStatus(livingRoomConnection) }
        assertThat(livingRoom.awaitSignIn()).isTrue()
        val waitingRequest = async { statusApi.fetchStatus(livingRoomConnection) }

        firstRequest.cancelAndJoin()
        livingRoom.releaseSignIns()

        assertThat(waitingRequest.await().isSuccess).isTrue()
        assertThat(livingRoom.signIns.get()).isEqualTo(1)
    }

    @Test
    fun `a renewal nobody waits for any more still stores its session`() = runTest {
        livingRoom.holdSignIns()
        val request = async { statusApi.fetchStatus(livingRoomConnection) }
        assertThat(livingRoom.awaitSignIn()).isTrue()
        request.cancelAndJoin()
        livingRoom.releaseSignIns()

        // Joins the running renewal, or finds its session. Either way there is no second sign-in.
        assertThat(sessions.renewSession(livingRoomConnection, "expired")).isEqualTo("session-of-living-room-1")
        assertThat(livingRoom.signIns.get()).isEqualTo(1)
    }

    // Repeating requests

    @Test
    fun `a request is repeated at most once`() = runTest {
        livingRoom.answerInstead = { FakePiHole.unauthorized().takeIf { _ -> it.url.encodedPath != "/api/auth" } }

        assertThat(statusApi.fetchStatus(livingRoomConnection).isFailure).isTrue()

        assertThat(livingRoom.requests).hasSize(2)
        assertThat(livingRoom.signIns.get()).isEqualTo(1)
    }

    @Test
    fun `a change refused for its session is made exactly once`() = runTest {
        assertThat(statusApi.disableAdBlocking(livingRoomConnection, 30.seconds).isSuccess).isTrue()
        livingRoom.expireSession()
        filterRulesApi.removeFilterRule(livingRoomConnection, "ads.example", PiHoleFilterRuleType.DENY)

        assertThat(livingRoom.changes).containsExactly(
            "POST /api/dns/blocking",
            "DELETE /api/domains/deny/exact/ads.example"
        ).inOrder()
    }

    @Test
    fun `a change is not repeated when its answer is lost`() = runTest {
        livingRoom.answerInstead = { FakePiHole.lostConnection() }

        val changes = listOf(
            statusApi.disableAdBlocking(livingRoomConnection, 30.seconds),
            filterRulesApi.removeFilterRule(livingRoomConnection, "ads.example", PiHoleFilterRuleType.DENY)
        )

        changes.forEach {
            assertThat(it.exceptionOrNull()).isInstanceOf(PiHoleRequestException.OutcomeUnknown::class.java)
        }
        assertThat(livingRoom.requests).hasSize(2)
    }

    @Test
    fun `a change is not repeated when its answer does not come in time`() = runTest {
        livingRoom.answerInstead = { MockResponse.Builder().onResponseStart(SocketEffect.Stall).build() }
        val impatientHttpClient = httpClient(okHttpClient.newBuilder().readTimeout(SHORT_TIMEOUT).build())
        val statusApi = StatusApiServiceImpl(PiHoleRequestExecutor(SingleClient(impatientHttpClient), sessions))

        val disabling = statusApi.disableAdBlocking(livingRoomConnection, 30.seconds)

        assertThat(disabling.exceptionOrNull()).isInstanceOf(PiHoleRequestException.OutcomeUnknown::class.java)
        assertThat(livingRoom.requests).hasSize(1)
    }

    @Test
    fun `a change that cannot have arrived is reported as not made`() = runTest {
        livingRoom.close()

        val disabling = statusApi.disableAdBlocking(livingRoomConnection, 30.seconds)

        assertThat(disabling.exceptionOrNull()).isInstanceOf(PiHoleRequestException.Unreachable::class.java)
    }

    @Test
    fun `cancelling a change does not send it again`() = runTest {
        val changeReceived = CountDownLatch(1)
        livingRoom.answerInstead = {
            changeReceived.countDown()
            MockResponse.Builder().onResponseStart(SocketEffect.Stall).build()
        }
        val disabling = async { statusApi.disableAdBlocking(livingRoomConnection, 30.seconds) }
        assertThat(changeReceived.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue()

        disabling.cancelAndJoin()
        livingRoom.answerInstead = { null }
        statusApi.fetchStatus(livingRoomConnection)

        assertThat(livingRoom.requests.count { it.startsWith("POST") }).isEqualTo(1)
    }

    @Test
    fun `a redirect to another server gets neither the session nor the password`() = runTest {
        livingRoom.answerInstead = {
            MockResponse.Builder().code(307).addHeader("Location", office.url + "api/anything").build()
        }

        // PHC-104: it is said to be a redirect, not that nothing answers.
        val status = statusApi.fetchStatus(livingRoomConnection).exceptionOrNull()
        assertThat(status).isInstanceOf(PiHoleRequestException.Redirected::class.java)
        assertThat(status?.toRefreshFailure()?.reason).isEqualTo(RefreshFailure.Reason.Redirected)
        assertThat(runCatching { sessions.renewSession(livingRoomConnection, "expired") }.exceptionOrNull())
            .isInstanceOf(PiHoleRequestException.Redirected::class.java)
        // A change may have been made by whoever answered, so that stays what is said about it.
        assertThat(statusApi.disableAdBlocking(livingRoomConnection, 30.seconds).exceptionOrNull())
            .isInstanceOf(PiHoleRequestException.OutcomeUnknown::class.java)

        assertThat(livingRoom.requestCount).isEqualTo(3)
        assertThat(office.requestCount).isEqualTo(0)
    }

    @Test
    fun `a redirect that only adds a slash is followed`() = runTest {
        livingRoom.answerInstead = {
            MockResponse.Builder().code(308).addHeader("Location", "/api/dns/blocking/").build()
                .takeIf { _ -> it.url.encodedPath == "/api/dns/blocking" }
        }

        statusApi.fetchStatus(livingRoomConnection)

        assertThat(livingRoom.requests).contains("GET /api/dns/blocking/ session-of-living-room-1")
    }

    /** Another path can be another service behind the same proxy. */
    @Test
    fun `a redirect to another path on the same server is not followed with the session`() = runTest {
        livingRoom.answerInstead = {
            MockResponse.Builder().code(308).addHeader("Location", "/moved/api/dns/blocking").build()
                .takeIf { _ -> it.url.encodedPath == "/api/dns/blocking" }
        }

        assertThat(statusApi.fetchStatus(livingRoomConnection).isSuccess).isFalse()

        assertThat(livingRoom.requests.filter { "/moved/" in it }).isEmpty()
    }

    private fun httpClient(okHttpClient: OkHttpClient) =
        NetworkModule.buildHttpClient(okHttpClient)

    private fun runTest(test: suspend CoroutineScope.() -> Unit) = runBlocking(Dispatchers.IO) {
        withTimeout(WAIT_SECONDS.seconds, test)
    }

    private fun storedSession(connection: ConnectionEntity) =
        connectionDao.sessionId(connectionDao.fetchById(connection.id))

    /** Runs [action] after the Pi-hole received the sign-in and before it answers. */
    private suspend fun FakePiHole.duringSignIn(action: suspend () -> Unit) {
        assertThat(awaitSignIn()).isTrue()
        action()
        releaseSignIns()
    }

    private companion object {
        const val WAIT_SECONDS = 30L
        val SHORT_TIMEOUT = 300.milliseconds.toJavaDuration()
    }
}
