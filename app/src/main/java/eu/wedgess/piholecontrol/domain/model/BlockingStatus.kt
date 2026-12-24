package eu.wedgess.piholecontrol.domain.model

import kotlin.time.Duration

/**
 * What a Pi-hole said about blocking.
 *
 * @property timeLeft how long this lasts, or null when the Pi-hole named no end. Then it switches to the opposite.
 */
data class BlockingStatus(val status: StatusEntity, val timeLeft: Duration? = null)
