package eu.wedgess.piholecontrol.domain.usecases.logs

import eu.wedgess.piholecontrol.domain.model.LogsRequest
import eu.wedgess.piholecontrol.domain.model.PiHoleLogsEntity
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.repository.LogsRepository
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

class FetchLogsUseCase @Inject constructor(
    private val logsRepository: LogsRepository,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase<List<PiHoleLogsEntity>>
) {

    /** @param isLive whether to ask every second instead of in the interval of the settings. */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(request: LogsRequest, isLive: Flow<Boolean>): Flow<Refreshed<List<PiHoleLogsEntity>>> {
        val interval = isLive.distinctUntilChanged().flatMapLatest {
            if (it) flowOf(LIVE_INTERVAL) else periodicRefreshUseCase.configuredInterval()
        }
        return periodicRefreshUseCase(interval, question = request) { connection ->
            logsRepository.fetchLogs(
                connection = connection,
                limit = request.limit,
                status = request.status,
                query = request.query,
                clientIp = request.clientIp,
                clientName = request.clientName,
                queryType = request.queryType,
                advancedStatus = request.advancedStatus,
                from = request.from,
                until = request.until
            )
        }
    }

    fun retry() = periodicRefreshUseCase.retry()

    private companion object {
        val LIVE_INTERVAL = 1.seconds
    }
}
