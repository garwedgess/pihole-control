package eu.wedgess.piholecontrol.domain.usecases.groups

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.repository.AuthRepository
import eu.wedgess.piholecontrol.domain.repository.GroupRepository
import eu.wedgess.piholecontrol.domain.usecases.RefreshSignals
import javax.inject.Inject

class FetchManagedGroupsUseCase @Inject constructor(
    private val groupRepository: GroupRepository,
    private val authRepository: AuthRepository,
    private val signals: RefreshSignals
) {
    /**
     * @param isRetry whether the user asked for this. Only then is a refused password sent again, and other data that
     * waits after a failure is read again too.
     */
    suspend operator fun invoke(connection: ConnectionEntity, isRetry: Boolean): Result<List<GroupEntity>> {
        if (isRetry) {
            authRepository.allowSignInAgain(connection.id)
            signals.addUserRetry()
        }
        return groupRepository.fetchAllGroups(connection)
    }
}
