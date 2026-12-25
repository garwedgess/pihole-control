package eu.wedgess.piholecontrol.domain.model

/** @property connection the Pi-hole this was read from, and the only one it may be changed on. */
data class LocalDnsRecordEntity(
    val connection: ConnectionEntity,
    val ipAddress: String,
    val domain: String,
    val rawValue: String
)
