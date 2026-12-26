package eu.wedgess.piholecontrol.domain.usecases.groups

import javax.inject.Inject

/** What can be done to the groups of a Pi-hole, for a screen that does all of it. */
class GroupChangeUseCases @Inject constructor(
    val add: AddGroupUseCase,
    val update: UpdateGroupUseCase,
    val delete: DeleteGroupUseCase
)
