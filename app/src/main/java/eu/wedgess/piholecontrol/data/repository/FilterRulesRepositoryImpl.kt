package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.api.FilterRulesApiService
import eu.wedgess.piholecontrol.data.mappers.toFilterRuleEntity
import eu.wedgess.piholecontrol.data.mappers.toFilterRuleRequest
import eu.wedgess.piholecontrol.data.mappers.toPiHoleFilterRuleTypeV6
import eu.wedgess.piholecontrol.data.model.requests.PiHoleAddFilterRuleRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAddFilterRuleResponseData
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.data.utils.fitsInPathSegment
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleUpdateEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ChangeRefused
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.GroupsNotSaved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.GroupsRemoved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.NotFound
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OriginalNotRemoved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.RuleCreatedAgain
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.RuleNotChangeable
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.UnexpectedAnswer
import eu.wedgess.piholecontrol.domain.repository.FilterRulesRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import kotlinx.coroutines.NonCancellable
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
                    .map { it.toFilterRuleEntity(activeConnection) }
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
        resultOf {
            addRule(
                activeConnection,
                domainType,
                PiHoleAddFilterRuleRequestData(domain, comment.orEmpty(), groups.distinct(), enabled)
            )
        }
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

    /**
     * A Pi-hole keeps the text and the type of a rule for good, so changing one of them takes a new rule.
     *
     * The rule is read first, because changing a rule that someone removed would create it again.
     */
    override suspend fun updateFilterRule(
        activeConnection: ConnectionEntity,
        update: FilterRuleUpdateEntity
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            if (!update.originalDomain.fitsInPathSegment()) throw RuleNotChangeable()
            val storedRule = findRule(activeConnection, update.originalType, update.originalDomain) ?: throw NotFound()
            val expectsGroups = update.groups == null && update.shownGroups.isNotEmpty()
            if (expectsGroups && storedRule.groups.isEmpty()) throw GroupsRemoved(storedRule)
            if (update.originalType == update.type && update.originalDomain == update.domain) {
                changeRule(activeConnection, storedRule, update)
            } else {
                replaceRule(activeConnection, storedRule, update)
            }
        }
    }

    private suspend fun addRule(
        connection: ConnectionEntity,
        type: FilterRuleTypeEntity,
        rule: PiHoleAddFilterRuleRequestData
    ) {
        filterRulesApiService.addFilterRule(connection, rule, type.toPiHoleFilterRuleTypeV6())
            .getOrElse { throw whatHappened(it, connection, type, rule.domain, ruleBefore = null) }
            .requireAccepted()
    }

    private suspend fun changeRule(
        connection: ConnectionEntity,
        storedRule: FilterRuleEntity,
        update: FilterRuleUpdateEntity
    ) {
        val changedRule = filterRulesApiService.updateFilterRule(
            connection = connection,
            domainRule = storedRule.domain,
            body = update.toFilterRuleRequest(groups = update.groups),
            ruleType = storedRule.type.toPiHoleFilterRuleTypeV6()
        )
            .getOrElse { throw whatHappened(it, connection, storedRule.type, storedRule.domain, storedRule) }
            .also { it.requireAccepted() }
            .domains.singleOrNull()
        val problem = when {
            changedRule?.domain != storedRule.domain ->
                UnexpectedAnswer(
                    "The Pi-hole did not confirm the change of this rule. Check the list of rules.",
                    isAboutChange = true
                )

            changedRule.id != storedRule.id -> RuleCreatedAgain()
            else -> null
        }
        if (problem != null) throw problem
    }

    /** Adds first and removes the original only after that is confirmed, so a failure never leaves the user without. */
    private suspend fun replaceRule(
        connection: ConnectionEntity,
        original: FilterRuleEntity,
        update: FilterRuleUpdateEntity
    ) {
        addRule(connection, update.type, update.toFilterRuleRequest(groups = update.groups ?: original.groups))
        // The new rule exists, so leaving the screen must not keep the original as well.
        withContext(NonCancellable) { removeFilterRule(connection, original.domain, original.type) }
            .onFailure { if (it !is NotFound) throw OriginalNotRemoved(it) }
    }

    private suspend fun findRule(
        connection: ConnectionEntity,
        type: FilterRuleTypeEntity,
        domain: String
    ): FilterRuleEntity? = fetchFilterRules(connection, type).getOrThrow()
        // A Pi-hole stores domains in lower case.
        .find { it.type == type && it.domain.equals(domain, ignoreCase = !type.isRegex) }

    /**
     * A Pi-hole saves a rule and then its groups, each in its database. When the database fails, the rule may be saved
     * all the same, so it is read again to find out.
     */
    private suspend fun whatHappened(
        failure: Throwable,
        connection: ConnectionEntity,
        type: FilterRuleTypeEntity,
        domain: String,
        ruleBefore: FilterRuleEntity?
    ): Throwable {
        val error = (failure as? ApiErrorThrowable)?.apiErrorResponse?.serverError?.error
        val mayBeSaved = error?.key == DATABASE_ERROR && !error.hint.orEmpty().contains(ALREADY_PRESENT)
        if (!mayBeSaved) return failure
        return resultOf { findRule(connection, type, domain) }.fold(
            onSuccess = { if (it == null || it == ruleBefore) failure else GroupsNotSaved(it, failure) },
            onFailure = { GroupsNotSaved(savedRule = null, cause = failure) }
        )
    }

    /** A Pi-hole can answer 200 or 201 and still list the rule as refused. */
    private fun PiHoleAddFilterRuleResponseData.requireAccepted() {
        if (processed.errors.isNotEmpty() || processed.success.isEmpty()) {
            throw ChangeRefused(processed.errors.joinToString("\n") { "${it.item}: ${it.error}" })
        }
    }

    private companion object {
        const val DATABASE_ERROR = "database_error"

        /** The one database error that is about a rule of someone else, and not about this request. */
        const val ALREADY_PRESENT = "already present"
    }
}
