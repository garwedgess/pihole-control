package eu.wedgess.piholecontrol.domain.model

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

sealed interface BlockingChange {
    data object Enable : BlockingChange

    /** @property duration how long blocking stays off. [Duration.INFINITE] means until it is enabled again. */
    data class Disable(val duration: Duration) : BlockingChange {
        init {
            // Pi-hole counts in whole seconds and reads 0 as "never enable again".
            require(duration >= 1.seconds) { "Blocking cannot be disabled for less than a second" }
        }
    }
}

/** What happened on one of the Pi-holes a change was meant for. */
data class BlockingChangeResult(val connection: ConnectionEntity, val outcome: BlockingChangeOutcome)

enum class BlockingChangeOutcome {
    InProgress,
    Applied,

    /** The Pi-hole was not reached or refused the change. Nothing changed. */
    Failed,

    /** The Pi-hole refused the sign-in. Nothing changed. */
    SignInRefused,

    /** The connection was edited or removed before its turn, so nothing was sent. */
    NotAttempted,

    /** The change was sent but not confirmed. */
    Unknown,

    /** The user stopped waiting. The change may have arrived. */
    Cancelled
}
