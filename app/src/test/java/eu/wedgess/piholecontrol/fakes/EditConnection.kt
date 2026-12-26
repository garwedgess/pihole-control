package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository

/** Stores an edit without testing it, for tests about what happens to requests that are running at that moment. */
suspend fun ConnectionRepository.edit(connection: ConnectionEntity) {
    val original = fetchById(connection.id).getOrThrow()
    if (original.hasSameAccessAs(connection)) {
        rename(original, connection.name).getOrThrow()
    } else {
        replace(original, connection, sessionId = "").getOrThrow()
    }
}
