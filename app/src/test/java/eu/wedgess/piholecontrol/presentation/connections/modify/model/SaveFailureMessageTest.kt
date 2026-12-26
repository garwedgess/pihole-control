package eu.wedgess.piholecontrol.presentation.connections.modify.model

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import eu.wedgess.piholecontrol.domain.usecases.connections.SaveConnectionUseCase
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException

/** A Pi-hole that passed the test and a phone that then fails to save are two different things. */
class SaveFailureMessageTest {

    private val candidate = ConnectionEntity.default.copy(host = "new.test")
    private val original = ConnectionEntity.default.copy(host = "old.test")
    private val connections = mockk<ConnectionRepository>()
    private val authentication = mockk<AuthRepository>(relaxed = true) {
        coEvery { signInToCandidate(any(), any()) } coAnswers {
            secondArg<suspend (String) -> Result<Unit>>().invoke("session")
        }
    }
    private val save = SaveConnectionUseCase(connections, authentication)

    @Test
    fun `a new connection that cannot be written is not reported as a failed test`() = runTest {
        coEvery { connections.insert(any(), any()) } returns Result.failure(IOException("disk full"))

        assertNotSaved(save(original = null, candidate = candidate) {})
    }

    @Test
    fun `neither is an edit`() = runTest {
        coEvery { connections.replace(any(), any(), any()) } returns Result.failure(IOException("disk full"))

        assertNotSaved(save(original, candidate) {})
    }

    @Test
    fun `nor a new name, which is not tested at all`() = runTest {
        coEvery { connections.rename(any(), any()) } returns Result.failure(IOException("disk full"))

        assertNotSaved(save(original, original.copy(name = "Renamed")) {})
    }

    private fun assertNotSaved(result: Result<Unit>) =
        assertThat(result.exceptionOrNull()?.toConnectionFailureMessage())
            .isEqualTo(R.string.connection_failure_not_saved)
}
