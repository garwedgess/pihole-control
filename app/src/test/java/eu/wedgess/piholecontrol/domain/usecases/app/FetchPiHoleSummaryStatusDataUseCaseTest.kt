package eu.wedgess.piholecontrol.domain.usecases.app

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionStatus
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.fakes.TestPolling
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FetchPiHoleSummaryStatusDataUseCaseTest {

    private val connection = ConnectionEntity.default
    private val repository = mockk<StatusRepository>()

    @Test
    fun `invoke - emits the status when repository returns it`() = runTest {
        coEvery { repository.fetchStatus(connection) } returns Result.success(StatusEntity.ENABLED)
        val target = FetchStatusUseCase(repository, TestPolling(testScheduler).loop())

        assertThat(target().first { it != null }).isEqualTo(ConnectionStatus(connection.id, StatusEntity.ENABLED))
    }

    @Test
    fun `invoke - emits null when repository returns failure`() = runTest {
        coEvery { repository.fetchStatus(connection) } returns Result.failure(Exception())
        val target = FetchStatusUseCase(repository, TestPolling(testScheduler).loop())

        assertThat(target().take(2).toList()).containsExactly(null, null)
    }
}
