package eu.wedgess.piholecontrol.data.network

import TestDispatcherProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.AuthApiServiceImpl
import eu.wedgess.piholecontrol.data.network.tls.PiHoleHttpClients
import eu.wedgess.piholecontrol.data.network.tls.TlsInspector
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CertificateReviewRequired
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.Unreachable
import eu.wedgess.piholecontrol.fakes.InMemoryDatabase
import eu.wedgess.piholecontrol.fakes.RecordingTlsServer
import eu.wedgess.piholecontrol.fakes.TestCertificates
import io.ktor.http.URLProtocol
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** A connection of the published version that had "Trust All Certificates" on, against real TLS servers. */
@RunWith(AndroidJUnit4::class)
class LegacyTrustAllReviewTest {

    private val dispatchers = TestDispatcherProvider()
    private val inMemoryDatabase = InMemoryDatabase()
    private val dao = inMemoryDatabase.connectionDao(dispatchers)
    private val okHttpClient = TestCertificates.clientWhosePlatformTrusts(TestCertificates.authority)
    private val clients = PiHoleHttpClients(okHttpClient, { emptyList() }, NetworkModule::buildHttpClient)
    private val servers = mutableListOf<RecordingTlsServer>()

    @After
    fun tearDown() {
        servers.forEach { it.close() }
        inMemoryDatabase.driver.close()
    }

    /** As after a restart of the app: nothing is remembered but what is stored. */
    private fun sessions() = ConnectionSessions(
        dao,
        AuthApiServiceImpl(clients),
        TlsInspector(okHttpClient, dispatchers),
        dispatchers
    )

    private fun legacyConnection(server: RecordingTlsServer): ConnectionEntity {
        val connection = ConnectionEntity.default.copy(
            id = UUID.randomUUID(),
            protocol = URLProtocol.HTTPS,
            host = "127.0.0.1",
            port = server.port,
            password = "synthetic-password",
            needsCertificateReview = true
        )
        dao.insert(connection, sessionId = "synthetic-session")
        return dao.fetchById(connection.id)
    }

    private fun server(isConfirmed: Boolean): RecordingTlsServer {
        val authority = TestCertificates.authority.takeIf { isConfirmed }
        return RecordingTlsServer(TestCertificates.server(signedBy = authority)).also(servers::add)
    }

    private fun session(connection: ConnectionEntity) =
        runBlocking { runCatching { sessions().currentSessionId(connection) } }

    private fun isUnderReview(connection: ConnectionEntity) = dao.fetchById(connection.id).needsCertificateReview

    @Test
    fun `a certificate that passes the normal check makes the connection a normal one, with nothing sent`() {
        val server = server(isConfirmed = true)
        val connection = legacyConnection(server)

        assertThat(session(connection).getOrThrow()).isEqualTo("synthetic-session")

        assertThat(isUnderReview(connection)).isFalse()
        assertThat(server.received()).isEmpty()
    }

    @Test
    fun `any other certificate gets nothing, also after a restart`() {
        val server = server(isConfirmed = false)
        val connection = legacyConnection(server)

        repeat(2) {
            assertThat(session(connection).exceptionOrNull()).isInstanceOf(CertificateReviewRequired::class.java)
            assertThat(isUnderReview(connection)).isTrue()
        }

        assertThat(server.received()).isEmpty()
    }

    @Test
    fun `a server that does not answer leaves the check for later`() {
        val server = server(isConfirmed = true)
        val connection = legacyConnection(server)
        server.close()

        assertThat(session(connection).exceptionOrNull()).isInstanceOf(Unreachable::class.java)

        assertThat(isUnderReview(connection)).isTrue()
    }

    /** A screen can still hold the connection as it was read before the check. */
    @Test
    fun `a connection is checked once, also for who read it before`() {
        val server = server(isConfirmed = true)
        val connection = legacyConnection(server)
        session(connection).getOrThrow()
        server.close()

        assertThat(session(connection).getOrThrow()).isEqualTo("synthetic-session")
    }
}
