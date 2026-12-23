package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.api.FilterRulesApiService
import eu.wedgess.piholecontrol.data.mappers.toFilterRuleEntity
import eu.wedgess.piholecontrol.data.mappers.toPiHoleFilterRuleTypeV6
import eu.wedgess.piholecontrol.data.model.requests.PiHoleAddFilterRuleRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAddFilterRuleResponseData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleUpdateEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ChangeRefused
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OriginalRuleNotRemoved
import eu.wedgess.piholecontrol.domain.repository.FilterRulesRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import kotlinx.coroutines.withContext

class FilterRulesRepositoryImpl(
    private val filterRulesApiService: FilterRulesApiService,
    private val dispatcherProvider: DispatcherProvider
) : FilterRulesRepository {

    override suspend fun fetchFilterRules(
        activeConnection: ConnectionEntity,
        domainType: FilterRuleTypeEntity
    ): Result<List<FilterRuleEntity>> = withContext(dispatcherProvider.io) {
        filterRulesApiService.fetchFilterRules(
            connection = activeConnection,
            ruleType = domainType.toPiHoleFilterRuleTypeV6()
        )
            .mapCatching { response ->
                response.domains
                    .sortedBy { it.dateAdded }
                    .map { it.toFilterRuleEntity(activeConnection.id) }
            }
    }

    override suspend fun addFilterRule(
        activeConnection: ConnectionEntity,
        domain: String,
        groups: List<Int>,
        comment: String?,
        domainType: FilterRuleTypeEntity,
        enabled: Boolean
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        filterRulesApiService.addFilterRule(
            connection = activeConnection,
            body = createFilterRuleRequest(domain, groups, comment, enabled),
            ruleType = domainType.toPiHoleFilterRuleTypeV6()
        ).mapCatching { it.requireAccepted() }
    }

    override suspend fun removeFilterRule(
        activeConnection: ConnectionEntity,
        domain: String,
        domainType: FilterRuleTypeEntity
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        filterRulesApiService.removeFilterRule(
            connection = activeConnection,
            domainRule = domain,
            ruleType = domainType.toPiHoleFilterRuleTypeV6()
        )
    }

    /** A Pi-hole keeps the text and the type of a rule for good, so changing one of them takes a new rule. */
    override suspend fun updateFilterRule(
        activeConnection: ConnectionEntity,
        update: FilterRuleUpdateEntity
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        if (update.originalType == update.type && update.originalDomain == update.domain) {
            updateExistingFilterRule(activeConnection, update)
        } else {
            replaceFilterRule(activeConnection, update)
        }
    }

    private suspend fun updateExistingFilterRule(
        activeConnection: ConnectionEntity,
        update: FilterRuleUpdateEntity
    ): Result<Unit> = filterRulesApiService.updateFilterRule(
        connection = activeConnection,
        domainRule = update.originalDomain,
        body = createFilterRuleRequest(update),
        ruleType = update.originalType.toPiHoleFilterRuleTypeV6()
    ).mapCatching { it.requireAccepted() }

    /** Adds first and removes the original only after that is confirmed, so a failure never leaves the user without. */
    private suspend fun replaceFilterRule(
        activeConnection: ConnectionEntity,
        update: FilterRuleUpdateEntity
    ): Result<Unit> = filterRulesApiService.addFilterRule(
        connection = activeConnection,
        body = createFilterRuleRequest(update),
        ruleType = update.type.toPiHoleFilterRuleTypeV6()
    ).mapCatching {
        it.requireAccepted()
        filterRulesApiService.removeFilterRule(
            connection = activeConnection,
            domainRule = update.originalDomain,
            ruleType = update.originalType.toPiHoleFilterRuleTypeV6()
        ).getOrElse { error -> throw OriginalRuleNotRemoved(error) }
    }

    /** A Pi-hole can answer 200 or 201 and still list the rule as refused. */
    private fun PiHoleAddFilterRuleResponseData.requireAccepted() {
        if (processed.errors.isNotEmpty() || processed.success.isEmpty()) {
            throw ChangeRefused(processed.errors.joinToString("\n") { "${it.item}: ${it.error}" })
        }
    }

    private fun createFilterRuleRequest(update: FilterRuleUpdateEntity) = createFilterRuleRequest(
        domain = update.domain,
        groups = update.groups,
        comment = update.comment,
        enabled = update.enabled
    )

    private fun createFilterRuleRequest(
        domain: String,
        groups: List<Int>,
        comment: String?,
        enabled: Boolean
    ) = PiHoleAddFilterRuleRequestData(
        domain = domain,
        comment = comment ?: "",
        groups = groups,
        enabled = enabled
    )
}
