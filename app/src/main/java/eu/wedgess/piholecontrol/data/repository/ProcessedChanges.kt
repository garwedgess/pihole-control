package eu.wedgess.piholecontrol.data.repository

import eu.wedgess.piholecontrol.data.model.responses.PiHoleProcessedResponseData
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.AlreadyExists
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ChangeRefused

/**
 * How a Pi-hole says that a name or address is taken: 6.0 passes its database's words on, later versions replace them.
 */
private val TAKEN = listOf("UNIQUE constraint failed", "already present")

private fun String.saysTaken() = TAKEN.any { it in this }

/** A Pi-hole can answer 200 or 201 and still list the item as refused. */
internal fun PiHoleProcessedResponseData.requireAccepted() {
    if (processed.errors.any { it.error.saysTaken() }) throw AlreadyExists()
    if (processed.errors.isNotEmpty() || processed.success.isEmpty()) {
        throw ChangeRefused(processed.errors.joinToString("\n") { "${it.item}: ${it.error}" })
    }
}

/** Pi-hole 6.0 names a taken name in its answer to the change. Later versions answer with an error. */
internal fun Throwable.asRefusal(): Throwable {
    val hint = (this as? ApiErrorThrowable)?.apiErrorResponse?.serverError?.error?.hint
    return if (hint?.saysTaken() == true) AlreadyExists(this) else this
}
