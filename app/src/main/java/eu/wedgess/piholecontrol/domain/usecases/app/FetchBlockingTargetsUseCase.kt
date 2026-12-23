package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * The Pi-holes that enabling or disabling applies to: the selected one, or all if the user chose that in Settings.
 *
 * Fails when all are meant and it is not known which those are. A part of them is never returned instead.
 */
class FetchBlockingTargetsUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val fetchAllConnectionsUseCase: FetchAllConnectionsUseCase
) {
    suspend operator fun invoke(selectedConnection: ConnectionEntity): Result<List<ConnectionEntity>> = resultOf {
        if (settingsRepository.changeStatusOnAllConnection().first()) {
            fetchAllConnectionsUseCase().first().getOrThrow().filterNot { it.isDeleted }
        } else {
            listOf(selectedConnection)
        }
    }
}
