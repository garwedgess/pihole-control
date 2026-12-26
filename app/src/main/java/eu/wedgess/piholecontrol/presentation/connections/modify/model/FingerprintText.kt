package eu.wedgess.piholecontrol.presentation.connections.modify.model

private const val PAIRS_PER_LINE = 8

/** As `openssl x509 -fingerprint -sha256` prints it, broken into lines that can be compared one by one. */
fun String.toFingerprintLines(): String = uppercase()
    .chunked(2)
    .chunked(PAIRS_PER_LINE)
    .joinToString("\n") { it.joinToString(":") }
