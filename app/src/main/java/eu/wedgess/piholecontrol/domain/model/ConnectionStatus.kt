package eu.wedgess.piholecontrol.domain.model

import java.util.UUID

/** Whether blocking is on, together with the Pi-hole that said so. */
data class ConnectionStatus(val connectionId: UUID, val status: StatusEntity)
