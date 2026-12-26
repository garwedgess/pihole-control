package eu.wedgess.piholecontrol.presentation.groups

import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.management.ItemKey
import eu.wedgess.piholecontrol.presentation.management.Listing
import eu.wedgess.piholecontrol.presentation.management.SavableForm
import eu.wedgess.piholecontrol.utils.UiText

interface GroupsContract {

    data class UiState(
        val groups: UIResult<Listing<GroupEntity>> = UIResult.Loading(ResultType.Loading.WithTitle()),
        val isRefreshing: Boolean = false,
        val dialog: Dialog = Dialog.None,
        val changing: Set<ItemKey> = emptySet()
    )

    sealed interface Dialog {
        data object None : Dialog

        /** @property original the group that is edited, or null when a new one is added. */
        data class Form(
            val connection: ConnectionEntity,
            val original: GroupEntity? = null,
            val name: String = original?.name.orEmpty(),
            val comment: String = original?.comment.orEmpty(),
            val enabled: Boolean = original?.enabled != false,
            override val isSaving: Boolean = false,
            val problem: UiText? = null
        ) : Dialog, SavableForm {
            /** What is sent. A name that the user did not touch stays as the Pi-hole has it. */
            val nameToSave: String get() = if (name == original?.name) name else name.trim()

            /** "." and ".." cannot be part of an address, so such a group could not be changed again. */
            val canConfirm: Boolean get() = !isSaving && nameToSave !in setOf("", ".", "..")

            val isTurningOffDefault: Boolean
                get() = original?.id == GroupEntity.DEFAULT_ID && original.enabled && !enabled

            val canDelete: Boolean get() = !isSaving && original != null && original.id != GroupEntity.DEFAULT_ID
        }

        data class ConfirmDelete(val connection: ConnectionEntity, val group: GroupEntity) : Dialog

        /**
         * Turning this group off leaves most devices without blocking, so it is asked first.
         *
         * @property form where it was turned off, or null when it was the switch of its row.
         */
        data class ConfirmDisableDefault(
            val connection: ConnectionEntity,
            val group: GroupEntity,
            val form: Form? = null
        ) : Dialog
    }

    sealed interface Effect {
        sealed class Toast(val message: UiText) : Effect {
            data class SaveFailed(val piHole: String, val reason: UiText) :
                Toast(UiText.StringResourceWithArgs(R.string.groups_toast_save_failed, piHole, reason))

            data class ChangeFailed(val group: String, val piHole: String, val reason: UiText) :
                Toast(UiText.StringResourceWithArgs(R.string.groups_toast_change_failed, group, piHole, reason))

            data class DeleteFailed(val group: String, val piHole: String, val reason: UiText) :
                Toast(UiText.StringResourceWithArgs(R.string.groups_toast_delete_failed, group, piHole, reason))

            data object RefreshFailed : Toast(UiText.StringResource(R.string.groups_toast_refresh_failed))
        }
    }

    sealed interface Event {
        /** Input into the open form. */
        sealed interface FormEvent : Event

        data object OnAddClick : Event
        data class OnGroupClick(val group: GroupEntity) : Event
        data class OnSwitch(val group: GroupEntity, val enabled: Boolean) : Event
        data class OnNameChanged(val name: String) : FormEvent
        data class OnCommentChanged(val comment: String) : FormEvent
        data class OnEnabledChanged(val enabled: Boolean) : FormEvent
        data object OnFormConfirmed : Event
        data object OnDeleteClick : Event
        data object OnDeleteConfirmed : Event
        data object OnDisableDefaultConfirmed : Event
        data object OnDismissDialog : Event
        data object OnRefresh : Event
    }
}
