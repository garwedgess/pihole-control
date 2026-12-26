package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.api.LocalDnsApiService
import eu.wedgess.piholecontrol.data.mappers.formatLocalDnsRecordValue
import eu.wedgess.piholecontrol.data.mappers.toLocalDnsRecordEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LocalDnsRecordEntity
import eu.wedgess.piholecontrol.domain.model.LocalDnsRecordUpdateEntity
import eu.wedgess.piholecontrol.domain.model.ModifyLocalDnsRecordResponseEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ListChanged
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.NotFound
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OriginalNotRemoved
import eu.wedgess.piholecontrol.domain.repository.LocalDnsRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class LocalDnsRepositoryImpl(
    private val localDnsApiService: LocalDnsApiService,
    private val dispatcherProvider: DispatcherProvider
) : LocalDnsRepository {

    /** One replacement at a time on each Pi-hole, so that two of one record cannot both add theirs. */
    private val replacements = ConcurrentHashMap<UUID, Mutex>()

    override suspend fun fetchLocalDnsRecords(
        activeConnection: ConnectionEntity
    ): Result<List<LocalDnsRecordEntity>> = withContext(dispatcherProvider.io) {
        localDnsApiService.fetchLocalDnsRecords(activeConnection)
            .mapCatching { response ->
                // Pi-hole keeps a line that was entered twice, and deletes one at a time. It is one record here.
                response.config.dns.hosts.distinct()
                    .mapNotNull { it.toLocalDnsRecordEntity(activeConnection) }
                    .sortedWith(compareBy({ it.domain.lowercase() }, { it.ipAddress }))
            }
    }

    override suspend fun addLocalDnsRecord(
        activeConnection: ConnectionEntity,
        ipAddress: String,
        domain: String
    ): Result<ModifyLocalDnsRecordResponseEntity> = withContext(dispatcherProvider.io) {
        localDnsApiService.addLocalDnsRecord(
            connection = activeConnection,
            value = formatLocalDnsRecordValue(ipAddress, domain)
        ).mapCatching { successModifyLocalDnsRecordResponse() }
    }

    override suspend fun updateLocalDnsRecord(
        activeConnection: ConnectionEntity,
        update: LocalDnsRecordUpdateEntity
    ): Result<ModifyLocalDnsRecordResponseEntity> = withContext(dispatcherProvider.io) {
        val newValue = formatLocalDnsRecordValue(update.ipAddress, update.domain)
        if (update.originalValue == newValue) {
            Result.success(successModifyLocalDnsRecordResponse())
        } else {
            replacements.getOrPut(activeConnection.id) { Mutex() }.withLock {
                replaceLocalDnsRecord(
                    activeConnection = activeConnection,
                    originalValue = update.originalValue,
                    newValue = newValue
                )
            }
        }
    }

    override suspend fun deleteLocalDnsRecord(
        activeConnection: ConnectionEntity,
        value: String
    ): Result<ModifyLocalDnsRecordResponseEntity> = withContext(dispatcherProvider.io) {
        localDnsApiService.deleteLocalDnsRecord(
            connection = activeConnection,
            value = value
        ).mapCatching { successModifyLocalDnsRecordResponse() }
    }

    /**
     * The original is looked for first: when it is gone, adding the new record would leave the user with one they did
     * not mean to add beside what took its place. The Pi-hole has no conditional write, so a removal by someone else
     * between this read and the writes is not seen.
     */
    private suspend fun replaceLocalDnsRecord(
        activeConnection: ConnectionEntity,
        originalValue: String,
        newValue: String
    ): Result<ModifyLocalDnsRecordResponseEntity> = resultOf {
        val stored = localDnsApiService.fetchLocalDnsRecords(activeConnection).getOrThrow().config.dns.hosts
        if (originalValue !in stored) throw ListChanged()
        localDnsApiService.addLocalDnsRecord(connection = activeConnection, value = newValue).getOrThrow()
        // The new record exists, so leaving the screen must not keep the original as well.
        withContext(NonCancellable) {
            localDnsApiService.deleteLocalDnsRecord(connection = activeConnection, value = originalValue)
        }.onFailure { if (it !is NotFound) throw OriginalNotRemoved(it) }
        successModifyLocalDnsRecordResponse()
    }

    private fun successModifyLocalDnsRecordResponse() = ModifyLocalDnsRecordResponseEntity(
        success = true,
        message = null
    )
}
