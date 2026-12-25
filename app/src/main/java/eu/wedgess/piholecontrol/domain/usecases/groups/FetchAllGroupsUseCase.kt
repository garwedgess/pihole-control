package eu.wedgess.piholecontrol.domain.usecases.groups

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.repository.GroupRepository
import javax.inject.Inject

/** Group ids mean something only on the Pi-hole they come from, so the caller says which one that is. */
class FetchAllGroupsUseCase @Inject constructor(
    private val groupsRepository: GroupRepository
) {
    suspend operator fun invoke(connection: ConnectionEntity): Result<List<GroupEntity>> =
        groupsRepository.fetchAllGroups(connection)
}
