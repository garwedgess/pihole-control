package eu.wedgess.piholecontrol.domain.usecases.localdns

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LocalDnsRecordUpdateEntity
import eu.wedgess.piholecontrol.domain.model.ModifyLocalDnsRecordResponseEntity
import eu.wedgess.piholecontrol.domain.repository.LocalDnsRepository
import javax.inject.Inject

class UpdateLocalDnsRecordUseCase @Inject constructor(
    private val localDnsRepository: LocalDnsRepository
) {
    suspend operator fun invoke(
        connection: ConnectionEntity,
        update: LocalDnsRecordUpdateEntity
    ): Result<ModifyLocalDnsRecordResponseEntity> = localDnsRepository.updateLocalDnsRecord(connection, update)
}
