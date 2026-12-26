package eu.wedgess.piholecontrol.domain.model

private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".home.arpa", ".internal")

/** The name a Pi-hole gives itself. */
private const val PI_HOLE_NAME = "pi.hole"
private val PRIVATE_IPV4 = Regex("""(10|127)(\.\d{1,3}){3}|(192\.168|169\.254|172\.(1[6-9]|2\d|3[01]))(\.\d{1,3}){2}""")
private val PRIVATE_IPV6_PREFIXES = listOf("fc", "fd", "fe8", "fe9", "fea", "feb")

/**
 * Whether the address is one that is normally only reachable in a local network. It chooses the wording of a warning
 * and nothing else: no address is safe to send a password to without encryption.
 */
fun isLocalNetworkAddress(host: String): Boolean {
    val address = host.trim().removeSuffix(".").lowercase()
    return when {
        ':' in address -> address == "::1" || PRIVATE_IPV6_PREFIXES.any(address::startsWith)
        '.' !in address -> address.isNotEmpty()
        else -> address == PI_HOLE_NAME || PRIVATE_IPV4.matches(address) || LOCAL_SUFFIXES.any(address::endsWith)
    }
}
