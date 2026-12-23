package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** The Pi-holes that enabling or disabling applies to: the selected one, or all if the user chose that in Settings. */
class FetchBlockingTargetsUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val fetchAllConnectionsUseCase: FetchAllConnectionsUseCase
) {
    suspend operator fun invoke(selectedConnection: ConnectionEntity): List<ConnectionEntity> {
        if (!settingsRepository.changeStatusOnAllConnection().first()) return listOf(selectedConnection)
        return fetchAllConnectionsUseCase().first()
            .getOrDefault(emptyList())
            .filterNot { it.isDeleted }
            .ifEmpty { listOf(selectedConnection) }
    }
}
