package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.http.URLProtocol
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Answers over HTTP like a Pi-hole (FTL 6.9): it checks the session before it does anything else. */
class FakePiHole(private val name: String, var password: String = "password-of-$name") {

    /** Every request except sign-ins, as "METHOD path sid". */
    val requests = CopyOnWriteArrayList<String>()

    /** The changes that were carried out. */
    val changes = CopyOnWriteArrayList<String>()
    val signIns = AtomicInteger()

    @Volatile
    private var signInGate: CountDownLatch? = null
    private val signInReceived = CountDownLatch(1)

    /** Replaces the normal answer when it returns one. */
    @Volatile
    var answerInstead: (RecordedRequest) -> MockResponse? = { null }

    /** Answers a request whose session is valid, when it returns an answer. */
    @Volatile
    var answerSignedIn: (RecordedRequest) -> MockResponse? = { null }

    /** The sessions that are open. A sign-in adds one and ends none, as on a real Pi-hole. */
    val sessions = CopyOnWriteArraySet<String>()

    private val server = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = answer(request)
        }
        start()
    }

    val url get() = server.url("/").toString()
    val requestCount get() = server.requestCount

    fun connection() = ConnectionEntity.default.copy(
        id = UUID.randomUUID(),
        name = name,
        protocol = URLProtocol.HTTP,
        host = server.hostName,
        port = server.port,
        apiPath = "/api",
        password = password
    )

    fun acceptSession(sessionId: String) {
        sessions.clear()
        sessions += sessionId
    }

    fun expireSession() {
        sessions.clear()
    }

    /** From now on sign-ins are received but not answered, until [releaseSignIns]. */
    fun holdSignIns() {
        signInGate = CountDownLatch(1)
    }

    fun awaitSignIn(): Boolean = signInReceived.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)

    fun releaseSignIns() {
        signInGate?.countDown()
    }

    fun close() {
        releaseSignIns()
        server.close()
    }

    /** What was asked for, with the query of each request. */
    val targets = CopyOnWriteArrayList<String>()

    private fun answer(request: RecordedRequest): MockResponse {
        targets += request.target
        val isAuthentication = request.url.encodedPath == "/api/auth"
        val isSignIn = isAuthentication && request.method == "POST"
        if (isSignIn) signIns.incrementAndGet() else requests += "${request.line()} ${request.headers["sid"]}"
        if (isSignIn) {
            signInReceived.countDown()
            signInGate?.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)
        }
        answerInstead(request)?.let { return it }
        return when {
            isSignIn -> answerSignIn(request)
            request.headers["sid"] !in sessions -> unauthorized()
            isAuthentication -> MockResponse(code = 204).also { sessions -= request.headers["sid"] }
            else -> {
                if (request.method != "GET") changes += request.line()
                answerSignedIn(request) ?: answerWithSession(request)
            }
        }
    }

    private fun answerSignIn(request: RecordedRequest): MockResponse {
        val isPasswordRight = request.jsonBody().contains("\"password\":\"$password\"")
        if (!isPasswordRight) return json(401, REFUSED_SIGN_IN)
        val sessionId = "session-of-$name-${signIns.get()}"
        sessions += sessionId
        return json(200, """{"session":{"valid":true,"totp":false,"sid":"$sessionId","validity":1800},"took":0.1}""")
    }

    private fun answerWithSession(request: RecordedRequest): MockResponse {
        val isDisabling = request.jsonBody().contains("\"blocking\":false")
        return when {
            request.method == "DELETE" -> MockResponse(code = 204)
            isDisabling -> json(200, """{"blocking":"disabled","timer":null,"took":0.1}""")
            else -> json(200, """{"blocking":"enabled","timer":null,"took":0.1}""")
        }
    }

    private fun RecordedRequest.jsonBody() = body?.utf8().orEmpty().filterNot { it.isWhitespace() }

    private fun RecordedRequest.line() = "$method ${url.encodedPath}"

    companion object {
        private const val MAX_WAIT_SECONDS = 20L
        const val REFUSED_SIGN_IN = """{"session":{"valid":false,"totp":false,"sid":null,"validity":-1,""" +
            """"message":"password incorrect"},"took":0.1}"""

        fun json(code: Int, body: String) = MockResponse.Builder()
            .code(code)
            .addHeader("Content-Type", "application/json")
            .body(body)
            .build()

        fun unauthorized() =
            json(401, """{"error":{"key":"unauthorized","message":"Unauthorized","hint":null},"took":0.1}""")

        /** The request arrives, and then the connection breaks. */
        fun lostConnection() = MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()
    }
}
