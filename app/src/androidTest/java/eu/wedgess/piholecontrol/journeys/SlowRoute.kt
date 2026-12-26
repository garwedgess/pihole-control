package eu.wedgess.piholecontrol.journeys

import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * A way to a Pi-hole, on the device itself, that can hold requests back before passing them on. A Pi-hole on the same
 * machine answers before a screen has closed, which would hide what happens to a change that takes longer.
 */
class SlowRoute(private val host: String, private val port: Int) : Closeable {

    @Volatile
    var delayMillis = 0L

    /** How many requests that change something have arrived here, whether or not they have been passed on. */
    val changesReceived = AtomicInteger()

    private val server = ServerSocket(0, BACKLOG, InetAddress.getByName(ADDRESS))
    private val sockets = CopyOnWriteArrayList<Socket>()
    val localPort: Int get() = server.localPort

    init {
        thread(isDaemon = true) {
            untilClosed {
                while (true) {
                    val app = server.accept()
                    val piHole = Socket(host, port)
                    sockets += listOf(app, piHole)
                    pass(app, piHole) { received ->
                        if (CHANGES.any(received::startsWith)) changesReceived.incrementAndGet()
                        delayMillis
                    }
                    pass(piHole, app) { 0L }
                }
            }
        }
    }

    private fun pass(from: Socket, to: Socket, delayFor: (received: String) -> Long) {
        thread(isDaemon = true) {
            untilClosed {
                val buffer = ByteArray(BUFFER)
                while (true) {
                    val length = from.getInputStream().read(buffer)
                    if (length < 0) break
                    Thread.sleep(delayFor(String(buffer, 0, length, Charsets.ISO_8859_1)))
                    to.getOutputStream().write(buffer, 0, length)
                }
                to.shutdownOutput()
            }
        }
    }

    /** A closed socket is how both loops end. */
    private fun untilClosed(work: () -> Unit) {
        try {
            work()
        } catch (ignored: IOException) {
            sockets.forEach { if (it.isClosed) sockets.remove(it) }
        }
    }

    override fun close() {
        server.close()
        sockets.forEach { it.close() }
    }

    companion object {
        const val ADDRESS = "127.0.0.1"
        private const val BACKLOG = 16
        private const val BUFFER = 8192
        private val CHANGES = listOf("PUT ", "DELETE ")
    }
}
