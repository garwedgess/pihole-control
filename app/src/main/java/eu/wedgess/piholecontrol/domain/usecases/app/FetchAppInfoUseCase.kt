package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import eu.wedgess.piholecontrol.presentation.app.model.PiHoleAppInfo
import eu.wedgess.piholecontrol.presentation.base.RefreshFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class FetchAppInfoUseCase @Inject constructor(
    private val fetchAllConnectionsUseCase: FetchAllConnectionsUseCase,
    private val observeActiveUserUseCase: ObserveActiveUserUseCase,
    private val fetchStatusUseCase: FetchStatusUseCase
) {

    private val refreshFlow = RefreshFlow()

    operator fun invoke(): Flow<PiHoleAppInfo> =
        refreshFlow.flatMapLatest {
            combine(
                fetchAllConnectionsUseCase(),
                observeActiveUserUseCase(),
                fetchStatusUseCase()
            ) { connections, activeConnection, status ->
                val currentConnection = activeConnection.getOrThrow()
                PiHoleAppInfo(
                    connections = connections.getOrDefault(emptyList()),
                    currentConnection = currentConnection,
                    // After switching, the last status is still the one of the previous Pi-hole.
                    status = status?.getOrNull()?.takeIf { it.connectionId == currentConnection.id }?.status
                        ?: StatusEntity.UNKNOWN
                )
            }
        }

    fun refresh() = refreshFlow.refresh()
}
