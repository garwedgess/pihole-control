package eu.wedgess.piholecontrol.domain.usecases.connections

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import eu.wedgess.piholecontrol.fakes.FakeConnectionRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class UnreadableConnectionsUseCaseTest {

    @Test
    fun `counts the damaged connections and removes them`() = runTest {
        val repository = FakeConnectionRepository(ConnectionEntity.default).apply { unreadable.value = 2 }
        val useCase = UnreadableConnectionsUseCase(repository)

        assertThat(useCase.count().first()).isEqualTo(2)
        assertThat(useCase.remove().isSuccess).isTrue()
        assertThat(useCase.count().first()).isEqualTo(0)
    }

    /** The list of connections says that the database cannot be read; this must not add to it. */
    @Test
    fun `counts none when they cannot be counted`() = runTest {
        val repository = mockk<ConnectionRepository> {
            every { countUnreadable() } returns flowOf(Result.failure(IllegalStateException()))
        }

        assertThat(UnreadableConnectionsUseCase(repository).count().first()).isEqualTo(0)
    }
}
