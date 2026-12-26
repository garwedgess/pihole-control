package eu.wedgess.piholecontrol.fakes

import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

private const val PATIENCE_MILLIS = 5_000

/**
 * A real TLS server that keeps every byte of application data it receives, also of a request that never ends.
 * Its certificate can be replaced while it runs, as when a Pi-hole makes a new one.
 */
class RecordingTlsServer(certificate: HeldCertificate, vararg intermediates: HeldCertificate) : AutoCloseable {

    private val listener = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val received = ByteArrayOutputStream()
    private val sockets = mutableListOf<Socket>()
    private val handlers = mutableListOf<Thread>()

    @Volatile
    private var context: SSLContext = contextFor(certificate, *intermediates)

    @Volatile
    var closesAfterAnswer = false

    /** The answer to every request, without its status line. */
    @Volatile
    var redirectTo: String? = null

    @Volatile
    var stopsListeningAfterHandshake = false

    /** Used from the second connection after this is set. */
    @Volatile
    private var nextContext: SSLContext? = null

    val port: Int get() = listener.localPort

    private val acceptor: Thread

    init {
        acceptor = thread(isDaemon = true) {
            while (!listener.isClosed) {
                val socket = runCatching { listener.accept() }.getOrNull() ?: break
                // Closed by the thread that accepts, so that no accept is waiting that could still let one more in.
                // And before the handshake ends for the client, so that its next connection finds nobody.
                if (stopsListeningAfterHandshake) listener.close()
                synchronized(sockets) {
                    sockets += socket
                    handlers += thread(isDaemon = true) { runCatching { serve(socket) } }
                }
            }
        }
    }

    fun replaceCertificate(certificate: HeldCertificate, vararg intermediates: HeldCertificate) {
        context = contextFor(certificate, *intermediates)
    }

    fun replaceCertificateAfterNextConnection(certificate: HeldCertificate) {
        nextContext = contextFor(certificate)
    }

    /** Everything received so far, once no connection is still being read. */
    fun received(): String {
        val running = synchronized(sockets) { handlers.toList() }
        running.forEach { it.join(TimeUnit.MILLISECONDS.toMillis(SETTLE_MILLIS)) }
        return synchronized(received) { received.toString(Charsets.ISO_8859_1.name()) }
    }

    private fun serve(socket: Socket) {
        socket.soTimeout = PATIENCE_MILLIS
        val current = context
        nextContext?.let {
            context = it
            nextContext = null
        }
        val tls = current.socketFactory.createSocket(
            socket,
            socket.inetAddress.hostAddress,
            socket.port,
            true
        ) as SSLSocket
        tls.useClientMode = false
        tls.use {
            tls.startHandshake()
            val input = tls.inputStream
            val buffer = ByteArray(4096)
            var request = ""
            while (true) {
                val count = input.read(buffer)
                if (count < 0) return
                synchronized(received) { received.write(buffer, 0, count) }
                request += String(buffer, 0, count, Charsets.ISO_8859_1)
                if (!request.isComplete()) continue
                request = ""
                tls.outputStream.write(answer().toByteArray())
                tls.outputStream.flush()
                if (closesAfterAnswer) return
            }
        }
    }

    private fun String.isComplete(): Boolean {
        val head = indexOf("\r\n\r\n")
        if (head < 0) return false
        val length = Regex("(?i)content-length: *(\\d+)").find(this)?.groupValues?.get(1)?.toInt() ?: 0
        return this.length >= head + 4 + length
    }

    private fun answer(): String {
        val status = redirectTo?.let { "307 Temporary Redirect\r\nLocation: $it" } ?: "200 OK"
        val connection = if (closesAfterAnswer) "close" else "keep-alive"
        return "HTTP/1.1 $status\r\nContent-Length: 2\r\nConnection: $connection\r\n\r\n{}"
    }

    /** Once this returns, nobody can connect any more. */
    override fun close() {
        listener.close()
        // A socket that a thread is still waiting on can accept one more connection after it was closed.
        acceptor.join(PATIENCE_MILLIS.toLong())
        synchronized(sockets) { sockets.forEach { runCatching { it.close() } } }
    }

    private fun contextFor(certificate: HeldCertificate, vararg intermediates: HeldCertificate): SSLContext =
        HandshakeCertificates.Builder()
            .heldCertificate(certificate, *intermediates.map { it.certificate }.toTypedArray())
            .build()
            .sslContext()

    private companion object {
        const val SETTLE_MILLIS = 300L
    }
}
