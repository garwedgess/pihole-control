package eu.wedgess.piholecontrol.presentation.connections.list

import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.utils.UiText
import java.util.UUID

interface ConnectionsContract {

    data class UiState(val connections: List<ConnectionEntity>, val unreadable: Int = 0) {
        companion object {
            fun initial() = UiState(
                connections = emptyList()
            )
        }
    }

    /** A connection that is marked for deletion and can still be brought back. */
    data class PendingDeletion(val id: UUID, val name: String)

    sealed interface Effect {
        sealed interface Snackbar : Effect {
            data class SetActiveConnectionFailed(
                val id: UUID,
                val name: String,
                val message: UiText = UiText.StringResourceWithArgs(
                    id = R.string.snackbar_msg_failed_to_set_active_connection,
                    name
                )
            ) : Snackbar
            data class RestoreConnectionFailed(
                val id: UUID,
                val name: String,
                val message: UiText = UiText.StringResourceWithArgs(
                    id = R.string.snackbar_msg_failed_connection_restore,
                    name
                )
            ) : Snackbar
            data class DeleteConnectionFailed(
                val name: String,
                val message: UiText = UiText.StringResourceWithArgs(
                    id = R.string.snackbar_msg_failed_to_delete_connection,
                    name
                )
            ) : Snackbar

            data class RemoveUnreadableFailed(
                val message: UiText = UiText.StringResource(R.string.snackbar_msg_failed_to_remove_unreadable)
            ) : Snackbar
        }

        sealed interface Navigation : Effect {
            data object Add : Navigation
            data class Edit(val id: UUID) : Navigation
        }
    }

    sealed interface Event {
        data object AddConnection : Event
        data class EditConnection(val id: UUID) : Event
        data class DeleteConnection(val id: UUID, val name: String) : Event
        data object RemoveUnreadableConnections : Event
        data class UndoDeleteConnection(val id: UUID, val name: String) : Event
        data class CompleteDeleteConnection(val name: String) : Event
        data class SetActive(val id: UUID, val name: String) : Event
    }
}
