package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.api.GroupApiService
import eu.wedgess.piholecontrol.data.mappers.toGroupEntity
import eu.wedgess.piholecontrol.data.model.requests.PiHoleGroupRequestData
import eu.wedgess.piholecontrol.data.utils.fitsInPathSegment
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.model.GroupInput
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ListChanged
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.NotFound
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.UnexpectedAnswer
import eu.wedgess.piholecontrol.domain.repository.GroupRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import eu.wedgess.piholecontrol.utils.extensions.resultOf
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * A Pi-hole addresses a group by its name, which anyone with access to it can change. So a group is read again before
 * it is changed or deleted, and nothing is sent when it was renamed, removed or edited by then.
 *
 * This narrows the window for losing someone else's change, and does not close it: the Pi-hole has no conditional
 * write, so what happens between that read and the write is not seen.
 */
class GroupRepositoryImpl @Inject constructor(
    val api: GroupApiService,
    val dispatcherProvider: DispatcherProvider
) : GroupRepository {

    override suspend fun fetchAllGroups(connection: ConnectionEntity): Result<List<GroupEntity>> =
        withContext(dispatcherProvider.io) {
            api.fetchAllGroups(connection)
                .mapCatching { response -> response.groups.map { it.toGroupEntity() } }
        }

    override suspend fun addGroup(connection: ConnectionEntity, input: GroupInput): Result<Unit> =
        withContext(dispatcherProvider.io) {
            resultOf {
                api.addGroup(connection, input.toRequest())
                    .getOrElse { throw it.asRefusal() }
                    .requireAccepted()
            }
        }

    override suspend fun updateGroup(
        connection: ConnectionEntity,
        original: GroupEntity,
        input: GroupInput
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        resultOf {
            // Changing a group that does not exist would create it.
            requireUnchanged(connection, original)
            api.updateGroup(connection, original.name, input.toRequest())
                .getOrElse { throw it.asRefusal() }
                .requireAccepted()
            confirmChange(connection, original.id, input)
        }
    }

    override suspend fun deleteGroup(connection: ConnectionEntity, group: GroupEntity): Result<Unit> =
        withContext(dispatcherProvider.io) {
            resultOf {
                requireUnchanged(connection, group)
                api.deleteGroup(connection, group.name).getOrThrow()
            }
        }

    private suspend fun requireUnchanged(connection: ConnectionEntity, seen: GroupEntity) {
        val stored = fetchAllGroups(connection).getOrThrow().find { it.id == seen.id } ?: throw NotFound()
        val isEdited = stored.comment != seen.comment || stored.enabled != seen.enabled
        if (stored.name != seen.name || isEdited || !seen.name.fitsInPathSegment()) throw ListChanged()
    }

    /** Pi-hole 6.0 answers a rename without the group, so the group is read again on every version. */
    private suspend fun confirmChange(connection: ConnectionEntity, id: Int, input: GroupInput) {
        val stored = fetchAllGroups(connection).getOrElse { throw unconfirmed(it) }.find { it.id == id }
        if (stored?.name != input.name || stored.enabled != input.enabled) throw unconfirmed()
    }

    private fun unconfirmed(cause: Throwable? = null) =
        UnexpectedAnswer("The Pi-hole did not confirm the change of this group.", cause, isAboutChange = true)

    private fun GroupInput.toRequest() = PiHoleGroupRequestData(name, comment, enabled)
}
