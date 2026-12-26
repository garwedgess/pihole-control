package eu.wedgess.piholecontrol.domain.model

/**
 * How many queries there were around one moment.
 *
 * @property timestamp in seconds since 1970 (UTC), as a Pi-hole sends it: the middle of a slot of ten minutes.
 */
data class OverTimeEntity(val timestamp: Long, val hits: Long)
