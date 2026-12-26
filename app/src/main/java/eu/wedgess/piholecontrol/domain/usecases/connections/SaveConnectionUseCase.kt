package eu.wedgess.piholecontrol.domain.usecases.connections

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ConnectionNotSaved
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Saves a new or edited connection, but only after a Pi-hole answered there and accepted the credentials.
 *
 * Exactly the connection that was tested is saved. Until then the saved one, its session and its requests stay as they
 * are. An edit that changes only the name needs no test.
 *
 * Taking trust in a certificate back needs none either: the server would fail that test, and what the user wants to
 * stop accepting would stay accepted. The session is dropped, so nothing is sent before the normal check has passed.
 */
class SaveConnectionUseCase @Inject constructor(
    private val connectionRepository: ConnectionRepository,
    private val authRepository: AuthRepository
) {
    /**
     * @param original the saved connection that was edited, or null for a new one.
     * @param onSaved called as soon as the connection is written, also when the caller cancelled a moment before:
     * from then on there is nothing left to cancel.
     */
    suspend operator fun invoke(
        original: ConnectionEntity?,
        candidate: ConnectionEntity,
        onSaved: () -> Unit
    ): Result<Unit> = when {
        original == null -> authRepository.signInToCandidate(candidate) { sessionId ->
            connectionRepository.insert(candidate, sessionId).whenSaved(onSaved)
        }
        original.hasSameAccessAs(candidate) -> withContext(NonCancellable) {
            connectionRepository.rename(original, candidate.name).whenSaved {
                // Saving is also how a user says "try again" after a refused password that is right again.
                authRepository.allowSignInAgain(original.id)
                onSaved()
            }
        }
        candidate.onlyWithdrawsTrustFrom(original) -> withContext(NonCancellable) {
            connectionRepository.replace(original, candidate, sessionId = "").whenSaved(onSaved)
        }
        else -> authRepository.signInToCandidate(candidate) { sessionId ->
            connectionRepository.replace(original, candidate, sessionId).whenSaved(onSaved)
        }
    }

    /** A failure to write is told apart from a failed test. What already says why it was not written stays as it is. */
    private fun Result<Unit>.whenSaved(onSaved: () -> Unit): Result<Unit> = fold(
        onSuccess = { Result.success(onSaved()) },
        onFailure = { Result.failure(it as? PiHoleRequestException ?: ConnectionNotSaved(it)) }
    )
}
