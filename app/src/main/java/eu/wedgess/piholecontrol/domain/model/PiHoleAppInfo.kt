package eu.wedgess.piholecontrol.domain.model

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
