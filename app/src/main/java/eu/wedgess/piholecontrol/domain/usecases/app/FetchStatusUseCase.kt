package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.ConnectionStatus
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject

class FetchStatusUseCase @Inject constructor(
    private val repository: StatusRepository,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase<ConnectionStatus>
) {
    /** Null while there is no answer, or none any more. */
    operator fun invoke(): Flow<ConnectionStatus?> =
        periodicRefreshUseCase { connection ->
            repository.fetchStatus(connection)
                .map { ConnectionStatus(connection.id, it) }
                .onFailure { Timber.e(it, "Failed to fetch status") }
        }.map { refreshed -> refreshed.lastSuccess?.value.takeIf { refreshed.failure == null } }
}
