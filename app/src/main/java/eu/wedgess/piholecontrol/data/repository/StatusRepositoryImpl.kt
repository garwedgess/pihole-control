package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.api.StatusApiService
import eu.wedgess.piholecontrol.data.mappers.toStatusEntity
import eu.wedgess.piholecontrol.data.model.enums.PiHoleStatus
import eu.wedgess.piholecontrol.data.model.responses.PiHoleStatusResponseData
import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.UnexpectedAnswer
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class StatusRepositoryImpl(
    private val statusApiService: StatusApiService,
    private val dispatcherProvider: DispatcherProvider
) : StatusRepository {

    override suspend fun fetchStatus(activeConnection: ConnectionEntity): Result<BlockingStatus> =
        withContext(dispatcherProvider.io) {
            statusApiService.fetchStatus(activeConnection).mapCatching { response ->
                BlockingStatus(
                    status = response.toStatusEntity(),
                    timeLeft = response.timer?.takeIf { it > 0 }?.seconds
                )
            }
        }

    override suspend fun enableAdBlocking(activeConnection: ConnectionEntity): Result<StatusEntity> =
        withContext(dispatcherProvider.io) {
            statusApiService.enableAdBlocking(activeConnection).mapCatching {
                it.toStatusEntity()
            }
        }

    override suspend fun disableAdBlocking(
        activeConnection: ConnectionEntity,
        duration: Duration
    ): Result<StatusEntity> = withContext(dispatcherProvider.io) {
        statusApiService.disableAdBlocking(activeConnection, duration).mapCatching {
            it.toStatusEntity()
        }
    }

    override suspend fun isInEffect(connection: ConnectionEntity, change: BlockingChange): Result<Boolean> =
        withContext(dispatcherProvider.io) {
            statusApiService.fetchStatus(connection).mapCatching { it.shows(change) }
        }

    /** A timer that has more time left than was asked for belongs to another change. */
    private fun PiHoleStatusResponseData.shows(change: BlockingChange): Boolean {
        if (blocking != PiHoleStatus.ENABLED && blocking != PiHoleStatus.DISABLED) {
            throw UnexpectedAnswer("The Pi-hole does not know whether it blocks.")
        }
        return when (change) {
            BlockingChange.Enable -> blocking == PiHoleStatus.ENABLED
            is BlockingChange.Disable -> {
                val timeLeft = timer?.seconds ?: Duration.INFINITE
                val hasExpectedTimer =
                    timeLeft.isInfinite() == change.duration.isInfinite() && timeLeft <= change.duration
                blocking == PiHoleStatus.DISABLED && hasExpectedTimer
            }
        }
    }
}
