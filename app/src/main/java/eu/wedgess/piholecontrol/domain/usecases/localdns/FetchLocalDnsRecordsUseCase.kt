package eu.wedgess.piholecontrol.domain.usecases.localdns

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LocalDnsRecordEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.LocalDnsRepository
import eu.wedgess.piholecontrol.domain.usecases.RefreshSignals
import javax.inject.Inject

class FetchLocalDnsRecordsUseCase @Inject constructor(
    private val localDnsRepository: LocalDnsRepository,
    private val authRepository: AuthRepository,
    private val signals: RefreshSignals
) {
    /**
     * @param isRetry whether the user asked for this. Only then is a refused password sent again, and other data that
     * waits after a failure is read again too.
     */
    suspend operator fun invoke(connection: ConnectionEntity, isRetry: Boolean): Result<List<LocalDnsRecordEntity>> {
        if (isRetry) {
            authRepository.allowSignInAgain(connection.id)
            signals.addUserRetry()
        }
        return localDnsRepository.fetchLocalDnsRecords(connection)
    }
}
