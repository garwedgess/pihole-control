package eu.wedgess.piholecontrol.presentation.connections.modify.model

import eu.wedgess.piholecontrol.utils.UiText

sealed interface ModifyConnectionDialogType {
    data object None : ModifyConnectionDialogType
    data class FailedToSaveConnection(val message: UiText, val canRetry: Boolean) : ModifyConnectionDialogType

    /** The connection is being tested or saved. */
    data class LoadingDialog(val message: UiText) : ModifyConnectionDialogType
}
