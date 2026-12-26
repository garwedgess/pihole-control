package eu.wedgess.piholecontrol.presentation.localdns.model

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity

data class LocalDnsRecordInfo(
    val connection: ConnectionEntity,
    val ipAddress: String,
    val domain: String,
    val rawValue: String
)
