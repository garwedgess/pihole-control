package eu.wedgess.piholecontrol.presentation.app.model

import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.Refreshed

data class PiHoleAppInfo(
    val currentConnection: ConnectionEntity,
    val connections: List<ConnectionEntity>,
    val blocking: Refreshed<BlockingStatus>
) {
    companion object {
        fun initial() = PiHoleAppInfo(
            currentConnection = ConnectionEntity.default,
            connections = emptyList(),
            blocking = Refreshed()
        )
    }
}
