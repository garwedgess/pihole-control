package eu.wedgess.piholecontrol.domain.usecases.lists

import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AdlistRepository
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.usecases.RefreshSignals
import javax.inject.Inject

class FetchListsUseCase @Inject constructor(
    private val adlistRepository: AdlistRepository,
    private val authRepository: AuthRepository,
    private val signals: RefreshSignals
) {
    /**
     * @param isRetry whether the user asked for this. Only then is a refused password sent again, and other data that
     * waits after a failure is read again too.
     */
    suspend operator fun invoke(connection: ConnectionEntity, isRetry: Boolean): Result<List<AdlistEntity>> {
        if (isRetry) {
            authRepository.allowSignInAgain(connection.id)
            signals.addUserRetry()
        }
        return adlistRepository.fetchLists(connection)
    }
}
