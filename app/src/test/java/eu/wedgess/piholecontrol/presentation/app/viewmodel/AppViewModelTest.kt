package eu.wedgess.piholecontrol.presentation.app.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.MainDispatcherRule
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.usecases.app.ChangeBlockingUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchAppInfoUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchBlockingTargetsUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.ObserveNetworkConnectivityUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.SetConnectionAsActiveUseCase
import eu.wedgess.piholecontrol.fakes.refreshed
import eu.wedgess.piholecontrol.presentation.app.AppContract
import eu.wedgess.piholecontrol.presentation.app.model.AppBarState
import eu.wedgess.piholecontrol.presentation.app.model.AppDialogType
import eu.wedgess.piholecontrol.presentation.app.model.PiHoleAppInfo
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@ExperimentalCoroutinesApi
class AppViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @RelaxedMockK
    private lateinit var fetchAppInfoUseCase: FetchAppInfoUseCase

    @RelaxedMockK
    private lateinit var fetchBlockingTargetsUseCase: FetchBlockingTargetsUseCase

    @RelaxedMockK
    private lateinit var changeBlockingUseCase: ChangeBlockingUseCase

    @RelaxedMockK
    private lateinit var setConnectionAsActiveUseCase: SetConnectionAsActiveUseCase

    @RelaxedMockK
    private lateinit var observeNetworkConnectivityUseCase: ObserveNetworkConnectivityUseCase

    private lateinit var viewModel: AppViewModel

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        coEvery { fetchBlockingTargetsUseCase(any()) } returns Result.success(listOf(ConnectionEntity.default))
    }

    @Test
    fun `WHEN viewmodel is initialized THEN uiState should emit initial state`() = runTest {
        // Given
        coEvery { fetchAppInfoUseCase() } returns flowOf(
            PiHoleAppInfo.initial()
        )
        every { observeNetworkConnectivityUseCase() } returns flowOf(
            NetworkConnectionState.Available
        )

        // When
        viewModel = AppViewModel(
            fetchAppInfoUseCase,
            fetchBlockingTargetsUseCase,
            changeBlockingUseCase,
            setConnectionAsActiveUseCase,
            observeNetworkConnectivityUseCase
        )
        advanceUntilIdle()

        // Then
        viewModel.uiState.test {
            val result = awaitItem()
            val expected = AppContract.UiState.initial().copy(
                appBarState = AppBarState.Normal(
                    currentConnection = ConnectionEntity.default,
                    connections = emptyList(),
                    blocking = Refreshed()
                )
            )
            assertThat(result).isEqualTo(expected)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `GIVEN usecase returns success WHEN viewmodel is initialized THEN uiState should emit updated state`() =
        runTest {
            // Given
            val appInfo = PiHoleAppInfo(
                blocking = refreshed(BlockingStatus(StatusEntity.ENABLED)),
                currentConnection = ConnectionEntity.default,
                connections = listOf(ConnectionEntity.default)
            )
            coEvery { fetchAppInfoUseCase() } returns flowOf(appInfo)
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)

            // When
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // Then
            viewModel.uiState.test {
                // Await the updated state
                with(awaitItem()) {
                    assertThat(this.appInfo).isEqualTo(appInfo)
                    assertThat(appBarState.blocking).isEqualTo(appInfo.blocking)
                    assertThat(appBarState.currentConnection).isEqualTo(appInfo.currentConnection)
                    assertThat(appBarState.connections).isEqualTo(appInfo.connections)
                }
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN DismissDialog event is received THEN uiState should update dialogType to None`() =
        runTest {
            // Given
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // Track emitted states
            val emittedStates = mutableListOf<AppContract.UiState>()
            val job = backgroundScope.launch {
                viewModel.uiState.collect { emittedStates.add(it) }
            }

            // When
            viewModel.onEvent(AppContract.Event.ShowEnabledStatusDialog)
            runCurrent()
            viewModel.onEvent(AppContract.Event.DismissDialog)
            runCurrent()
            job.cancel()

            assertThat(emittedStates[0].dialogType).isInstanceOf(AppDialogType.EnableAdBlocking::class.java)
            assertThat(emittedStates[1].dialogType).isEqualTo(AppDialogType.None)
        }

    @Test
    fun `WHEN OnConnectionSelected event is received THEN setConnectionAsActiveUseCase should be called`() =
        runTest {
            // Given
            val connection = ConnectionEntity.default
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            coEvery { setConnectionAsActiveUseCase(connection.id) } returns Result.success(Unit)
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // When
            viewModel.onEvent(AppContract.Event.OnConnectionSelected(connection))
            advanceUntilIdle()

            // Then
            coVerify { setConnectionAsActiveUseCase(connection.id) }
        }

    @Test
    fun `WHEN UpdateAppBarState event is received THEN uiState should update appBarState`() =
        runTest {
            // Given
            val blocking = refreshed(BlockingStatus(StatusEntity.ENABLED))
            coEvery { fetchAppInfoUseCase() } returns flowOf(
                PiHoleAppInfo(
                    currentConnection = ConnectionEntity.default,
                    connections = listOf(ConnectionEntity.default),
                    blocking = blocking
                )
            )
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )
            val newAppBarState = AppBarState.Normal(
                blocking = blocking,
                currentConnection = ConnectionEntity.default,
                connections = listOf(ConnectionEntity.default)
            )

            // When
            viewModel.onEvent(AppContract.Event.UpdateAppBarState(newAppBarState))

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.appBarState).isEqualTo(newAppBarState)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns failure WHEN OnConnectionSelected event is received THEN error should be logged`() =
        runTest {
            // Given
            val connection = ConnectionEntity.default
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            coEvery { setConnectionAsActiveUseCase(connection.id) } returns Result.failure(
                Exception("Test")
            )
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // When
            viewModel.onEvent(AppContract.Event.OnConnectionSelected(connection))
            advanceUntilIdle()

            // Then
            coVerify { setConnectionAsActiveUseCase(connection.id) }
        }

    @Test
    fun `WHEN ShowEnabledStatusDialog event is received THEN uiState should update dialogType to EnableAdBlocking`() =
        runTest {
            // Given
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // When
            viewModel.onEvent(AppContract.Event.ShowEnabledStatusDialog)

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.dialogType).isInstanceOf(AppDialogType.EnableAdBlocking::class.java)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN ShowDisabledStatusDialog event is received THEN uiState should update dialogType to DisableAdBlocking`() =
        runTest {
            // Given
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // When
            viewModel.onEvent(AppContract.Event.ShowDisabledStatusDialog)

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.dialogType).isInstanceOf(AppDialogType.DisableAdBlocking::class.java)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN network is available WHEN observing network status THEN uiState updates networkConnectionState`() =
        runTest {
            // Given
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.networkConnectionState.networkConnectionState)
                    .isEqualTo(NetworkConnectionState.Available)
                assertThat(result.networkConnectionState.isVisible).isFalse()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN network is unavailable WHEN observing network status THEN uiState updates networkConnectionState`() =
        runTest {
            // Given
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Unavailable)
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.networkConnectionState.networkConnectionState)
                    .isEqualTo(NetworkConnectionState.Unavailable)
                assertThat(result.networkConnectionState.isVisible).isTrue()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN network is available WHEN listening to connections THEN network status changes to Available`() =
        runTest {
            // Given
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            val networkStateFlow = flowOf(NetworkConnectionState.Available)
            every { observeNetworkConnectivityUseCase() } returns networkStateFlow
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // When
            viewModel.uiState.test {
                awaitItem()
            }
            advanceUntilIdle()

            // Then
            coVerify { observeNetworkConnectivityUseCase() }
        }

    @Test
    fun `GIVEN network is unavailable WHEN listening to connections THEN network status changes to Unavailable`() =
        runTest {
            // Given
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            val networkStateFlow = flowOf(NetworkConnectionState.Unavailable)
            every { observeNetworkConnectivityUseCase() } returns networkStateFlow
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // When
            viewModel.uiState.test {
                val firstState = awaitItem()
                assertThat(firstState.networkConnectionState.networkConnectionState)
                    .isEqualTo(NetworkConnectionState.Unavailable)
                assertThat(firstState.networkConnectionState.isVisible).isTrue()
                cancelAndConsumeRemainingEvents()
            }

            // Then
            coVerify { observeNetworkConnectivityUseCase() }
        }

    @Test
    fun `GIVEN network unavailable then available WHEN timer completes THEN isVisible is false`() =
        runTest {
            // Given
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            every { observeNetworkConnectivityUseCase() } returns flow {
                emit(NetworkConnectionState.Unavailable)
                delay(1_000)
                emit(NetworkConnectionState.Available)
            }
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // When
            viewModel.uiState.test {
                val firstState = awaitItem()
                assertThat(firstState.networkConnectionState.networkConnectionState)
                    .isEqualTo(NetworkConnectionState.Unavailable)
                assertThat(firstState.networkConnectionState.isVisible).isTrue()
                advanceTimeBy(1_000)
                val secondState = awaitItem()
                assertThat(secondState.networkConnectionState.networkConnectionState)
                    .isEqualTo(NetworkConnectionState.Available)
                assertThat(secondState.networkConnectionState.isVisible).isTrue()
                advanceTimeBy(3000)
                val thirdState = awaitItem()
                assertThat(thirdState.networkConnectionState.networkConnectionState)
                    .isEqualTo(NetworkConnectionState.Available)
                assertThat(thirdState.networkConnectionState.isVisible).isFalse()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN network becomes unavailable again WHEN timer is running THEN timer is cancelled`() =
        runTest {
            // Given
            coEvery { fetchAppInfoUseCase() } returns flowOf(mockk(relaxed = true))
            val networkStateFlow = flow {
                emit(NetworkConnectionState.Unavailable)
                delay(1_000)
                emit(NetworkConnectionState.Available)
                delay(1_000)
                emit(NetworkConnectionState.Unavailable)
            }
            every { observeNetworkConnectivityUseCase() } returns networkStateFlow
            viewModel = AppViewModel(
                fetchAppInfoUseCase,
                fetchBlockingTargetsUseCase,
                changeBlockingUseCase,
                setConnectionAsActiveUseCase,
                observeNetworkConnectivityUseCase
            )

            // When
            viewModel.uiState.test {
                val firstState = awaitItem()
                assertThat(firstState.networkConnectionState.isVisible).isTrue()
                assertThat(firstState.networkConnectionState.networkConnectionState)
                    .isEqualTo(NetworkConnectionState.Unavailable)
                advanceTimeBy(1_000)
                val secondState = awaitItem()
                assertThat(secondState.networkConnectionState.isVisible).isTrue()
                assertThat(secondState.networkConnectionState.networkConnectionState)
                    .isEqualTo(NetworkConnectionState.Available)
                advanceTimeBy(1_000)
                val thirdState = awaitItem()
                assertThat(thirdState.networkConnectionState.isVisible).isTrue()
                assertThat(thirdState.networkConnectionState.networkConnectionState)
                    .isEqualTo(NetworkConnectionState.Unavailable)
                cancelAndConsumeRemainingEvents()
            }
        }
}
