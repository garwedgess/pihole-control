package eu.wedgess.piholecontrol.domain.usecases.statistics

import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.TopClientQueriesEntity
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class FetchTopClientsUseCase @Inject constructor(
    private val repository: StatisticsRepository,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase<TopClientQueriesEntity>
) {

    operator fun invoke(): Flow<Refreshed<TopClientQueriesEntity>> {
        return periodicRefreshUseCase { connection ->
            repository.fetchTopClients(connection)
        }
    }

    fun retry() = periodicRefreshUseCase.retry()
}
