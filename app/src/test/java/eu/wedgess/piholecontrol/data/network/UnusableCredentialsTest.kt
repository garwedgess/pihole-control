package eu.wedgess.piholecontrol.data.network

import TestDispatcherProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.AuthApiServiceImpl
import eu.wedgess.piholecontrol.data.api.StatusApiServiceImpl
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.CredentialProblem
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ConnectionChanged
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CredentialsUnavailable
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.InMemoryDatabase
import eu.wedgess.piholecontrol.fakes.SingleClient
import eu.wedgess.piholecontrol.fakes.testTlsInspector
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** PHC-016. What the app does with a saved connection whose password it cannot read. */
@RunWith(AndroidJUnit4::class)
class UnusableCredentialsTest {

    private val piHole = FakePiHole("home")
    private val connection = piHole.connection()
    private val inMemoryDatabase = InMemoryDatabase()
    private val dao = inMemoryDatabase.connectionDao(TestDispatcherProvider())
    private val httpClient = NetworkModule.buildHttpClient(NetworkModule.provideOkHttpClient())
    private val sessions =
        ConnectionSessions(
            dao,
            AuthApiServiceImpl(SingleClient(httpClient)),
            testTlsInspector(),
            TestDispatcherProvider()
        )
    private val statusApi = StatusApiServiceImpl(PiHoleRequestExecutor(SingleClient(httpClient), sessions))

    @Before
    fun setUp() = dao.insert(connection, sessionId = "expired").let { }

    @After
    fun tearDown() {
        httpClient.close()
        piHole.close()
        inMemoryDatabase.driver.close()
    }

    @Test
    fun `nothing is sent for a connection whose password was lost with its key`() = runBlocking {
        inMemoryDatabase.keys.key = null
        val lost = dao.fetchById(connection.id)

        val status = statusApi.fetchStatus(lost)

        val failure = status.exceptionOrNull() as CredentialsUnavailable
        assertThat(failure.problem).isEqualTo(CredentialProblem.Unreadable)
        assertThat(piHole.requestCount).isEqualTo(0)
    }

    @Test
    fun `nothing is sent while the key store does not work`() = runBlocking {
        inMemoryDatabase.keys.isBroken = true
        val unreadable = dao.fetchById(connection.id)

        val status = statusApi.fetchStatus(unreadable)

        val failure = status.exceptionOrNull() as CredentialsUnavailable
        assertThat(failure.problem).isEqualTo(CredentialProblem.TemporarilyUnavailable)
        assertThat(piHole.requestCount).isEqualTo(0)
    }

    @Test
    fun `once the key store works again the connection is read anew and used`() = runBlocking {
        inMemoryDatabase.keys.isBroken = true
        val unreadable = dao.fetchById(connection.id)
        inMemoryDatabase.keys.isBroken = false

        // Whoever asked had the connection without its password, and starts over.
        assertThat(statusApi.fetchStatus(unreadable).exceptionOrNull()).isInstanceOf(ConnectionChanged::class.java)
        assertThat(piHole.requestCount).isEqualTo(0)

        assertThat(statusApi.fetchStatus(dao.fetchById(connection.id)).isSuccess).isTrue()
        assertThat(piHole.signIns.get()).isEqualTo(1)
    }
}
