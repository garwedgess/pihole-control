package eu.wedgess.piholecontrol.domain.usecases.statistics

import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.UpstreamDestinationEntity
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class FetchUpstreamDestinationsUseCase @Inject constructor(
    private val repository: StatisticsRepository,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase<List<UpstreamDestinationEntity>>
) {

    operator fun invoke(): Flow<Refreshed<List<UpstreamDestinationEntity>>> =
        periodicRefreshUseCase { connection -> repository.fetchUpstreamDestinations(connection) }

    fun retry() = periodicRefreshUseCase.retry()
}
