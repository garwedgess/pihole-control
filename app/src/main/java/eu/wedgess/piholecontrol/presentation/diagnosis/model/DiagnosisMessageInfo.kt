package eu.wedgess.piholecontrol.presentation.diagnosis.model

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import java.text.DateFormat
import java.util.Date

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

private const val MILLIS_PER_SECOND = 1_000L

/** The time of the message, written the way the device writes dates. */
fun DiagnosisMessageInfo.formattedTimestamp(): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp * MILLIS_PER_SECOND))
