package eu.wedgess.piholecontrol.domain.usecases.groups

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.model.GroupInput
import eu.wedgess.piholecontrol.domain.repository.GroupRepository
import javax.inject.Inject

class UpdateGroupUseCase @Inject constructor(
    private val groupRepository: GroupRepository
) {
    suspend operator fun invoke(connection: ConnectionEntity, original: GroupEntity, input: GroupInput): Result<Unit> =
        groupRepository.updateGroup(connection, original, input)
}
