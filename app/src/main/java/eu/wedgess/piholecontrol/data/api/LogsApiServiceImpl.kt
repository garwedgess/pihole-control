package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.responses.PiHoleApiResult
import eu.wedgess.piholecontrol.data.model.responses.PiHoleLogSuggestionsResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleLogsResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import javax.inject.Inject

class LogsApiServiceImpl @Inject constructor(
    private val requestExecutor: PiHoleRequestExecutor
) : LogsApiService {

    override suspend fun fetchLogs(
        connection: ConnectionEntity,
        limit: Int,
        domain: String?,
        clientIp: String?,
        clientName: String?,
        queryType: String?,
        advancedStatus: String?,
        from: Long?,
        until: Long?
    ): PiHoleApiResult<PiHoleLogsResponseData> {
        return requestExecutor.execute(connection, QUERIES_ENDPOINT) {
            url {
                parameters.append(PARAM_LENGTH, limit.toString())
                domain?.let { parameters.append(PARAM_DOMAIN, "*$it*") }
                clientIp?.let { parameters.append(PARAM_CLIENT_IP, it) }
                clientName?.let { parameters.append(PARAM_CLIENT_NAME, it) }
                advancedStatus?.let { parameters.append(PARAM_STATUS, it) }
                queryType?.let { parameters.append(PARAM_TYPE, it) }
                from?.let { parameters.append(PARAM_FROM, it.toString()) }
                until?.let { parameters.append(PARAM_UNTIL, it.toString()) }
            }
        }
    }

    override suspend fun fetchLogFilterSuggestions(
        connection: ConnectionEntity
    ): PiHoleApiResult<PiHoleLogSuggestionsResponseData> {
        return requestExecutor.execute(connection, QUERIE_SUGGESTIONS_ENDPOINT)
    }

    companion object {
        private const val QUERIE_SUGGESTIONS_ENDPOINT = "/queries/suggestions"
        private const val QUERIES_ENDPOINT = "/queries"
        private const val PARAM_LENGTH = "length"
        private const val PARAM_STATUS = "status"
        private const val PARAM_DOMAIN = "domain"
        private const val PARAM_CLIENT_IP = "client_ip"
        private const val PARAM_CLIENT_NAME = "client_name"
        private const val PARAM_TYPE = "type"
        private const val PARAM_FROM = "from"
        private const val PARAM_UNTIL = "until"
    }
}
