package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.ConnectionStatus
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.flow.Flow
import timber.log.Timber
import javax.inject.Inject

class FetchStatusUseCase @Inject constructor(
    private val repository: StatusRepository,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase
) {
    operator fun invoke(): Flow<Result<ConnectionStatus>?> {
        return periodicRefreshUseCase { connection ->
            repository.fetchStatus(connection)
                .map { ConnectionStatus(connection.id, it) }
                .onFailure { Timber.e(it, "Failed to fetch status") }
        }
    }
}
