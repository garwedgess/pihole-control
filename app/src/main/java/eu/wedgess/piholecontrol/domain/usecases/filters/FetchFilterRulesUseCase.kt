package eu.wedgess.piholecontrol.domain.usecases.filters

import eu.wedgess.piholecontrol.domain.model.FilterRuleEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

class FetchFilterRulesUseCase @Inject constructor(
    private val fetchFilterRuleUseCase: FetchFilterRuleUseCase,
    private val periodicRefreshUseCase: PeriodicRefreshUseCase<List<FilterRuleEntity>>
) {
    /** Rules change rarely and their list can be long, so the interval of the settings is not used. */
    operator fun invoke(ruleType: FilterRuleTypeEntity): Flow<Refreshed<List<FilterRuleEntity>>> =
        periodicRefreshUseCase(interval = flowOf(FILTER_RULES_REFRESH_INTERVAL)) { connection ->
            fetchFilterRuleUseCase(connection, ruleType)
        }

    /** Asks for the rules again, for example after changing one. */
    fun refresh() = periodicRefreshUseCase.refresh()

    fun retry() = periodicRefreshUseCase.retry()

    private companion object {
        val FILTER_RULES_REFRESH_INTERVAL = 60.seconds
    }
}
