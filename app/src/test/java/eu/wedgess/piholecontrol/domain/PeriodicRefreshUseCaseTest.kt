package eu.wedgess.piholecontrol.domain

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.model.RefreshMode
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.ObserveNetworkConnectivityUseCase
import io.mockk.MockKAnnotations
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.util.UUID

@ExperimentalCoroutinesApi
class PeriodicRefreshUseCaseTest {

    @RelaxedMockK
    private lateinit var observeActiveUser: ObserveActiveUserUseCase

    @RelaxedMockK
    private lateinit var observeNetworkConnectivityUseCase: ObserveNetworkConnectivityUseCase

    @RelaxedMockK
    private lateinit var settingsRepository: SettingsRepository

    @RelaxedMockK
    private lateinit var authRepository: AuthRepository

    private lateinit var target: PeriodicRefreshUseCase

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        target = PeriodicRefreshUseCase(
            observeActiveUser,
            observeNetworkConnectivityUseCase,
            settingsRepository,
            authRepository
        )
    }

    @Test
    fun `invoke - automatic mode fetch success`() = runTest {
        var fetchDataCallCount = 0
        val activeConnection = ConnectionEntity.default
        val expectedData = "Fetched Data"
        val fetchData: suspend (ConnectionEntity) -> Result<String> = {
            fetchDataCallCount++
            Result.success(expectedData)
        }
        val refreshInterval = 1000L
        every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(refreshInterval)

        target(fetchData).test {
            repeat(3) {
                assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
                advanceTimeBy(refreshInterval)
            }
            cancelAndConsumeRemainingEvents()
        }

        assertThat(fetchDataCallCount).isEqualTo(3)
    }

    @Test
    fun `invoke - automatic mode fetch failure transitions to manual mode`() = runTest {
        var fetchDataCallCount = 0
        val activeConnection = ConnectionEntity.default
        val fetchData: suspend (ConnectionEntity) -> Result<String> = {
            fetchDataCallCount++
            Result.failure(Exception("Fetch failed"))
        }
        val refreshInterval = 1000L

        every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(refreshInterval)

        target(fetchData).test {
            val firstResult = requireNotNull(awaitItem())
            assertThat(firstResult.isFailure).isTrue()
            cancelAndConsumeRemainingEvents()
        }

        assertThat(fetchDataCallCount).isEqualTo(1)
    }

    @Test
    fun `invoke - manual mode fetch success transitions to automatic mode`() = runTest {
        var fetchDataCallCount = 0
        val activeConnection = ConnectionEntity.default
        val expectedData = "Fetched Data"
        val fetchData: suspend (ConnectionEntity) -> Result<String> = {
            fetchDataCallCount++
            Result.success(expectedData)
        }
        val refreshInterval = 1000L
        every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(refreshInterval)

        target(fetchData).test {
            // First emission: Automatic mode fetch success
            assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
            // Trigger manual refresh (manual mode fetch also success)
            target.triggerRefresh()
            assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
            cancelAndConsumeRemainingEvents()
        }

        assertThat(fetchDataCallCount).isEqualTo(2)
    }

    @Test
    fun `invoke - manual mode fetch failure remains in manual mode`() = runTest {
        var fetchDataCallCount = 0
        val activeConnection = ConnectionEntity.default
        val fetchData: suspend (ConnectionEntity) -> Result<String> = {
            fetchDataCallCount++
            // All calls fail
            Result.failure(Exception("Fetch failed"))
        }
        val refreshInterval = 1000L

        every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(refreshInterval)

        target(fetchData).test {
            // First emission: Automatic mode fetch fails
            val firstResult = requireNotNull(awaitItem())
            assertThat(firstResult.isFailure).isTrue()

            // Trigger manual refresh (manual mode fetch also fails)
            target.triggerRefresh()
            val secondResult = requireNotNull(awaitItem())
            assertThat(secondResult.isFailure).isTrue()
            // Trigger manual refresh again (still fails)
            target.triggerRefresh()
            val thirdResult = requireNotNull(awaitItem())
            assertThat(thirdResult.isFailure).isTrue()

            cancelAndConsumeRemainingEvents()
        }

        assertThat(fetchDataCallCount).isEqualTo(3)
    }

    @Test
    fun `invoke - manual refresh mode with null active pihole`() = runTest {
        val fetchData: suspend (ConnectionEntity) -> Result<String> = mockk(relaxed = true)
        val refreshInterval = 1000L
        every { observeActiveUser() } returns flowOf(Result.failure(Exception("No active connection")))
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(refreshInterval)

        target(fetchData).test {
            expectNoEvents()
        }

        coVerify(exactly = 0) { fetchData(any()) }
    }

    @Test
    fun `invoke - network unavailable transitions to none mode and emits last result`() = runTest {
        val activeConnection = ConnectionEntity.default
        val expectedData = "Fetched Data"
        val fetchData: suspend (ConnectionEntity) -> Result<String> =
            { Result.success(expectedData) }
        val refreshInterval = 1000L
        every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
        every { observeNetworkConnectivityUseCase() } returns flowOf(
            NetworkConnectionState.Available,
            NetworkConnectionState.Unavailable
        )
        every { settingsRepository.getRefreshInterval() } returns flowOf(refreshInterval)

        target(fetchData).test {
            assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
            assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
            cancelAndConsumeRemainingEvents()
        }
        // Verify that the mode is changed to RefreshMode.None
        val currentMode = target.javaClass.getDeclaredField("currentRefreshMode")
        currentMode.isAccessible = true
        assertThat(currentMode.get(target)).isEqualTo(RefreshMode.None)
    }

    @Test
    fun `invoke - network unavailable transitions to none mode and emits failure when no last result`() =
        runTest {
            val activeConnection = ConnectionEntity.default
            val fetchData: suspend (ConnectionEntity) -> Result<String> =
                { Result.failure(Exception("No data")) }
            every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Unavailable)
            every { settingsRepository.getRefreshInterval() } returns flowOf(1000L)

            target(fetchData).test {
                val result = requireNotNull(awaitItem())
                assertThat(result.isFailure).isTrue()
                assertThat(result.exceptionOrNull()?.message)
                    .isEqualTo("Failed to connect to ${activeConnection.host}")
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `invoke - network recovers transitions to automatic mode and resumes refresh`() = runTest {
        var fetchDataCallCount = 0
        val activeConnection = ConnectionEntity.default
        val expectedData = "Fetched Data"
        val fetchData: suspend (ConnectionEntity) -> Result<String> = {
            fetchDataCallCount++
            Result.success(expectedData)
        }
        val refreshInterval = 1000L
        every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
        every { observeNetworkConnectivityUseCase() } returns flowOf(
            NetworkConnectionState.Available,
            NetworkConnectionState.Unavailable,
            NetworkConnectionState.Available
        )
        every { settingsRepository.getRefreshInterval() } returns flowOf(refreshInterval)

        target(fetchData).test {
            assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
            assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
            assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
            cancelAndConsumeRemainingEvents()
        }

        assertThat(fetchDataCallCount).isEqualTo(2)
    }

    @Test
    fun `triggerRefresh - forces manual refresh`() = runTest {
        var fetchDataCallCount = 0
        val activeConnection = ConnectionEntity.default
        val expectedData = "Fetched Data"
        val fetchData: suspend (ConnectionEntity) -> Result<String> = {
            fetchDataCallCount++
            Result.success(expectedData)
        }
        val refreshInterval = 1000L
        every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(refreshInterval)

        target(fetchData).test {
            assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
            target.triggerRefresh()
            assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
            cancelAndConsumeRemainingEvents()
        }

        assertThat(fetchDataCallCount).isEqualTo(2)
    }

    @Test
    fun `setRefreshModeBasedOnNetworkStatus - available network transitions to automatic mode`() =
        runTest {
            val activeConnection = ConnectionEntity.default
            val expectedData = "Data"
            val fetchData: suspend (ConnectionEntity) -> Result<String> =
                { Result.success(expectedData) }
            val refreshInterval = 1000L
            every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
            every { observeNetworkConnectivityUseCase() } returns flowOf(
                NetworkConnectionState.Unavailable,
                NetworkConnectionState.Available
            )
            every { settingsRepository.getRefreshInterval() } returns flowOf(refreshInterval)

            target(fetchData).test {
                assertThat(requireNotNull(awaitItem()).isFailure).isTrue()
                assertThat(awaitItem()).isEqualTo(Result.success(expectedData))
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `only a refresh the user asked for allows a refused sign-in again`() = runTest {
        val activeConnection = ConnectionEntity.default
        every { observeActiveUser() } returns flowOf(Result.success(activeConnection))
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(1000L)

        target { Result.success("data") }.test {
            repeat(3) { awaitItem() }
            coVerify(exactly = 0) { authRepository.allowSignInAgain(any()) }

            target.triggerRefresh()
            repeat(3) { awaitItem() }

            coVerify(exactly = 1) { authRepository.allowSignInAgain(activeConnection.id) }
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `a slow answer from the previous Pi-hole is dropped after switching`() = runTest {
        val slowConnection = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val nextConnection = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val active = MutableStateFlow(Result.success(slowConnection))
        val slowAnswer = CompletableDeferred<Unit>()
        every { observeActiveUser() } returns active
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(1000L)

        target { connection ->
            if (connection == slowConnection) slowAnswer.await()
            Result.success(connection.id)
        }.test {
            active.value = Result.success(nextConnection)
            assertThat(awaitItem()).isNull()
            assertThat(requireNotNull(awaitItem()).getOrNull()).isEqualTo(nextConnection.id)
            slowAnswer.complete(Unit)
            assertThat(requireNotNull(awaitItem()).getOrNull()).isEqualTo(nextConnection.id)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `without a network the last data of another Pi-hole is not shown`() = runTest {
        val previousConnection = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val nextConnection = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val active = MutableStateFlow(Result.success(previousConnection))
        val network = MutableStateFlow<NetworkConnectionState>(NetworkConnectionState.Available)
        every { observeActiveUser() } returns active
        every { observeNetworkConnectivityUseCase() } returns network
        every { settingsRepository.getRefreshInterval() } returns flowOf(1000L)

        target { Result.success(it.id) }.test {
            assertThat(requireNotNull(awaitItem()).getOrNull()).isEqualTo(previousConnection.id)
            network.value = NetworkConnectionState.Unavailable
            assertThat(requireNotNull(awaitItem()).getOrNull()).isEqualTo(previousConnection.id)
            active.value = Result.success(nextConnection)
            assertThat(awaitItem()).isNull()
            assertThat(requireNotNull(awaitItem()).isFailure).isTrue()
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `a refresh of the same Pi-hole keeps its data on the screen`() = runTest {
        val connection = ConnectionEntity.default
        val active = MutableStateFlow(Result.success(connection))
        every { observeActiveUser() } returns active
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(1000L)

        target { Result.success(it.name) }.test {
            assertThat(awaitItem()).isEqualTo(Result.success(connection.name))
            target.triggerRefresh()
            assertThat(awaitItem()).isEqualTo(Result.success(connection.name))
            active.value = Result.success(connection.copy(name = "Renamed"))
            assertThat(awaitItem()).isEqualTo(Result.success("Renamed"))
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `data from before the address changed is taken away, also without a network`() = runTest {
        val connection = ConnectionEntity.default
        val active = MutableStateFlow(Result.success(connection))
        val network = MutableStateFlow<NetworkConnectionState>(NetworkConnectionState.Available)
        every { observeActiveUser() } returns active
        every { observeNetworkConnectivityUseCase() } returns network
        every { settingsRepository.getRefreshInterval() } returns flowOf(1000L)

        target { Result.success(it.host) }.test {
            assertThat(awaitItem()).isEqualTo(Result.success(connection.host))
            network.value = NetworkConnectionState.Unavailable
            assertThat(awaitItem()).isEqualTo(Result.success(connection.host))
            active.value = Result.success(connection.copy(host = "other.host"))
            assertThat(awaitItem()).isNull()
            assertThat(requireNotNull(awaitItem()).isFailure).isTrue()
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `quickly going to another Pi-hole and back shows only current answers`() = runTest {
        val first = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val second = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val active = MutableStateFlow(Result.success(first))
        val answers = mutableListOf<CompletableDeferred<String>>()
        every { observeActiveUser() } returns active
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(1000L)

        target { Result.success(CompletableDeferred<String>().also(answers::add).await()) }.test {
            runCurrent()
            active.value = Result.success(second)
            assertThat(awaitItem()).isNull()
            runCurrent()
            active.value = Result.success(first)
            assertThat(awaitItem()).isNull()
            runCurrent()

            listOf("first, old", "second", "first").forEachIndexed { index, text -> answers[index].complete(text) }

            assertThat(awaitItem()).isEqualTo(Result.success("first"))
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `a switch while nobody looked is noticed when the screen comes back`() = runTest {
        val first = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val second = ConnectionEntity.default.copy(id = UUID.randomUUID())
        val active = MutableStateFlow(Result.success(first))
        every { observeActiveUser() } returns active
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        every { settingsRepository.getRefreshInterval() } returns flowOf(1000L)
        val answers = target { Result.success(it.id) }

        answers.test {
            assertThat(awaitItem()).isEqualTo(Result.success(first.id))
            cancelAndConsumeRemainingEvents()
        }
        active.value = Result.success(second)

        answers.test {
            assertThat(awaitItem()).isNull()
            assertThat(awaitItem()).isEqualTo(Result.success(second.id))
            cancelAndConsumeRemainingEvents()
        }
    }
}
