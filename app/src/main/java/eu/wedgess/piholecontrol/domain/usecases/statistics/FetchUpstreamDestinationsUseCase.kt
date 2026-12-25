package eu.wedgess.piholecontrol.domain.usecases.statistics

import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model.UpstreamDestinationsChartData
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class FetchUpstreamDestinationsUseCase @Inject constructor(
    private val repository: StatisticsRepository,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase<List<UpstreamDestinationsChartData>>
) {

    operator fun invoke(): Flow<Refreshed<List<UpstreamDestinationsChartData>>> {
        return periodicRefreshUseCase { connection ->
            repository.fetchUpstreamDestinations(connection).mapCatching { list ->
                list.map { UpstreamDestinationsChartData(it.destination, it.percentage) }
            }
        }
    }

    fun retry() = periodicRefreshUseCase.retry()
}
