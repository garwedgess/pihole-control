package eu.wedgess.piholecontrol.domain.usecases.filters

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ChangeRefused
import eu.wedgess.piholecontrol.domain.repository.FilterRulesRepository
import eu.wedgess.piholecontrol.domain.repository.GroupRepository
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import javax.inject.Inject

/**
 * Adds a rule for a domain from the query log, on the Pi-hole that logged it. There is no choice of groups in the log,
 * so the rule goes to the Default group, unless that one is off: the rule would then have no effect.
 */
class AddRuleForQueryUseCase @Inject constructor(
    private val groupRepository: GroupRepository,
    private val filterRulesRepository: FilterRulesRepository
) {
    suspend operator fun invoke(
        connection: ConnectionEntity,
        domain: String,
        ruleType: FilterRuleTypeEntity
    ): Result<Unit> = resultOf {
        val defaultGroup = groupRepository.fetchAllGroups(connection).getOrThrow()
            .find { it.id == GroupEntity.DEFAULT_ID }
        if (defaultGroup?.enabled != true) {
            throw ChangeRefused("The Default group is off, so the rule would have no effect. Add it under Filters.")
        }
        filterRulesRepository.addFilterRule(
            activeConnection = connection,
            domain = domain,
            groups = listOf(defaultGroup.id),
            comment = null,
            domainType = ruleType
        ).getOrThrow()
    }
}
