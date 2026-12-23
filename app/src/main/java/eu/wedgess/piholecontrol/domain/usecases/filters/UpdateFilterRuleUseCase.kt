package eu.wedgess.piholecontrol.domain.usecases.filters

import eu.wedgess.piholecontrol.domain.model.FilterRuleUpdateEntity
import eu.wedgess.piholecontrol.domain.repository.FilterRulesRepository
import javax.inject.Inject

class UpdateFilterRuleUseCase @Inject constructor(
    private val filterRuleRepository: FilterRulesRepository
) {
    suspend operator fun invoke(update: FilterRuleUpdateEntity): Result<Unit> =
        filterRuleRepository.updateFilterRule(activeConnection = update.connection, update = update)
}
