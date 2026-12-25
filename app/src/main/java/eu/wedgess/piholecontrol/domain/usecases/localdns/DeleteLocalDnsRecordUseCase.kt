package eu.wedgess.piholecontrol.domain.usecases.localdns

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.ModifyLocalDnsRecordResponseEntity
import eu.wedgess.piholecontrol.domain.repository.LocalDnsRepository
import javax.inject.Inject

class DeleteLocalDnsRecordUseCase @Inject constructor(
    private val localDnsRepository: LocalDnsRepository
) {
    suspend operator fun invoke(
        connection: ConnectionEntity,
        value: String
    ): Result<ModifyLocalDnsRecordResponseEntity> = localDnsRepository.deleteLocalDnsRecord(connection, value)
}
