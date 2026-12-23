package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType
import eu.wedgess.piholecontrol.data.model.requests.PiHoleAddFilterRuleRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleAddFilterRuleResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleApiResult
import eu.wedgess.piholecontrol.data.model.responses.PiHoleFilterRulesResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.data.utils.toPathSegment
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.RuleNotChangeable
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import javax.inject.Inject

class FilterRulesApiServiceImpl @Inject constructor(
    private val requestExecutor: PiHoleRequestExecutor
) : FilterRulesApiService {

    override suspend fun fetchFilterRules(
        connection: ConnectionEntity,
        ruleType: PiHoleFilterRuleType
    ): PiHoleApiResult<PiHoleFilterRulesResponseData> {
        val path = when (ruleType) {
            PiHoleFilterRuleType.ALLOW, PiHoleFilterRuleType.REGEX_ALLOW ->
                FILTER_RULES_ALLOW_ENDPOINT

            PiHoleFilterRuleType.DENY, PiHoleFilterRuleType.REGEX_DENY ->
                FILTER_RULES_DENY_ENDPOINT
        }
        return requestExecutor.execute(connection, path)
    }

    override suspend fun addFilterRule(
        connection: ConnectionEntity,
        body: PiHoleAddFilterRuleRequestData,
        ruleType: PiHoleFilterRuleType
    ): PiHoleApiResult<PiHoleAddFilterRuleResponseData> {
        return requestExecutor.execute(connection, ruleType.path()) {
            method = HttpMethod.Post
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    override suspend fun removeFilterRule(
        connection: ConnectionEntity,
        domainRule: String,
        ruleType: PiHoleFilterRuleType
    ): PiHoleApiResult<Unit> {
        if (domainRule.isLostInPath()) return Result.failure(RuleNotChangeable())
        return requestExecutor.execute(connection, "${ruleType.path()}/${domainRule.toPathSegment()}") {
            method = HttpMethod.Delete
        }
    }

    override suspend fun updateFilterRule(
        connection: ConnectionEntity,
        domainRule: String,
        body: PiHoleAddFilterRuleRequestData,
        ruleType: PiHoleFilterRuleType
    ): PiHoleApiResult<PiHoleAddFilterRuleResponseData> {
        if (domainRule.isLostInPath()) return Result.failure(RuleNotChangeable())
        return requestExecutor.execute(connection, "${ruleType.path()}/${domainRule.toPathSegment()}") {
            method = HttpMethod.Put
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    private fun PiHoleFilterRuleType.path() = "/domains/$type/$kind"

    /** OkHttp takes "." and ".." out of a path in every notation. The request would then be about something else. */
    private fun String.isLostInPath() = this == "." || this == ".."

    companion object {
        private const val FILTER_RULES_ALLOW_ENDPOINT = "/domains/allow"
        private const val FILTER_RULES_DENY_ENDPOINT = "/domains/deny"
    }
}
