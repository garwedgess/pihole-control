package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.responses.PiHoleApiResult
import eu.wedgess.piholecontrol.data.model.responses.PiHoleClientsOverTimeResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleOverTimeResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleSummaryResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import javax.inject.Inject

class DashboardApiServiceImpl @Inject constructor(
    private val requestExecutor: PiHoleRequestExecutor
) : DashboardApiService {

    override suspend fun fetchStatusSummary(
        connection: ConnectionEntity
    ): PiHoleApiResult<PiHoleSummaryResponseData> {
        return requestExecutor.execute(connection, SUMMARY_ENDPOINT)
    }

    override suspend fun fetchOverTimeData10Minutes(
        connection: ConnectionEntity
    ): PiHoleApiResult<PiHoleOverTimeResponseData> {
        return requestExecutor.execute(connection, OVERTIME_DATA_ENDPOINT)
    }

    override suspend fun fetchOverTimeDataClients(
        connection: ConnectionEntity
    ): PiHoleApiResult<PiHoleClientsOverTimeResponseData> {
        return requestExecutor.execute(connection, CLIENTS_OVERTIME_DATA_ENDPOINT)
    }

    companion object {
        private const val SUMMARY_ENDPOINT = "/stats/summary"
        private const val OVERTIME_DATA_ENDPOINT = "/history"
        private const val CLIENTS_OVERTIME_DATA_ENDPOINT = "/history/clients"
    }
}
