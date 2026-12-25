package eu.wedgess.piholecontrol.data.network.tls

import TestDispatcherProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.CertificateProblem
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.toCertificateProblem
import eu.wedgess.piholecontrol.fakes.RecordingTlsServer
import eu.wedgess.piholecontrol.fakes.TestCertificates
import eu.wedgess.piholecontrol.fakes.TestCertificates.fingerprint
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.URLProtocol
import kotlinx.coroutines.runBlocking
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.security.cert.X509Certificate
import java.util.UUID
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

private const val PASSWORD = "synthetic-password"
private const val SESSION = "synthetic-session"

/**
 * PHC-017. Real handshakes with a server that keeps every byte of application data. Wherever a certificate is refused,
 * the server must have received nothing: no request line, header or password.
 */
@RunWith(AndroidJUnit4::class)
class CertificateTrustOverTlsTest {

    private val installed = mutableListOf<X509Certificate>()
    private val servers = mutableListOf<RecordingTlsServer>()
    private val okHttpClient = TestCertificates.clientWhosePlatformTrusts(TestCertificates.authority)
    private val clients = PiHoleHttpClients(okHttpClient, { installed.toList() }, NetworkModule::buildHttpClient)
    private val inspector = TlsInspector(okHttpClient, TestDispatcherProvider())

    /** An authority that Android did not come with. */
    private val ownAuthority = HeldCertificate.Builder().certificateAuthority(0).commonName("Home authority").build()

    @After
    fun tearDown() = servers.forEach { it.close() }

    private fun server(certificate: HeldCertificate) = RecordingTlsServer(certificate).also(servers::add)

    private fun connection(
        server: RecordingTlsServer,
        trust: CertificateTrust,
        id: UUID = UUID.randomUUID()
    ) = ConnectionEntity.default.copy(
        id = id,
        protocol = URLProtocol.HTTPS,
        host = "127.0.0.1",
        port = server.port,
        certificateTrust = trust
    )

    private fun HttpClient.signIn(connection: ConnectionEntity): Result<Int> = runBlocking {
        runCatching {
            post("https://${connection.host}:${connection.port}/api/auth") {
                header("X-FTL-SID", SESSION)
                setBody(PASSWORD)
            }.status.value
        }
    }

    private fun signIn(connection: ConnectionEntity) = clients.clientFor(connection).signIn(connection)

    private fun assertAccepted(connection: ConnectionEntity, server: RecordingTlsServer) {
        assertThat(signIn(connection).getOrThrow()).isEqualTo(200)
        assertThat(server.received()).contains(PASSWORD)
    }

    private fun assertRefused(
        connection: ConnectionEntity,
        server: RecordingTlsServer,
        problem: CertificateProblem,
        client: HttpClient = clients.clientFor(connection)
    ) {
        val before = server.received()

        val failure = client.signIn(connection).exceptionOrNull()

        assertThat(failure?.toCertificateProblem()).isEqualTo(problem)
        assertThat(server.received()).isEqualTo(before)
    }

    private fun approved(certificate: HeldCertificate) = CertificateTrust.Approved(certificate.fingerprint)

    @Test
    fun `a certificate that Android confirms for the address is accepted`() {
        val server = server(TestCertificates.server(signedBy = TestCertificates.authority))

        assertAccepted(connection(server, CertificateTrust.Standard), server)
    }

    @Test
    fun `a certificate that signed itself gets nothing`() {
        val server = server(TestCertificates.server())

        assertRefused(connection(server, CertificateTrust.Standard), server, CertificateProblem.UntrustedIssuer)
        assertRefused(connection(server, CertificateTrust.UserAuthorities), server, CertificateProblem.UntrustedIssuer)
    }

    @Test
    fun `a confirmed certificate for another name gets nothing`() {
        val server = server(TestCertificates.server(name = "other.test", signedBy = TestCertificates.authority))

        assertRefused(connection(server, CertificateTrust.Standard), server, CertificateProblem.WrongName)
    }

    @Test
    fun `an expired or future certificate gets nothing, however it is trusted`() {
        mapOf(
            CertificateProblem.Expired to (-(30.days) to -(1.hours)),
            CertificateProblem.NotYetValid to (1.days to 30.days)
        ).forEach { (problem, validity) ->
            installed.clear()
            installed += ownAuthority.certificate
            val (from, until) = validity
            fun signedBy(authority: HeldCertificate?) =
                TestCertificates.server(signedBy = authority, validFrom = from, validUntil = until)
            val public = server(signedBy(TestCertificates.authority))
            val own = server(signedBy(ownAuthority))
            val selfSigned = signedBy(null)
            val approvedServer = server(selfSigned)

            assertRefused(connection(public, CertificateTrust.Standard), public, problem)
            assertRefused(connection(own, CertificateTrust.UserAuthorities), own, problem)
            assertRefused(connection(approvedServer, approved(selfSigned)), approvedServer, problem)
        }
    }

    @Test
    fun `an installed authority counts only for a connection that asks for it, and only while installed`() {
        val server = server(TestCertificates.server(signedBy = ownAuthority))
        server.closesAfterAnswer = true
        installed += ownAuthority.certificate
        val opted = connection(server, CertificateTrust.UserAuthorities)

        assertRefused(connection(server, CertificateTrust.Standard), server, CertificateProblem.UntrustedIssuer)
        assertAccepted(opted, server)

        installed.clear()
        assertRefused(opted, server, CertificateProblem.UntrustedIssuer)
    }

    @Test
    fun `an installed authority does not make another name right`() {
        val server = server(TestCertificates.server(name = "other.test", signedBy = ownAuthority))
        installed += ownAuthority.certificate

        assertRefused(connection(server, CertificateTrust.UserAuthorities), server, CertificateProblem.WrongName)
    }

    @Test
    fun `an approved certificate is accepted, also with another name in it`() {
        val certificate = TestCertificates.server(name = "pi.hole")
        val server = server(certificate)

        assertAccepted(connection(server, approved(certificate)), server)
    }

    @Test
    fun `an approval is for one certificate, also when Android would confirm the replacement`() {
        val certificate = TestCertificates.server()
        val server = server(certificate)
        server.closesAfterAnswer = true
        val connection = connection(server, approved(certificate))
        assertAccepted(connection, server)

        listOf(TestCertificates.server(), TestCertificates.server(signedBy = TestCertificates.authority))
            .forEach {
                server.replaceCertificate(it)
                assertRefused(connection, server, CertificateProblem.Changed)
            }
    }

    @Test
    fun `an approval does not carry over to another connection`() {
        val certificate = TestCertificates.server()
        val server = server(certificate)
        assertAccepted(connection(server, approved(certificate)), server)

        assertRefused(connection(server, CertificateTrust.Standard), server, CertificateProblem.UntrustedIssuer)
        assertRefused(
            connection(server, approved(TestCertificates.server())),
            server,
            CertificateProblem.Changed
        )
    }

    @Test
    fun `an open connection is not used once the approval is taken away`() {
        val certificate = TestCertificates.server()
        val server = server(certificate)
        val connection = connection(server, approved(certificate))
        val held = clients.clientFor(connection)
        assertAccepted(connection, server)
        val before = server.received()

        clients.forget(connection.id)

        assertThat(held.signIn(connection).isFailure).isTrue()
        assertThat(server.received()).isEqualTo(before)
    }

    /**
     * A closed client would end the request as cancelled, which stops whatever is polling without an error. It has to
     * fail like any request that could not be sent.
     */
    @Test
    fun `a request still holding a replaced client fails as a request, not as cancelled`() {
        val certificate = TestCertificates.server()
        val approvedServer = server(certificate)
        val own = server(TestCertificates.server(signedBy = ownAuthority))
        installed += ownAuthority.certificate
        val approved = connection(approvedServer, approved(certificate))
        val opted = connection(own, CertificateTrust.UserAuthorities)
        val forgotten = clients.clientFor(approved)
        val replaced = clients.clientFor(opted)

        clients.forget(approved.id)
        installed += TestCertificates.authority.certificate
        clients.clientFor(opted)

        listOf(forgotten to approved, replaced to opted).forEach { (client, connection) ->
            assertThat(client.read(connection).exceptionOrNull()).isInstanceOf(IOException::class.java)
        }
        assertThat(approvedServer.received()).isEmpty()
    }

    @Test
    fun `forgetting one connection leaves the others usable`() {
        val certificate = TestCertificates.server()
        val server = server(certificate)
        val trusted = server(TestCertificates.server(signedBy = TestCertificates.authority))
        val kept = connection(server, approved(certificate))
        val removed = connection(server, approved(certificate))
        assertAccepted(kept, server)
        assertAccepted(removed, server)
        assertAccepted(connection(trusted, CertificateTrust.Standard), trusted)

        clients.forget(removed.id)

        assertThat(signIn(kept).getOrThrow()).isEqualTo(200)
        assertThat(signIn(connection(trusted, CertificateTrust.Standard)).getOrThrow()).isEqualTo(200)
    }

    /** The trust manager is not asked again for an open connection or a resumed session. */
    @Test
    fun `a certificate that expires is not used any more, on an open connection or a resumed session`() {
        listOf(false, true).forEach { closes ->
            val certificate = TestCertificates.server(validUntil = SHORT_LIFE)
            val server = server(certificate)
            server.closesAfterAnswer = closes
            val connection = connection(server, approved(certificate))
            assertAccepted(connection, server)
            val before = server.received()

            certificate.awaitExpiry()

            assertThat(signIn(connection).exceptionOrNull()?.toCertificateProblem())
                .isEqualTo(CertificateProblem.Expired)
            assertThat(server.received()).isEqualTo(before)
        }
    }

    @Test
    fun `a redirect to another server takes nothing there`() {
        val certificate = TestCertificates.server(signedBy = TestCertificates.authority)
        val other = server(certificate)
        val server = server(certificate)
        server.redirectTo = "https://127.0.0.1:${other.port}/api/auth"

        assertThat(signIn(connection(server, CertificateTrust.Standard)).isFailure).isTrue()

        assertThat(other.received()).isEmpty()
    }

    /** OkHttp reads the last of two headers, Ktor the first. A "wss" address is one only Ktor understands. */
    @Test
    fun `a redirect that two libraries could read differently takes nothing to another server`() {
        val certificate = TestCertificates.server(signedBy = TestCertificates.authority)
        val other = server(certificate)
        listOf(
            "https://127.0.0.1:${other.port}/api/auth\r\nLocation: /api/auth",
            "wss://127.0.0.1:${other.port}/api/auth"
        ).forEach { location ->
            val server = server(certificate)
            server.redirectTo = location

            signIn(connection(server, CertificateTrust.Standard))

            assertThat(other.received()).isEmpty()
        }
    }

    private fun HttpClient.read(connection: ConnectionEntity): Result<Int> = runBlocking {
        runCatching {
            get("https://${connection.host}:${connection.port}/api/info") { header("X-FTL-SID", SESSION) }.status.value
        }
    }

    /** Neither an open connection nor a resumed session is checked by the trust manager again. */
    @Test
    fun `removing an installed authority stops an open connection and a resumed session`() {
        listOf(false, true).forEach { closes ->
            val server = server(TestCertificates.server(signedBy = ownAuthority))
            server.closesAfterAnswer = closes
            installed.clear()
            installed += ownAuthority.certificate
            val connection = connection(server, CertificateTrust.UserAuthorities)
            // A read, as polling does: only a change always gets a connection of its own.
            assertThat(clients.clientFor(connection).read(connection).getOrThrow()).isEqualTo(200)
            val before = server.received()

            installed.clear()
            val failure = clients.clientFor(connection).read(connection).exceptionOrNull()

            assertThat(failure?.toCertificateProblem()).isEqualTo(CertificateProblem.UntrustedIssuer)
            assertThat(server.received()).isEqualTo(before)
        }
    }

    @Test
    fun `a certificate that expires is not used on a connection that is still open`() {
        val certificate = TestCertificates.server(validUntil = SHORT_LIFE)
        val server = server(certificate)
        val connection = connection(server, approved(certificate))
        assertThat(clients.clientFor(connection).read(connection).getOrThrow()).isEqualTo(200)
        val before = server.received()

        certificate.awaitExpiry()

        val failure = clients.clientFor(connection).read(connection).exceptionOrNull()
        assertThat(failure?.toCertificateProblem()).isEqualTo(CertificateProblem.Expired)
        assertThat(server.received()).isEqualTo(before)
    }

    @Test
    fun `a certificate that changes while it is looked at is not reported as fine`() = runBlocking {
        val server = server(TestCertificates.server())
        server.replaceCertificateAfterNextConnection(TestCertificates.server(signedBy = TestCertificates.authority))

        val inspection = inspector.inspect("127.0.0.1", server.port)

        assertThat(inspection.isFailure).isTrue()
    }

    @Test
    fun `looking at a certificate sends nothing, and says what is wrong with it`() = runBlocking {
        val cases = mapOf(
            TestCertificates.server(signedBy = TestCertificates.authority) to null,
            TestCertificates.server() to CertificateProblem.UntrustedIssuer,
            TestCertificates.server(name = "other.test", signedBy = TestCertificates.authority) to
                CertificateProblem.WrongName,
            TestCertificates.server(validFrom = -(30.days), validUntil = -(1.hours)) to CertificateProblem.Expired,
            TestCertificates.server(validFrom = 1.days) to CertificateProblem.NotYetValid
        )

        cases.forEach { (certificate, problem) ->
            val server = server(certificate)

            val inspection = inspector.inspect("127.0.0.1", server.port).getOrThrow()

            assertThat(inspection.problem).isEqualTo(problem)
            assertThat(inspection.certificate.fingerprint).isEqualTo(certificate.fingerprint)
            assertThat(server.received()).isEmpty()
        }
    }

    @Test
    fun `a server that cannot be reached is not a certificate problem`() = runBlocking {
        val server = server(TestCertificates.server())
        val port = server.port
        server.close()

        val failure = inspector.inspect("127.0.0.1", port).exceptionOrNull()

        assertThat(failure).isNotNull()
        assertThat(failure?.toCertificateProblem()).isNull()
    }

    /** For a request that already holds a client when its approval is taken away. */
    @Test
    fun `the check before each request refuses before anything is sent`() {
        val certificate = TestCertificates.server(signedBy = TestCertificates.authority)
        val server = server(certificate)
        val refusing = NetworkModule.buildHttpClient(
            okHttpClient.newBuilder().addNetworkInterceptor(CertificateCheckInterceptor { false }).build()
        )

        assertThat(refusing.signIn(connection(server, CertificateTrust.Standard)).isFailure).isTrue()

        assertThat(server.received()).isEmpty()
    }

    @Test
    fun `a connection over HTTP uses the ordinary client, whatever it says about certificates`() {
        val server = server(TestCertificates.server())
        val secure = connection(server, CertificateTrust.UserAuthorities)

        assertThat(clients.clientFor(secure.copy(protocol = URLProtocol.HTTP)))
            .isSameInstanceAs(clients.clientFor(secure.copy(certificateTrust = CertificateTrust.Standard)))
    }

    /** Without the second look nothing is known, so it must not say that Android accepts the certificate. */
    @Test
    fun `a server that goes away while it is looked at is not reported as fine`() = runBlocking {
        val server = server(TestCertificates.server(signedBy = TestCertificates.authority))
        server.stopsListeningAfterHandshake = true

        val inspection = inspector.inspect("127.0.0.1", server.port)

        assertThat(inspection.isFailure).isTrue()
    }

    /** Certificates are checked against the real clock, so this is a wait that virtual time cannot replace. */
    private fun HeldCertificate.awaitExpiry() {
        val untilExpiredMillis = certificate.notAfter.time - System.currentTimeMillis()
        Thread.sleep(untilExpiredMillis.coerceAtLeast(0) + EXPIRY_MARGIN_MILLIS)
    }

    private companion object {
        /** Long enough for the requests that come before the expiry, also on a busy machine. */
        val SHORT_LIFE = 15.seconds
        const val EXPIRY_MARGIN_MILLIS = 1_000L
    }
}
