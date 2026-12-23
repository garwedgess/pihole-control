package eu.wedgess.piholecontrol.data.api

import eu.wedgess.piholecontrol.data.model.responses.PiHoleApiResult
import eu.wedgess.piholecontrol.data.model.responses.PiHoleLocalDnsResponseData
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.data.utils.toPathSegment
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.ktor.http.HttpMethod
import javax.inject.Inject

class LocalDnsApiServiceImpl @Inject constructor(
    private val requestExecutor: PiHoleRequestExecutor
) : LocalDnsApiService {

    override suspend fun fetchLocalDnsRecords(
        connection: ConnectionEntity
    ): PiHoleApiResult<PiHoleLocalDnsResponseData> {
        return requestExecutor.execute(connection, LOCAL_DNS_HOSTS_ENDPOINT)
    }

    override suspend fun addLocalDnsRecord(
        connection: ConnectionEntity,
        value: String
    ): PiHoleApiResult<Unit> {
        return requestExecutor.execute(connection, "$LOCAL_DNS_HOSTS_MODIFY_ENDPOINT/${value.toPathSegment()}") {
            method = HttpMethod.Put
        }
    }

    override suspend fun deleteLocalDnsRecord(
        connection: ConnectionEntity,
        value: String
    ): PiHoleApiResult<Unit> {
        return requestExecutor.execute(connection, "$LOCAL_DNS_HOSTS_MODIFY_ENDPOINT/${value.toPathSegment()}") {
            method = HttpMethod.Delete
        }
    }

    companion object {
        private const val LOCAL_DNS_HOSTS_ENDPOINT = "/config/dns/hosts"
        private const val LOCAL_DNS_HOSTS_MODIFY_ENDPOINT = "/config/dns%2Fhosts"
    }
}
