package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.api.AdlistApiService
import eu.wedgess.piholecontrol.data.mappers.apiName
import eu.wedgess.piholecontrol.data.mappers.toAdlistEntity
import eu.wedgess.piholecontrol.data.model.requests.PiHoleAdlistRequestData
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.data.utils.fitsInPathSegment
import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.AdlistInput
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ListChanged
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ListGroupsNotSaved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.NotFound
import eu.wedgess.piholecontrol.domain.repository.AdlistRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import kotlinx.coroutines.withContext

class AdlistRepositoryImpl(
    private val api: AdlistApiService,
    private val dispatcherProvider: DispatcherProvider
) : AdlistRepository {

    override suspend fun fetchLists(connection: ConnectionEntity): Result<List<AdlistEntity>> =
        withContext(dispatcherProvider.io) {
            api.fetchLists(connection).mapCatching { response -> response.lists.map { it.toAdlistEntity() } }
        }

    override suspend fun addList(
        connection: ConnectionEntity,
        type: AdlistType,
        address: String,
        input: AdlistInput
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            val request = PiHoleAdlistRequestData(address, input.comment, input.groups.orEmpty(), input.enabled)
            api.addList(connection, type.apiName, request)
                .getOrElse { failure -> throw whatHappened(failure) { find(connection, type, address) != null } }
                .requireAccepted()
        }
    }

    /**
     * The list is read first. Its groups are kept unless others were chosen. A list that was removed, removed and
     * added again, or edited by someone else by then is left alone. What happens between that read and the write is
     * not seen: the Pi-hole has no conditional write, so a list removed just then is created again.
     */
    override suspend fun updateList(
        connection: ConnectionEntity,
        original: AdlistEntity,
        input: AdlistInput
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            val stored = requireSameList(connection, original)
            if (stored.isEditedSince(original, areGroupsChosen = input.groups != null)) throw ListChanged()
            val request = PiHoleAdlistRequestData(
                comment = input.comment,
                groups = input.groups ?: stored.groups,
                enabled = input.enabled
            )
            api.updateList(connection, stored.address, stored.type.apiName, request)
                .getOrElse { failure ->
                    throw whatHappened(failure) {
                        // Only something that differs from before shows that anything was saved.
                        val saved = find(connection, stored.type, stored.address)
                        saved?.comment == input.comment &&
                            saved.enabled == input.enabled &&
                            saved.isEditedSince(stored, areGroupsChosen = true)
                    }
                }
                .requireAccepted()
        }
    }

    override suspend fun deleteList(connection: ConnectionEntity, list: AdlistEntity): Result<Unit> =
        withContext(dispatcherProvider.io) {
            resultOf {
                if (requireSameList(connection, list).isEditedSince(list, areGroupsChosen = true)) throw ListChanged()
                api.deleteList(connection, list.address, list.type.apiName).getOrThrow()
            }
        }

    private suspend fun requireSameList(connection: ConnectionEntity, list: AdlistEntity): AdlistEntity {
        val stored = find(connection, list.type, list.address) ?: throw NotFound()
        if (stored.id != list.id || !list.address.fitsInPathSegment()) throw ListChanged()
        return stored
    }

    private fun AdlistEntity.isEditedSince(seen: AdlistEntity, areGroupsChosen: Boolean): Boolean =
        comment != seen.comment || enabled != seen.enabled || areGroupsChosen && groups.toSet() != seen.groups.toSet()

    private suspend fun find(connection: ConnectionEntity, type: AdlistType, address: String): AdlistEntity? =
        fetchLists(connection).getOrThrow().find { it.type == type && it.address == address }

    /**
     * A Pi-hole saves a list and then its groups. When its database fails, the list may be saved all the same, so it
     * is read to see. When it cannot be read either, nothing is claimed.
     */
    private suspend fun whatHappened(failure: Throwable, isSaved: suspend () -> Boolean): Throwable {
        val refusal = failure.asRefusal()
        val key = (refusal as? ApiErrorThrowable)?.apiErrorResponse?.serverError?.error?.key
        if (key != DATABASE_ERROR) return refusal
        return if (resultOf { isSaved() }.getOrDefault(false)) ListGroupsNotSaved(failure) else refusal
    }

    private companion object {
        const val DATABASE_ERROR = "database_error"
    }
}
