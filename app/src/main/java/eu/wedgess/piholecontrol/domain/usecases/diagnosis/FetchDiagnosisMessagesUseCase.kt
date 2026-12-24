package eu.wedgess.piholecontrol.domain.usecases.diagnosis

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DiagnosisMessageEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.DiagnosisRepository
import eu.wedgess.piholecontrol.domain.usecases.RefreshSignals
import javax.inject.Inject

class FetchDiagnosisMessagesUseCase @Inject constructor(
    private val diagnosisRepository: DiagnosisRepository,
    private val authRepository: AuthRepository,
    private val signals: RefreshSignals
) {
    /**
     * @param isRetry whether the user asked for this. Only then is a refused password sent again, and other data that
     * waits after a failure is read again too.
     */
    suspend operator fun invoke(connection: ConnectionEntity, isRetry: Boolean): Result<List<DiagnosisMessageEntity>> {
        if (isRetry) {
            authRepository.allowSignInAgain(connection.id)
            signals.addUserRetry()
        }
        return diagnosisRepository.fetchDiagnosisMessages(connection)
    }
}
