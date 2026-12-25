package eu.wedgess.piholecontrol.domain.usecases.localdns

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.ModifyLocalDnsRecordResponseEntity
import eu.wedgess.piholecontrol.domain.repository.LocalDnsRepository
import javax.inject.Inject

class AddLocalDnsRecordUseCase @Inject constructor(
    private val localDnsRepository: LocalDnsRepository
) {
    suspend operator fun invoke(
        connection: ConnectionEntity,
        ipAddress: String,
        domain: String
    ): Result<ModifyLocalDnsRecordResponseEntity> =
        localDnsRepository.addLocalDnsRecord(connection, ipAddress = ipAddress, domain = domain)
}
