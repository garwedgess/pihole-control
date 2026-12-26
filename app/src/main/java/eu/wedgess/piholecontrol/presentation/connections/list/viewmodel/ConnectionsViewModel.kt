package eu.wedgess.piholecontrol.presentation.connections.list.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.usecases.connections.DeleteConnectionMarkedForDeletionUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.MarkConnectionForDeletionUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.SetConnectionAsActiveUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.UnMarkConnectionForDeletionUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.UnreadableConnectionsUseCase
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.connections.list.ConnectionsContract
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ConnectionsViewModel @Inject constructor(
    fetchAllConnectionsUseCase: FetchAllConnectionsUseCase,
    private val setConnectionAsActiveUseCase: SetConnectionAsActiveUseCase,
    private val deleteConnectionMarkedForDeletionUseCase: DeleteConnectionMarkedForDeletionUseCase,
    private val markConnectionForDeletionUseCase: MarkConnectionForDeletionUseCase,
    private val unMarkConnectionForDeletionUseCase: UnMarkConnectionForDeletionUseCase,
    private val unreadableConnectionsUseCase: UnreadableConnectionsUseCase
) : ViewModel(),
    EventDrivenViewModel<ConnectionsContract.Event>,
    SideEffectViewModel<ConnectionsContract.Effect> by SideEffectViewModelImpl() {

    private val _pendingDeletion = MutableStateFlow<ConnectionsContract.PendingDeletion?>(null)

    /** Kept here, so that the offer to undo is made again when the screen is. */
    val pendingDeletion = _pendingDeletion.asStateFlow()

    init {
        // What an earlier visit marked and could not finish, because its Undo was cut off.
        viewModelScope.launch {
            deleteConnectionMarkedForDeletionUseCase().onFailure { Timber.e(it, "Failed to finish a deletion") }
        }
    }

    val uiResult: StateFlow<UIResult<ConnectionsContract.UiState>> = combine(
        fetchAllConnectionsUseCase(),
        unreadableConnectionsUseCase.count()
    ) { result, unreadable ->
        result.fold(
            onSuccess = { connections -> toListResult(connections.filterNot { it.isDeleted }, unreadable) },
            onFailure = {
                Timber.e(it, "Failed to read the connections")
                UIResult.Error(
                    ResultType.Error.WithTitleAndSubTitle(
                        UiText.StringResource(R.string.connections_error_title),
                        UiText.StringResource(R.string.all_error_msg_unknown)
                    )
                )
            }
        )
    }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            UIResult.Loading(ResultType.Loading.WithTitle())
        )

    private fun toListResult(
        connections: List<ConnectionEntity>,
        unreadable: Int
    ): UIResult<ConnectionsContract.UiState> = if (connections.isEmpty() && unreadable == 0) {
        UIResult.Empty(
            ResultType.Empty.WithTitleAndSubTitle(
                UiText.StringResource(R.string.connections_empty_title),
                UiText.StringResource(R.string.connections_empty_message)
            )
        )
    } else {
        UIResult.Loaded(ConnectionsContract.UiState(connections, unreadable))
    }

    private fun removeUnreadableConnections() {
        viewModelScope.launch {
            unreadableConnectionsUseCase.remove()
                .onFailure {
                    Timber.e(it, "Failed to remove damaged connections")
                    emitSideEffect(ConnectionsContract.Effect.Snackbar.RemoveUnreadableFailed())
                }
        }
    }

    override fun onEvent(event: ConnectionsContract.Event) {
        when (event) {
            is ConnectionsContract.Event.SetActive -> setConnectionAsActive(event.id, event.name)
            ConnectionsContract.Event.AddConnection -> navigateTo(
                ConnectionsContract.Effect.Navigation.Add
            )

            is ConnectionsContract.Event.DeleteConnection -> deleteConnection(event.id, event.name)
            is ConnectionsContract.Event.EditConnection -> navigateTo(
                ConnectionsContract.Effect.Navigation.Edit(id = event.id)
            )

            is ConnectionsContract.Event.CompleteDeleteConnection -> onDeleteConnectionConfirmed(
                name = event.name
            )

            ConnectionsContract.Event.RemoveUnreadableConnections -> removeUnreadableConnections()

            is ConnectionsContract.Event.UndoDeleteConnection -> undoDeleteConnection(
                id = event.id,
                name = event.name
            )
        }
    }

    private fun undoDeleteConnection(id: UUID, name: String) {
        // Trying an earlier Undo again must not take away the offer for a later deletion.
        _pendingDeletion.update { if (it?.id == id) null else it }
        viewModelScope.launch {
            unMarkConnectionForDeletionUseCase(id).onFailure {
                Timber.e(it, "Failed to unmark connection for deletion")
                emitSideEffect(
                    ConnectionsContract.Effect.Snackbar.RestoreConnectionFailed(
                        id = id,
                        name = name
                    )
                )
            }
        }
    }

    private fun onDeleteConnectionConfirmed(name: String) {
        _pendingDeletion.value = null
        viewModelScope.launch { finishDeletion(name) }
    }

    private suspend fun finishDeletion(name: String) {
        deleteConnectionMarkedForDeletionUseCase().onFailure {
            Timber.e(it, "Failed to delete connection")
            viewModelScope.emitSideEffect(ConnectionsContract.Effect.Snackbar.DeleteConnectionFailed(name = name))
        }
    }

    private fun deleteConnection(id: UUID, name: String) {
        viewModelScope.launch {
            // Only one can be undone at a time.
            _pendingDeletion.getAndUpdate { null }?.let { finishDeletion(it.name) }
            markConnectionForDeletionUseCase(id)
                .onFailure {
                    Timber.e(it, "Failed to mark connection for deletion")
                    emitSideEffect(ConnectionsContract.Effect.Snackbar.DeleteConnectionFailed(name = name))
                }
                .onSuccess { _pendingDeletion.value = ConnectionsContract.PendingDeletion(id, name) }
        }
    }

    private fun navigateTo(destination: ConnectionsContract.Effect.Navigation) {
        viewModelScope.emitSideEffect(destination)
    }

    private fun setConnectionAsActive(id: UUID, name: String) {
        viewModelScope.launch {
            setConnectionAsActiveUseCase(id)
                .onFailure {
                    Timber.e(it, "Failed to set connection as active")
                    emitSideEffect(
                        ConnectionsContract.Effect.Snackbar.SetActiveConnectionFailed(
                            id = id,
                            name = name
                        )
                    )
                }
        }
    }
}
