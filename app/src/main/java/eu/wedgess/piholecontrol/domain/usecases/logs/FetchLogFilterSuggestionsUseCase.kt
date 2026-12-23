package eu.wedgess.piholecontrol.domain.usecases.logs

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LogFilterSuggestionsEntity
import eu.wedgess.piholecontrol.domain.repository.LogsRepository
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest
import javax.inject.Inject

class FetchLogFilterSuggestionsUseCase @Inject constructor(
    private val logsRepository: LogsRepository,
    private val observeActiveUser: ObserveActiveUserUseCase
) {
    /** The suggestions of the selected Pi-hole, and null as soon as another one is selected. */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<Result<LogFilterSuggestionsEntity>?> {
        var previous: ConnectionEntity? = null
        return observeActiveUser().transformLatest { selected ->
            val connection = selected.getOrNull()
            if (previous != null && (connection == null || previous?.hasSameAccessAs(connection) != true)) emit(null)
            previous = connection
            emit(selected.fold({ logsRepository.fetchLogFilterSuggestions(it) }, { Result.failure(it) }))
        }
    }
}
