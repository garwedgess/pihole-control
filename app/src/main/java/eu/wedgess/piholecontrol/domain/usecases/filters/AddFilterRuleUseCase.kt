package eu.wedgess.piholecontrol.domain.usecases.filters

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.repository.FilterRulesRepository
import javax.inject.Inject

class AddFilterRuleUseCase @Inject constructor(
    private val filterRuleRepository: FilterRulesRepository
) {
    suspend operator fun invoke(
        connection: ConnectionEntity,
        rule: String,
        groups: List<Int>,
        comment: String?,
        ruleType: FilterRuleTypeEntity
    ): Result<Unit> = filterRuleRepository.addFilterRule(
        activeConnection = connection,
        domain = rule,
        groups = groups,
        comment = comment,
        domainType = ruleType
    )
}
