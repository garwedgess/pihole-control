package eu.wedgess.piholecontrol.presentation.app.model

import java.util.UUID

sealed interface AppDialogType {
    data object None : AppDialogType
    data object EnableAdBlocking : AppDialogType

    /** @property connectionId the Pi-hole that was active when the dialog opened. */
    data class DisableAdBlocking(
        val connectionId: UUID,
        val durationChoice: DisableDurationChoice = DisableDurationChoice.None
    ) : AppDialogType
}
