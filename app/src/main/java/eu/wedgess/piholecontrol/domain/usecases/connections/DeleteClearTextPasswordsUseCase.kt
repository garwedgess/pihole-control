package eu.wedgess.piholecontrol.domain.usecases.connections

import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import java.util.UUID
import javax.inject.Inject

/** For a connection whose passwords of an earlier version could not be encrypted, and that the user wants gone. */
class DeleteClearTextPasswordsUseCase @Inject constructor(
    private val repository: ConnectionRepository
) {
    suspend operator fun invoke(id: UUID): Result<Unit> = repository.deleteClearTextPasswords(id)
}
