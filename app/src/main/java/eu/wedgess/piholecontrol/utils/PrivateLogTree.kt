package eu.wedgess.piholecontrol.utils

import timber.log.Timber
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Writes to the system log without the messages of exceptions. Network and parsing errors quote URLs and response
 * bodies, which hold session ids, DNS queries and client names. The types and stack frames stay.
 */
class PrivateLogTree(private val minimumPriority: Int) : Timber.DebugTree() {

    override fun isLoggable(tag: String?, priority: Int): Boolean = priority >= minimumPriority

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        super.log(priority, tag, if (t == null) message else message.withoutDetailsOf(t), null)
    }

    /** Timber has already appended the full stack trace to the message. */
    private fun String.withoutDetailsOf(error: Throwable): String {
        val stackTrace = StringWriter().also { error.printStackTrace(PrintWriter(it, true)) }.toString()
        val ownMessage = if (endsWith(stackTrace)) removeSuffix(stackTrace) else ""
        return ownMessage + error.typesAndFrames()
    }

    private fun Throwable.typesAndFrames(): String =
        generateSequence(this) { it.cause }
            .take(MAX_CAUSES)
            .joinToString(separator = "\nCaused by: ") { error ->
                error.stackTrace.joinToString(separator = "", prefix = error.javaClass.name) { "\n\tat $it" }
            }

    private companion object {
        const val MAX_CAUSES = 5
    }
}
