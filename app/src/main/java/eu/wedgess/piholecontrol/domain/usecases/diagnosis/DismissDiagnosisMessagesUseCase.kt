package eu.wedgess.piholecontrol.domain.usecases.diagnosis

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.DiagnosisRepository
import javax.inject.Inject

class DismissDiagnosisMessagesUseCase @Inject constructor(
    private val diagnosisRepository: DiagnosisRepository
) {
    suspend operator fun invoke(connection: ConnectionEntity, ids: List<Int>): Result<Unit> =
        diagnosisRepository.dismissDiagnosisMessages(connection, ids)
}
