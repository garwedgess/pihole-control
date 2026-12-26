package eu.wedgess.piholecontrol.presentation.app.model

import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingChangeOutcome
import eu.wedgess.piholecontrol.domain.model.BlockingChangeResult
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.utils.UiText
import java.util.UUID

sealed interface AppDialogType {
    data object None : AppDialogType

    /** @property targets the Pi-holes this applies to, decided when the dialog opened. */
    data class EnableAdBlocking(val targets: List<ConnectionEntity>) : AppDialogType

    /** @property targets the Pi-holes this applies to, decided when the dialog opened. */
    data class DisableAdBlocking(
        val targets: List<ConnectionEntity>,
        val durationChoice: DisableDurationChoice = DisableDurationChoice.None
    ) : AppDialogType

    /**
     * Shown instead of a confirmation when it is not known whether [connection] blocks, so there is nothing to switch.
     *
     * @property indicator what was known when the dialog opened.
     * @property canChange false when the only Pi-hole to change refused to sign in.
     */
    data class BlockingStatusUnconfirmed(
        val connection: ConnectionEntity,
        val indicator: BlockingIndicator.Unconfirmed,
        val canChange: Boolean
    ) : AppDialogType {
        /** Nothing is sent to this Pi-hole until the user has done something about its connection. */
        val needsUser: Boolean
            get() = indicator.reason == BlockingIndicator.Reason.SignInNeeded ||
                indicator.reason == BlockingIndicator.Reason.CertificateNeeded
    }

    /**
     * Shown instead of a confirmation when all Pi-holes were meant, but their list cannot be read or is empty. Nothing
     * is changed then.
     *
     * @property selectedConnection what the user can choose to change on its own, or null when there is no Pi-hole.
     */
    data class BlockingTargetsUnavailable(
        val isEnabling: Boolean,
        val selectedConnection: ConnectionEntity?
    ) : AppDialogType

    /** Shown while a change runs, and afterwards if it did not succeed everywhere. */
    data class BlockingChangeProgress(
        val change: BlockingChange,
        val results: List<BlockingChangeResult>
    ) : AppDialogType {

        val isRunning: Boolean = results.any { it.outcome == BlockingChangeOutcome.InProgress }

        val targetsWithoutSuccess: List<ConnectionEntity> =
            results.filter { it.outcome != BlockingChangeOutcome.Applied }.map { it.connection }

        /** Where the change may have been made without the app knowing it. */
        val unconfirmedTargets: Set<UUID> = results
            .filter { it.outcome == BlockingChangeOutcome.Unknown || it.outcome == BlockingChangeOutcome.Cancelled }
            .map { it.connection.id }
            .toSet()

        /** The same results, with everything still running given up. */
        fun cancelled() = copy(
            results = results.map {
                if (it.outcome == BlockingChangeOutcome.InProgress) {
                    it.copy(outcome = BlockingChangeOutcome.Cancelled)
                } else {
                    it
                }
            }
        )

        fun successMessage(): UiText = UiText.StringResourceWithArgs(
            when (change) {
                BlockingChange.Enable -> R.string.status_change_enabled_everywhere
                is BlockingChange.Disable -> R.string.status_change_disabled_everywhere
            },
            results.joinToString { it.connection.name }
        )
    }
}
