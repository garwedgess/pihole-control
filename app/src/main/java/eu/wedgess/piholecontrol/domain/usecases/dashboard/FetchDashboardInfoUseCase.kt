package eu.wedgess.piholecontrol.domain.usecases.dashboard

import eu.wedgess.piholecontrol.domain.model.ClientOverTimeEntity
import eu.wedgess.piholecontrol.domain.model.DashboardInfoEntity
import eu.wedgess.piholecontrol.domain.model.QueriesOverTimeEntity
import eu.wedgess.piholecontrol.domain.model.SummaryEntity
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class FetchDashboardInfoUseCase @Inject constructor(
    private val fetchStatusSummaryUseCase: FetchStatusSummaryUseCase,
    private val fetchOverallTimeDataUseCase: FetchOverallTimeDataUseCase,
    private val fetchClientsOverallTimeDataUseCase: FetchClientsOverallTimeDataUseCase,
    private val summaryRefresh: PeriodicRefreshUseCase<SummaryEntity>,
    private val queriesRefresh: PeriodicRefreshUseCase<QueriesOverTimeEntity>,
    private val clientQueriesRefresh: PeriodicRefreshUseCase<List<ClientOverTimeEntity>>
) {

    operator fun invoke(): Flow<DashboardInfoEntity> = combine(
        summaryRefresh { fetchStatusSummaryUseCase(it) },
        queriesRefresh { fetchOverallTimeDataUseCase(it) },
        clientQueriesRefresh { fetchClientsOverallTimeDataUseCase(it) },
        ::DashboardInfoEntity
    )

    /** One is enough: every other part that waits after a failure is read again as well. */
    fun retry() = summaryRefresh.retry()
}
