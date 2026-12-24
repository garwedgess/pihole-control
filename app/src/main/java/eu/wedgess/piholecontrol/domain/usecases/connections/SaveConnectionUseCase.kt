package eu.wedgess.piholecontrol.domain.usecases.connections

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import javax.inject.Inject

/**
 * Saves a new or edited connection, but only after a Pi-hole answered there and accepted the credentials.
 *
 * Exactly the connection that was tested is saved. Until then the saved one, its session and its requests stay as they
 * are. An edit that changes only the name needs no test.
 */
class SaveConnectionUseCase @Inject constructor(
    private val connectionRepository: ConnectionRepository,
    private val authRepository: AuthRepository
) {
    /** @param original the saved connection that was edited, or null for a new one. */
    suspend operator fun invoke(original: ConnectionEntity?, candidate: ConnectionEntity): Result<Unit> = when {
        original == null -> authRepository.signInToCandidate(candidate) { sessionId ->
            connectionRepository.insert(candidate, sessionId)
        }
        original.hasSameAccessAs(candidate) -> connectionRepository.rename(original, candidate.name)
        else -> authRepository.signInToCandidate(candidate) { sessionId ->
            connectionRepository.replace(original, candidate, sessionId)
        }
    }
}
