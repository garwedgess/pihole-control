package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration

class DisableAdBlockingConditionalUseCase @Inject constructor(
    private val fetchShouldChangeStatusOnAllConnectionsUseCase: FetchShouldChangeStatusOnAllConnectionsUseCase,
    private val fetchAllConnectionsUseCase: FetchAllConnectionsUseCase,
    private val connectionRepository: ConnectionRepository,
    private val disableAdBlockingUseCase: DisableAdBlockingUseCase
) {
    /**
     * Disables blocking on the given connection, or on every connection when the user chose that in the settings.
     * [Duration.INFINITE] means until it is enabled again.
     */
    suspend operator fun invoke(connectionId: UUID, duration: Duration): Result<StatusEntity> {
        val changeForAll = fetchShouldChangeStatusOnAllConnectionsUseCase()

        return if (changeForAll) {
            fetchAllConnectionsUseCase()
                .first()
                .fold(
                    onSuccess = { connections ->
                        connections.fold(Result.success(StatusEntity.UNKNOWN)) { acc, connection ->
                            if (acc.isFailure) {
                                acc
                            } else {
                                disableAdBlockingUseCase(connection, duration)
                            }
                        }
                    },
                    onFailure = { Result.failure(it) }
                )
        } else {
            connectionRepository.fetchById(connectionId)
                .fold(
                    onSuccess = { connection -> disableAdBlockingUseCase(connection, duration) },
                    onFailure = { Result.failure(it) }
                )
        }
    }
}
