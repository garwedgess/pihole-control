package eu.wedgess.piholecontrol.domain.usecases.logs

import eu.wedgess.piholecontrol.domain.model.LogFilterSuggestionsEntity
import eu.wedgess.piholecontrol.domain.repository.LogsRepository
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest
import javax.inject.Inject

class FetchLogFilterSuggestionsUseCase @Inject constructor(
    private val logsRepository: LogsRepository,
    private val observeActiveUser: ObserveActiveUserUseCase
) {
    /** The suggestions of the selected Pi-hole, read again for every selection. */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<Result<LogFilterSuggestionsEntity>> = observeActiveUser().mapLatest { selected ->
        selected.fold({ logsRepository.fetchLogFilterSuggestions(it) }, { Result.failure(it) })
    }
}
