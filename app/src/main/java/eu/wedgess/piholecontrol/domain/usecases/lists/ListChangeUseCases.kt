package eu.wedgess.piholecontrol.domain.usecases.lists

import javax.inject.Inject

/** What can be done to the lists of a Pi-hole, for a screen that does all of it. */
class ListChangeUseCases @Inject constructor(
    val add: AddListUseCase,
    val update: UpdateListUseCase,
    val delete: DeleteListUseCase
)
