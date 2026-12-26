package eu.wedgess.piholecontrol.domain.usecases.statistics

import eu.wedgess.piholecontrol.domain.model.QueryTypeEntity
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.repository.StatisticsRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class FetchQueryTypesUseCase @Inject constructor(
    private val repository: StatisticsRepository,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase<List<QueryTypeEntity>>
) {

    operator fun invoke(): Flow<Refreshed<List<QueryTypeEntity>>> =
        periodicRefreshUseCase { connection -> repository.fetchQueryTypes(connection) }

    fun retry() = periodicRefreshUseCase.retry()
}
