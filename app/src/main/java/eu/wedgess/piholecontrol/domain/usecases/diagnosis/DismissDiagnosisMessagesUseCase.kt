package eu.wedgess.piholecontrol.domain.usecases.diagnosis

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ListChanged
import eu.wedgess.piholecontrol.domain.repository.DiagnosisRepository
import javax.inject.Inject

/**
 * A Pi-hole numbers its messages anew, so a number from an older list can mean another message by now. The messages
 * are read again, and nothing is dismissed unless each number still has the text that the user saw. A renumbering
 * between that read and the request cannot be ruled out: the Pi-hole takes only numbers.
 */
class DismissDiagnosisMessagesUseCase @Inject constructor(
    private val diagnosisRepository: DiagnosisRepository
) {
    suspend operator fun invoke(connection: ConnectionEntity, seenTexts: Map<Int, String>): Result<Unit> {
        val current = diagnosisRepository.fetchDiagnosisMessages(connection)
            .getOrElse { return Result.failure(it) }
            .associate { it.id to it.plain }
        return if (seenTexts.all { (id, text) -> current[id] == text }) {
            diagnosisRepository.dismissDiagnosisMessages(connection, seenTexts.keys.toList())
        } else {
            Result.failure(ListChanged())
        }
    }
}
