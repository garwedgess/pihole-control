package eu.wedgess.piholecontrol.domain.usecases.lists

import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.AdlistInput
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.AdlistRepository
import javax.inject.Inject

class UpdateListUseCase @Inject constructor(
    private val adlistRepository: AdlistRepository
) {
    suspend operator fun invoke(
        connection: ConnectionEntity,
        original: AdlistEntity,
        input: AdlistInput
    ): Result<Unit> =
        adlistRepository.updateList(connection, original, input)
}
