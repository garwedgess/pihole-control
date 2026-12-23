package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.responses.PiHoleApiResult
import eu.wedgess.piholecontrol.data.model.responses.PiHoleDiagnosisMessagesResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.http.HttpMethod
import javax.inject.Inject

class DiagnosisApiServiceImpl @Inject constructor(
    private val requestExecutor: PiHoleRequestExecutor
) : DiagnosisApiService {

    override suspend fun fetchDiagnosisMessages(
        connection: ConnectionEntity
    ): PiHoleApiResult<PiHoleDiagnosisMessagesResponseData> {
        return requestExecutor.execute(connection, DIAGNOSIS_MESSAGES_ENDPOINT)
    }

    override suspend fun dismissDiagnosisMessages(
        connection: ConnectionEntity,
        ids: List<Int>
    ): PiHoleApiResult<Unit> {
        return requestExecutor.execute(connection, "$DIAGNOSIS_MESSAGES_ENDPOINT/${ids.joinToString(",")}") {
            method = HttpMethod.Delete
        }
    }

    companion object {
        private const val DIAGNOSIS_MESSAGES_ENDPOINT = "/info/messages"
    }
}
