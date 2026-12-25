package eu.wedgess.piholecontrol.domain.usecases.statistics

import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.model.TopQueriesEntity
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class FetchTopQueriesUseCase @Inject constructor(
    private val repository: StatisticsRepository,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase<TopQueriesEntity>
) {

    operator fun invoke(): Flow<Refreshed<TopQueriesEntity>> {
        return periodicRefreshUseCase { connection ->
            repository.fetchTopQueries(connection)
        }
    }

    fun retry() = periodicRefreshUseCase.retry()
}
