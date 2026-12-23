package eu.wedgess.piholecontrol.domain.usecases.app

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import java.util.UUID

class FetchBlockingTargetsUseCaseTest {

    private val settingsRepository = mockk<SettingsRepository>()
    private val fetchAllConnections = mockk<FetchAllConnectionsUseCase>()
    private val fetchBlockingTargets = FetchBlockingTargetsUseCase(settingsRepository, fetchAllConnections)
    private val selected = ConnectionEntity.default.copy(id = UUID.randomUUID())
    private val other = ConnectionEntity.default.copy(id = UUID.randomUUID())
    private val beingDeleted = ConnectionEntity.default.copy(id = UUID.randomUUID(), isDeleted = true)

    @Test
    fun `only the selected Pi-hole by default`() = runTest {
        every { settingsRepository.changeStatusOnAllConnection() } returns flowOf(false)

        assertThat(fetchBlockingTargets(selected).getOrThrow()).containsExactly(selected)
    }

    @Test
    fun `all Pi-holes when the setting asks for it, except those being deleted`() = runTest {
        every { settingsRepository.changeStatusOnAllConnection() } returns flowOf(true)
        every { fetchAllConnections() } returns flowOf(Result.success(listOf(selected, other, beingDeleted)))

        assertThat(fetchBlockingTargets(selected).getOrThrow()).containsExactly(selected, other)
    }

    @Test
    fun `a failure, and not a part of them, when the list cannot be read`() = runTest {
        every { settingsRepository.changeStatusOnAllConnection() } returns flowOf(true)
        every { fetchAllConnections() } returns flowOf(Result.failure(Exception()))

        assertThat(fetchBlockingTargets(selected).isFailure).isTrue()
    }

    @Test
    fun `nothing when no Pi-hole is configured`() = runTest {
        every { settingsRepository.changeStatusOnAllConnection() } returns flowOf(true)
        every { fetchAllConnections() } returns flowOf(Result.success(emptyList()))

        assertThat(fetchBlockingTargets(selected).getOrThrow()).isEmpty()
    }

    @Test
    fun `a failure when the setting cannot be read`() = runTest {
        every { settingsRepository.changeStatusOnAllConnection() } returns flow { throw IOException() }

        assertThat(fetchBlockingTargets(selected).isFailure).isTrue()
    }
}
