package eu.wedgess.piholecontrol.domain.usecases.app

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class DisableAdBlockingUseCase @Inject constructor(private val repository: StatusRepository) {
    suspend operator fun invoke(
        connection: ConnectionEntity,
        duration: Duration
    ): Result<StatusEntity> {
        // Pi-hole counts in whole seconds and reads 0 as "never enable again".
        if (duration < 1.seconds) {
            return Result.failure(IllegalArgumentException("Blocking cannot be disabled for less than a second"))
        }
        return repository.disableAdBlocking(connection, duration)
    }
}
