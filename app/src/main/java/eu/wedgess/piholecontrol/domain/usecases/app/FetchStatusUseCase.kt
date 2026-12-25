package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.flow.Flow
import timber.log.Timber
import javax.inject.Inject

class FetchStatusUseCase @Inject constructor(
    private val repository: StatusRepository,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase<BlockingStatus>
) {
    /** When a timer ends the Pi-hole is asked again. That the time is over does not prove that blocking changed. */
    operator fun invoke(): Flow<Refreshed<BlockingStatus>> =
        periodicRefreshUseCase(timeUntilDue = { it.timeLeft }) { connection ->
            repository.fetchStatus(connection).onFailure { Timber.e(it, "Failed to fetch status") }
        }

    fun refresh() = periodicRefreshUseCase.refresh()

    fun retry() = periodicRefreshUseCase.retry()
}
