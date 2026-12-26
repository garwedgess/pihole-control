package eu.wedgess.piholecontrol.presentation.lists

import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.management.ItemKey
import eu.wedgess.piholecontrol.presentation.management.Listing
import eu.wedgess.piholecontrol.presentation.management.SavableForm
import eu.wedgess.piholecontrol.utils.UiText

interface ListsContract {

    data class UiState(
        val lists: UIResult<Listing<AdlistEntity>> = UIResult.Loading(ResultType.Loading.WithTitle()),
        val isRefreshing: Boolean = false,
        val tab: AdlistType = AdlistType.BLOCK,
        val dialog: Dialog = Dialog.None,
        val changing: Set<ItemKey> = emptySet()
    )

    sealed interface Dialog {
        data object None : Dialog

        /**
         * @property original the list that is edited, or null when a new one is added.
         * @property groups what the Pi-hole offers. A list without them can still be saved.
         */
        data class Form(
            val connection: ConnectionEntity,
            val type: AdlistType,
            val original: AdlistEntity? = null,
            val address: String = original?.address.orEmpty(),
            val comment: String = original?.comment.orEmpty(),
            val enabled: Boolean = original?.enabled != false,
            val groups: RuleGroups = RuleGroups.Loading,
            val chosenIds: Set<Int> = original?.groups?.toSet() ?: setOf(GroupEntity.DEFAULT_ID),
            override val isSaving: Boolean = false,
            val problem: UiText? = null
        ) : Dialog, SavableForm {
            /** A Pi-hole keeps the address of a list, so only a new one has to be checked. One list at a time. */
            private val isAddressUsable: Boolean
                get() = original != null || address.trim().let { it.isNotEmpty() && it.none(Char::isWhitespace) }

            val canConfirm: Boolean get() = !isSaving && isAddressUsable && groups != RuleGroups.Loading

            val chosenGroups: List<GroupEntity>
                get() = (groups as? RuleGroups.Loaded)?.groups.orEmpty().filter { it.id in chosenIds }

            /** Null keeps the groups of the list, when they could not be shown. */
            val groupsToSave: List<Int>?
                get() = if (groups is RuleGroups.Loaded) {
                    chosenGroups.map { it.id }
                } else {
                    chosenIds.toList().takeIf { original == null }
                }
        }

        data class ConfirmDelete(val connection: ConnectionEntity, val list: AdlistEntity) : Dialog
    }

    sealed interface Effect {
        sealed class Toast(val message: UiText) : Effect {
            data class SaveFailed(val piHole: String, val reason: UiText) :
                Toast(UiText.StringResourceWithArgs(R.string.lists_toast_save_failed, piHole, reason))

            data class ChangeFailed(val piHole: String, val reason: UiText) :
                Toast(UiText.StringResourceWithArgs(R.string.lists_toast_change_failed, piHole, reason))

            data class DeleteFailed(val piHole: String, val reason: UiText) :
                Toast(UiText.StringResourceWithArgs(R.string.lists_toast_delete_failed, piHole, reason))

            data object RefreshFailed : Toast(UiText.StringResource(R.string.lists_toast_refresh_failed))
        }
    }

    sealed interface Event {
        /** Input into the open form. */
        sealed interface FormEvent : Event

        data class OnTabSelected(val tab: AdlistType) : Event
        data object OnAddClick : Event
        data class OnListClick(val list: AdlistEntity) : Event
        data class OnSwitch(val list: AdlistEntity, val enabled: Boolean) : Event
        data class OnAddressChanged(val address: String) : FormEvent
        data class OnCommentChanged(val comment: String) : FormEvent
        data class OnEnabledChanged(val enabled: Boolean) : FormEvent
        data class OnGroupsChanged(val groups: Set<GroupEntity>) : FormEvent
        data object OnRetryLoadingGroups : Event
        data object OnFormConfirmed : Event
        data object OnDeleteClick : Event
        data object OnDeleteConfirmed : Event
        data object OnDismissDialog : Event
        data object OnRefresh : Event
    }
}
