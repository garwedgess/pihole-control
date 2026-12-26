package eu.wedgess.piholecontrol.domain.usecases.groups

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.repository.GroupRepository
import javax.inject.Inject

class DeleteGroupUseCase @Inject constructor(
    private val groupRepository: GroupRepository
) {
    suspend operator fun invoke(connection: ConnectionEntity, group: GroupEntity): Result<Unit> =
        groupRepository.deleteGroup(connection, group)
}
