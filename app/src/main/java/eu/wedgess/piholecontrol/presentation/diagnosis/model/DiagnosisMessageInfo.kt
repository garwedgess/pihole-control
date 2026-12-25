package eu.wedgess.piholecontrol.presentation.diagnosis.model

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity

/** @property id counts the messages of [connection]. Another Pi-hole can use the same number for another message. */
data class DiagnosisMessageInfo(
    val connection: ConnectionEntity,
    val id: Int,
    val timestamp: Long,
    val type: String,
    val severity: DiagnosisSeverity,
    val plain: String,
    val url: String?
)
