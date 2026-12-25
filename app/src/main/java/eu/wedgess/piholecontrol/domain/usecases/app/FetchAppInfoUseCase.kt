package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import eu.wedgess.piholecontrol.presentation.app.model.PiHoleAppInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class FetchAppInfoUseCase @Inject constructor(
    private val fetchAllConnectionsUseCase: FetchAllConnectionsUseCase,
    private val observeActiveUserUseCase: ObserveActiveUserUseCase,
    private val fetchStatusUseCase: FetchStatusUseCase
) {

    operator fun invoke(): Flow<PiHoleAppInfo> = combine(
        fetchAllConnectionsUseCase(),
        observeActiveUserUseCase(),
        fetchStatusUseCase()
    ) { connections, activeConnection, blocking ->
        val currentConnection = activeConnection.getOrDefault(ConnectionEntity.default)
        PiHoleAppInfo(
            connections = connections.getOrDefault(emptyList()),
            currentConnection = currentConnection,
            // Right after switching, the last status is still the one of the previous Pi-hole.
            blocking = blocking.takeIf { it.connection?.hasSameAccessAs(currentConnection) == true }
                ?: Refreshed(currentConnection)
        )
    }

    /** Asks for the status again, for example after changing it. */
    fun refresh() = fetchStatusUseCase.refresh()

    /** The same because the user asked for it, which allows one more try after a refused sign-in. */
    fun retry() = fetchStatusUseCase.retry()
}
