package eu.wedgess.piholecontrol.domain.usecases.lists

import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AdlistRepository
import javax.inject.Inject

class DeleteListUseCase @Inject constructor(
    private val adlistRepository: AdlistRepository
) {
    suspend operator fun invoke(connection: ConnectionEntity, list: AdlistEntity): Result<Unit> =
        adlistRepository.deleteList(connection, list)
}
