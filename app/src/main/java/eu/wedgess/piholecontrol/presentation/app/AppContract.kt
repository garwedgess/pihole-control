package eu.wedgess.piholecontrol.presentation.app

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.app.model.AppBarState
import eu.wedgess.piholecontrol.presentation.app.model.AppDialogType
import eu.wedgess.piholecontrol.presentation.app.model.DisableDurationChoice
import eu.wedgess.piholecontrol.presentation.app.model.NetworkStatusUiState
import eu.wedgess.piholecontrol.presentation.app.model.PiHoleAppInfo
import eu.wedgess.piholecontrol.utils.UiText

interface AppContract {

    data class UiState(
        val appInfo: PiHoleAppInfo,
        val appBarState: AppBarState,
        val showConnectionDropdown: Boolean,
        val networkConnectionState: NetworkStatusUiState,
        val dialogType: AppDialogType
    ) {

        companion object {
            fun initial() = UiState(
                appInfo = PiHoleAppInfo.initial(),
                showConnectionDropdown = false,
                appBarState = AppBarState.Normal(),
                networkConnectionState = NetworkStatusUiState(),
                dialogType = AppDialogType.None
            )
        }
    }

    sealed interface Effect {
        data class ShowMessage(val message: UiText) : Effect
    }

    sealed interface Event {
        /** A tap on the shield. What it offers depends on what is known at that moment. */
        data object OnBlockingStatusClick : Event
        data object RetrySignIn : Event
        data object ShowEnabledStatusDialog : Event
        data object DismissDialog : Event
        data object ShowDisabledStatusDialog : Event
        data object SetEnabledStatus : Event
        data class OnConnectionSelected(val mihHole: ConnectionEntity) : Event
        data class ChangeDisableDuration(val choice: DisableDurationChoice) : Event
        data object SetDisabledStatus : Event
        data object RetryLoadingBlockingTargets : Event
        data object ChooseSelectedConnectionOnly : Event
        data object CancelBlockingChange : Event
        data object RetryBlockingChange : Event
        data class UpdateAppBarState(val updateState: AppBarState) : Event
    }
}
