package eu.wedgess.piholecontrol.domain.model

/** @property connection the Pi-hole this was read from, and the only one it may be changed on. */
data class DiagnosisMessageEntity(
    val connection: ConnectionEntity,
    val id: Int,
    val timestamp: Long,
    val type: String,
    val plain: String,
    val url: String?
)
