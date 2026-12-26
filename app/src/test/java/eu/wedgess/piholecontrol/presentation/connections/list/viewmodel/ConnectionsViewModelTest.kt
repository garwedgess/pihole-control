package eu.wedgess.piholecontrol.presentation.connections.list.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.MainDispatcherRule
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.usecases.connections.DeleteConnectionMarkedForDeletionUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.MarkConnectionForDeletionUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.SetConnectionAsActiveUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.UnMarkConnectionForDeletionUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.UnreadableConnectionsUseCase
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.connections.list.ConnectionsContract
import eu.wedgess.piholecontrol.utils.UiText
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.util.UUID

@ExperimentalCoroutinesApi
class ConnectionsViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @RelaxedMockK
    private lateinit var fetchAllConnectionsUseCase: FetchAllConnectionsUseCase

    @RelaxedMockK
    private lateinit var setConnectionAsActiveUseCase: SetConnectionAsActiveUseCase

    @RelaxedMockK
    private lateinit var deleteConnectionMarkedForDeletionUseCase: DeleteConnectionMarkedForDeletionUseCase

    @RelaxedMockK
    private lateinit var markConnectionForDeletionUseCase: MarkConnectionForDeletionUseCase

    @RelaxedMockK
    private lateinit var unMarkConnectionForDeletionUseCase: UnMarkConnectionForDeletionUseCase

    private val unreadableConnections = mockk<UnreadableConnectionsUseCase> {
        every { count() } returns flowOf(0)
    }

    private lateinit var viewModel: ConnectionsViewModel

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
    }

    @Test
    fun `WHEN viewmodel is initialized THEN uiResult should emit Loading state initially`() =
        runTest {
            // When
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // Then
            viewModel.uiResult.test {
                val result = awaitItem()
                assertThat(result).isInstanceOf(UIResult.Loading::class.java)
                assertThat((result as UIResult.Loading).loadingType).isEqualTo(ResultType.Loading.WithTitle())
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns success WHEN viewmodel is initialized THEN uiResult should emit Loaded state`() =
        runTest {
            // Given
            val connections = listOf(mockk<ConnectionEntity>(relaxed = true))
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(connections))

            // When
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val result = awaitItem()
                assertThat(result).isInstanceOf(UIResult.Loaded::class.java)
                assertThat((result as UIResult.Loaded).data.connections).isEqualTo(connections)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns success with empty list WHEN created THEN uiResult should emit Empty state`() =
        runTest {
            // Given
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))

            // When
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val result = awaitItem()
                assertThat(result).isInstanceOf(UIResult.Empty::class.java)
                assertThat((result as UIResult.Empty).emptyType)
                    .isInstanceOf(ResultType.Empty.WithTitleAndSubTitle::class.java)
                assertThat((result.emptyType as ResultType.Empty.WithTitleAndSubTitle).title)
                    .isEqualTo(UiText.StringResource(R.string.connections_empty_title))
                assertThat((result.emptyType as ResultType.Empty.WithTitleAndSubTitle).subTitle)
                    .isEqualTo(UiText.StringResource(R.string.connections_empty_message))
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns failure WHEN viewmodel is initialized THEN uiResult should emit Error state`() =
        runTest {
            // Given
            val exception = Exception("Test Exception")
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.failure(exception))

            // When
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val result = awaitItem()
                assertThat(result).isInstanceOf(UIResult.Error::class.java)
                assertThat((result as UIResult.Error).errorType)
                    .isInstanceOf(ResultType.Error.WithTitleAndSubTitle::class.java)
                assertThat((result.errorType as ResultType.Error.WithTitleAndSubTitle).title)
                    .isEqualTo(UiText.StringResource(R.string.connections_error_title))
                assertThat((result.errorType as ResultType.Error.WithTitleAndSubTitle).subTitle)
                    .isEqualTo(UiText.StringResource(R.string.all_error_msg_unknown))
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN AddConnection event is received THEN Navigation Add side effect should be emitted`() =
        runTest {
            // Given
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(ConnectionsContract.Event.AddConnection)
            advanceUntilIdle()

            // Then
            viewModel.sideEffect.test {
                assertThat(awaitItem()).isEqualTo(ConnectionsContract.Effect.Navigation.Add)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN SetActive event is received THEN setConnectionAsActiveUseCase should be called`() =
        runTest {
            // Given
            val connectionId = UUID.randomUUID()
            val connectionName = "Test Connection"
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            coEvery { setConnectionAsActiveUseCase(connectionId) } returns Result.success(Unit)
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(ConnectionsContract.Event.SetActive(connectionId, connectionName))
            advanceUntilIdle()

            // Then
            coVerify { setConnectionAsActiveUseCase(connectionId) }
        }

    @Test
    fun `WHEN EditConnection event is received THEN Navigation Edit side effect should be emitted`() =
        runTest {
            // Given
            val connectionId = UUID.randomUUID()
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(ConnectionsContract.Event.EditConnection(connectionId))
            advanceUntilIdle()

            // Then
            viewModel.sideEffect.test {
                assertThat(awaitItem()).isEqualTo(
                    ConnectionsContract.Effect.Navigation.Edit(
                        connectionId
                    )
                )
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN CompleteDeleteConnection THEN deleteConnectionMarkedForDeletionUseCase should be called`() =
        runTest {
            // Given
            val connectionName = "Test Connection"
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            coEvery { deleteConnectionMarkedForDeletionUseCase() } returns Result.success(Unit)
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(ConnectionsContract.Event.CompleteDeleteConnection(connectionName))
            advanceUntilIdle()

            // Then
            coVerify { deleteConnectionMarkedForDeletionUseCase() }
        }

    @Test
    fun `WHEN UndoDeleteConnection event is received THEN unMarkConnectionForDeletionUseCase should be called`() =
        runTest {
            // Given
            val connectionId = UUID.randomUUID()
            val connectionName = "Test Connection"
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            coEvery {
                unMarkConnectionForDeletionUseCase(connectionId)
            } returns Result.success(Unit)
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(
                ConnectionsContract.Event.UndoDeleteConnection(
                    id = connectionId,
                    name = connectionName
                )
            )
            advanceUntilIdle()

            // Then
            coVerify { unMarkConnectionForDeletionUseCase(connectionId) }
        }

    @Test
    fun `GIVEN usecase returns failure WHEN SetActive THEN SetActiveConnectionFailed side effect should be emitted`() =
        runTest {
            // Given
            val connectionId = UUID.randomUUID()
            val connectionName = "Test Connection"
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            coEvery { setConnectionAsActiveUseCase(connectionId) } returns Result.failure(
                Exception(
                    "Test"
                )
            )
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(ConnectionsContract.Event.SetActive(connectionId, connectionName))
            advanceUntilIdle()

            // Then
            viewModel.sideEffect.test {
                val sideEffect = awaitItem()
                assertThat(sideEffect).isInstanceOf(
                    ConnectionsContract.Effect.Snackbar.SetActiveConnectionFailed::class.java
                )
                (sideEffect as ConnectionsContract.Effect.Snackbar.SetActiveConnectionFailed).run {
                    assertThat(id).isEqualTo(connectionId)
                    assertThat(name).isEqualTo(connectionName)
                    assertThat(message).isInstanceOf(UiText.StringResourceWithArgs::class.java)
                }
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns failure WHEN DeleteConnection THEN DeleteConnectionFailed is emitted`() =
        runTest {
            // Given
            val connectionId = UUID.randomUUID()
            val connectionName = "Test Connection"
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            coEvery { markConnectionForDeletionUseCase(connectionId) } returns Result.failure(
                Exception("Test")
            )
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(
                ConnectionsContract.Event.DeleteConnection(
                    id = connectionId,
                    name = connectionName
                )
            )
            advanceUntilIdle()

            // Then
            viewModel.sideEffect.test {
                val sideEffect = awaitItem()
                assertThat(sideEffect).isInstanceOf(
                    ConnectionsContract.Effect.Snackbar.DeleteConnectionFailed::class.java
                )
                assertThat(
                    (sideEffect as ConnectionsContract.Effect.Snackbar.DeleteConnectionFailed).name
                ).isEqualTo(connectionName)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns success WHEN DeleteConnection THEN the deletion can be undone`() =
        runTest {
            // Given
            val connectionId = UUID.randomUUID()
            val connectionName = "Test Connection"
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            coEvery { markConnectionForDeletionUseCase(connectionId) } returns Result.success(Unit)
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(
                ConnectionsContract.Event.DeleteConnection(
                    id = connectionId,
                    name = connectionName
                )
            )
            advanceUntilIdle()

            // Then
            assertThat(viewModel.pendingDeletion.value)
                .isEqualTo(ConnectionsContract.PendingDeletion(connectionId, connectionName))
        }

    @Test
    fun `a second deletion finishes the first, so that only one can be undone`() = runTest {
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
        coEvery { deleteConnectionMarkedForDeletionUseCase() } returns Result.success(Unit)
        coEvery { markConnectionForDeletionUseCase(any()) } returns Result.success(Unit)
        viewModel = ConnectionsViewModel(
            fetchAllConnectionsUseCase,
            setConnectionAsActiveUseCase,
            deleteConnectionMarkedForDeletionUseCase,
            markConnectionForDeletionUseCase,
            unMarkConnectionForDeletionUseCase,
            unreadableConnections
        )
        viewModel.onEvent(ConnectionsContract.Event.DeleteConnection(first, "Home"))
        advanceUntilIdle()

        viewModel.onEvent(ConnectionsContract.Event.DeleteConnection(second, "Office"))
        advanceUntilIdle()

        coVerifyOrder {
            markConnectionForDeletionUseCase(first)
            deleteConnectionMarkedForDeletionUseCase()
            markConnectionForDeletionUseCase(second)
        }
        assertThat(viewModel.pendingDeletion.value).isEqualTo(ConnectionsContract.PendingDeletion(second, "Office"))
    }

    @Test
    fun `GIVEN usecase returns failure WHEN CompleteDeleteConnection THEN DeleteConnectionFailed is emitted`() =
        runTest {
            // Given
            val connectionName = "Test Connection"
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            coEvery { deleteConnectionMarkedForDeletionUseCase() } returns Result.failure(
                Exception(
                    "Test"
                )
            )
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(ConnectionsContract.Event.CompleteDeleteConnection(connectionName))
            advanceUntilIdle()

            // Then
            viewModel.sideEffect.test {
                val sideEffect = awaitItem()
                assertThat(sideEffect).isInstanceOf(
                    ConnectionsContract.Effect.Snackbar.DeleteConnectionFailed::class.java
                )
                assertThat(
                    (sideEffect as ConnectionsContract.Effect.Snackbar.DeleteConnectionFailed).message
                ).isInstanceOf(UiText.StringResourceWithArgs::class.java)
                assertThat(sideEffect.name).isEqualTo(connectionName)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns failure WHEN UndoDeleteConnection THEN RestoreConnectionFailed is emitted`() =
        runTest {
            // Given
            val connectionId = UUID.randomUUID()
            val connectionName = "Test Connection"
            coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
            coEvery { unMarkConnectionForDeletionUseCase(connectionId) } returns Result.failure(
                Exception("Test")
            )
            viewModel = ConnectionsViewModel(
                fetchAllConnectionsUseCase,
                setConnectionAsActiveUseCase,
                deleteConnectionMarkedForDeletionUseCase,
                markConnectionForDeletionUseCase,
                unMarkConnectionForDeletionUseCase,
                unreadableConnections
            )

            // When
            viewModel.onEvent(
                ConnectionsContract.Event.UndoDeleteConnection(
                    id = connectionId,
                    name = connectionName
                )
            )
            advanceUntilIdle()

            // Then
            viewModel.sideEffect.test {
                val sideEffect = awaitItem()
                assertThat(sideEffect).isInstanceOf(
                    ConnectionsContract.Effect.Snackbar.RestoreConnectionFailed::class.java
                )
                assertThat(
                    (sideEffect as ConnectionsContract.Effect.Snackbar.RestoreConnectionFailed).id
                ).isEqualTo(connectionId)
                assertThat(sideEffect.name).isEqualTo(connectionName)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `trying an earlier Undo again keeps the offer for a later deletion`() = runTest {
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
        coEvery { markConnectionForDeletionUseCase(any()) } returns Result.success(Unit)
        viewModel = ConnectionsViewModel(
            fetchAllConnectionsUseCase,
            setConnectionAsActiveUseCase,
            deleteConnectionMarkedForDeletionUseCase,
            markConnectionForDeletionUseCase,
            unMarkConnectionForDeletionUseCase,
            unreadableConnections
        )
        viewModel.onEvent(ConnectionsContract.Event.DeleteConnection(second, "Office"))
        advanceUntilIdle()

        viewModel.onEvent(ConnectionsContract.Event.UndoDeleteConnection(first, "Home"))
        advanceUntilIdle()

        assertThat(viewModel.pendingDeletion.value).isEqualTo(ConnectionsContract.PendingDeletion(second, "Office"))
    }

    @Test
    fun `an unreadable list is reported without the words of the exception`() = runTest {
        coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.failure(IOException("/data/app.db is locked")))

        viewModel = ConnectionsViewModel(
            fetchAllConnectionsUseCase,
            setConnectionAsActiveUseCase,
            deleteConnectionMarkedForDeletionUseCase,
            markConnectionForDeletionUseCase,
            unMarkConnectionForDeletionUseCase,
            unreadableConnections
        )

        viewModel.uiResult.test {
            var result = awaitItem()
            if (result is UIResult.Loading) result = awaitItem()
            val error = (result as UIResult.Error).errorType as ResultType.Error.WithTitleAndSubTitle
            assertThat(error.subTitle).isEqualTo(UiText.StringResource(R.string.all_error_msg_unknown))
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `damaged connections are reported when there is no other connection to show`() = runTest {
        coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
        every { unreadableConnections.count() } returns flowOf(2)
        viewModel = ConnectionsViewModel(
            fetchAllConnectionsUseCase,
            setConnectionAsActiveUseCase,
            deleteConnectionMarkedForDeletionUseCase,
            markConnectionForDeletionUseCase,
            unMarkConnectionForDeletionUseCase,
            unreadableConnections
        )

        viewModel.uiResult.test {
            advanceUntilIdle()
            val loaded = expectMostRecentItem()
            assertThat((loaded as UIResult.Loaded).data.unreadable).isEqualTo(2)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `removing damaged connections is passed on`() = runTest {
        coEvery { unreadableConnections.remove() } returns Result.success(Unit)
        viewModel = ConnectionsViewModel(
            fetchAllConnectionsUseCase,
            setConnectionAsActiveUseCase,
            deleteConnectionMarkedForDeletionUseCase,
            markConnectionForDeletionUseCase,
            unMarkConnectionForDeletionUseCase,
            unreadableConnections
        )

        viewModel.onEvent(ConnectionsContract.Event.RemoveUnreadableConnections)
        advanceUntilIdle()

        coVerify(exactly = 1) { unreadableConnections.remove() }
    }

    @Test
    fun `damaged connections that cannot be removed are reported`() = runTest {
        coEvery { fetchAllConnectionsUseCase() } returns flowOf(Result.success(emptyList()))
        coEvery { unreadableConnections.remove() } returns Result.failure(IOException("locked"))
        viewModel = ConnectionsViewModel(
            fetchAllConnectionsUseCase,
            setConnectionAsActiveUseCase,
            deleteConnectionMarkedForDeletionUseCase,
            markConnectionForDeletionUseCase,
            unMarkConnectionForDeletionUseCase,
            unreadableConnections
        )

        viewModel.sideEffect.test {
            viewModel.onEvent(ConnectionsContract.Event.RemoveUnreadableConnections)

            assertThat(awaitItem()).isEqualTo(ConnectionsContract.Effect.Snackbar.RemoveUnreadableFailed())
        }
    }
}
