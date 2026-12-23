package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingChangeOutcome
import eu.wedgess.piholecontrol.domain.model.BlockingChangeResult
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.runningFold
import timber.log.Timber
import javax.inject.Inject

/**
 * Enables or disables blocking on the given Pi-holes, independently of each other and of the selected one.
 *
 * Emits the results so far, one for each target, whenever one of them is decided. Several run at once, so that a
 * Pi-hole that is switched off does not delay the others until it times out.
 */
class ChangeBlockingUseCase @Inject constructor(
    private val statusRepository: StatusRepository,
    private val authRepository: AuthRepository
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(
        targets: List<ConnectionEntity>,
        change: BlockingChange
    ): Flow<List<BlockingChangeResult>> = targets.asFlow()
        .flatMapMerge(MAX_REQUESTS_AT_ONCE) { target ->
            flow { emit(BlockingChangeResult(target, changeBlockingOn(target, change))) }
        }
        .runningFold(targets.map { BlockingChangeResult(it, BlockingChangeOutcome.InProgress) }) { results, decided ->
            results.map { if (it.connection.id == decided.connection.id) decided else it }
        }

    private suspend fun changeBlockingOn(target: ConnectionEntity, change: BlockingChange): BlockingChangeOutcome {
        authRepository.allowSignInAgain(target.id)
        val (requestedStatus, reportedStatus) = when (change) {
            BlockingChange.Enable -> StatusEntity.ENABLED to statusRepository.enableAdBlocking(target)
            is BlockingChange.Disable ->
                StatusEntity.DISABLED to statusRepository.disableAdBlocking(target, change.duration)
        }
        return reportedStatus.onFailure { Timber.e(it, "Failed to change blocking") }.fold(
            onSuccess = {
                when (it) {
                    requestedStatus -> BlockingChangeOutcome.Applied
                    StatusEntity.UNKNOWN -> BlockingChangeOutcome.Unknown
                    else -> BlockingChangeOutcome.Failed
                }
            },
            onFailure = { it.toOutcome() }
        )
    }

    private fun Throwable.toOutcome(): BlockingChangeOutcome = when (this) {
        is PiHoleRequestException.SignInRefused -> BlockingChangeOutcome.SignInRefused
        is PiHoleRequestException.ConnectionChanged -> BlockingChangeOutcome.NotAttempted
        is PiHoleRequestException.OutcomeUnknown,
        is PiHoleRequestException.UnexpectedAnswer -> BlockingChangeOutcome.Unknown
        else -> BlockingChangeOutcome.Failed
    }

    private companion object {
        const val MAX_REQUESTS_AT_ONCE = 4
    }
}
