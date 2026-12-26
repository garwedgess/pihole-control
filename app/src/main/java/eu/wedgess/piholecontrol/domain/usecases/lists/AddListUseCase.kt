package eu.wedgess.piholecontrol.domain.usecases.lists

import eu.wedgess.piholecontrol.domain.model.AdlistInput
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AdlistRepository
import javax.inject.Inject

class AddListUseCase @Inject constructor(
    private val adlistRepository: AdlistRepository
) {
    suspend operator fun invoke(
        connection: ConnectionEntity,
        type: AdlistType,
        address: String,
        input: AdlistInput
    ): Result<Unit> = adlistRepository.addList(connection, type, address, input)
}
