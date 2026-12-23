package eu.wedgess.piholecontrol.domain.usecases.diagnosis

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DiagnosisMessageEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.DiagnosisRepository
import javax.inject.Inject

class FetchDiagnosisMessagesUseCase @Inject constructor(
    private val diagnosisRepository: DiagnosisRepository,
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(connection: ConnectionEntity): Result<List<DiagnosisMessageEntity>> {
        authRepository.allowSignInAgain(connection.id)
        return diagnosisRepository.fetchDiagnosisMessages(connection)
    }
}
