package eu.wedgess.piholecontrol.domain.usecases.localdns

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LocalDnsRecordEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.LocalDnsRepository
import javax.inject.Inject

class FetchLocalDnsRecordsUseCase @Inject constructor(
    private val localDnsRepository: LocalDnsRepository,
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(connection: ConnectionEntity): Result<List<LocalDnsRecordEntity>> {
        authRepository.allowSignInAgain(connection.id)
        return localDnsRepository.fetchLocalDnsRecords(connection)
    }
}
