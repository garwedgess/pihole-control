package eu.wedgess.piholecontrol.domain.model

import io.ktor.http.URLProtocol
import okhttp3.HttpUrl
import java.util.UUID

/** What the user typed about a connection. It can be incomplete or wrong, so it is never saved or used as it is. */
data class ConnectionInput(
    val name: String,
    val protocol: URLProtocol,
    val host: String,
    val port: String,
    val password: String,
    val apiPath: String,
    val authUsername: String,
    val authPassword: String,
    val trustUserAuthorities: Boolean,
    val approval: CertificateApproval?
) {
    constructor(connection: ConnectionEntity) : this(
        name = connection.name,
        protocol = connection.protocol,
        host = connection.host,
        port = connection.port.toString(),
        password = connection.password,
        apiPath = connection.apiPath,
        authUsername = connection.authUsername,
        authPassword = connection.authPassword,
        trustUserAuthorities = connection.certificateTrust == CertificateTrust.UserAuthorities,
        approval = (connection.certificateTrust as? CertificateTrust.Approved)?.let {
            CertificateApproval(it.fingerprint, host = connection.host, port = connection.port.toString())
        }
    )

    /** The approved certificate, unless the address is no longer the one it was approved for. */
    val approvedFingerprint: String?
        get() = approval
            ?.takeIf { protocol == URLProtocol.HTTPS && it.isFor(host, port) }
            ?.fingerprint

    /** What will be saved. An approval holds for one address, and HTTP has no certificate. */
    val certificateTrust: CertificateTrust
        get() {
            if (protocol != URLProtocol.HTTPS) return CertificateTrust.Standard
            val fingerprint = approvedFingerprint
            return when {
                fingerprint != null -> CertificateTrust.Approved(fingerprint)
                trustUserAuthorities -> CertificateTrust.UserAuthorities
                else -> CertificateTrust.Standard
            }
        }

    fun withApproved(fingerprint: String) =
        copy(approval = CertificateApproval(fingerprint, host = host.trim(), port = port.trim()))

    /** Another protocol brings its own port, but only if the port was not chosen by the user. */
    fun withProtocol(newProtocol: URLProtocol): ConnectionInput {
        val hasDefaultPort = port.trim() == protocol.defaultPort.toString()
        return copy(protocol = newProtocol, port = if (hasDefaultPort) newProtocol.defaultPort.toString() else port)
    }

    /**
     * The only place that decides whether a connection is well-formed, for new and for edited ones. It does not say
     * whether anything answers there. A blank password is allowed, because a Pi-hole can be used without one.
     */
    fun validate(id: UUID): ConnectionInputValidation {
        val validatedHost = validatedConnectionHost(host.trim())
        val validatedPort = port.toConnectionPort()
        val validatedApiPath = validatedApiPath(apiPath.trim())
        val problems = setOfNotNull(
            ConnectionInputProblem.NameBlank.takeIf { name.isBlank() },
            when {
                host.isBlank() -> ConnectionInputProblem.HostBlank
                validatedHost == null -> ConnectionInputProblem.HostInvalid
                else -> null
            },
            when {
                port.isBlank() -> ConnectionInputProblem.PortBlank
                !port.trim().all(::isDigit) -> ConnectionInputProblem.PortNotANumber
                validatedPort == null -> ConnectionInputProblem.PortOutOfRange
                else -> null
            },
            ConnectionInputProblem.ApiPathInvalid.takeIf { validatedApiPath == null }
        )
        if (problems.isNotEmpty()) return ConnectionInputValidation.Invalid(problems)
        return ConnectionInputValidation.Valid(
            ConnectionEntity(
                id = id,
                name = name.trim(),
                protocol = protocol,
                host = checkNotNull(validatedHost),
                port = checkNotNull(validatedPort),
                password = password,
                apiPath = checkNotNull(validatedApiPath),
                authUsername = authUsername,
                authPassword = authPassword,
                certificateTrust = certificateTrust,
                isDeleted = false,
                isActive = false
            )
        )
    }

    /** Leaves out the passwords, which the generated version would print. */
    override fun toString(): String = "ConnectionInput"
}

/** The certificate that the user approved, and the address they approved it for. */
data class CertificateApproval(val fingerprint: String, val host: String, val port: String) {
    fun isFor(otherHost: String, otherPort: String): Boolean =
        host.equals(otherHost.trim(), ignoreCase = true) && port == otherPort.trim()
}

sealed interface ConnectionInputValidation {
    data class Valid(val connection: ConnectionEntity) : ConnectionInputValidation
    data class Invalid(val problems: Set<ConnectionInputProblem>) : ConnectionInputValidation
}

enum class ConnectionInputProblem {
    NameBlank,
    HostBlank,
    HostInvalid,
    PortBlank,
    PortNotANumber,
    PortOutOfRange,
    ApiPathInvalid
}

private const val IPV4_OCTETS = 4
private const val MAX_OCTET = 255
private val CONNECTION_PORTS = 1..65535

/** Not `Char.isDigit`, which also accepts the digits of other scripts. */
private fun isDigit(char: Char) = char in '0'..'9'

private fun String.toConnectionPort(): Int? =
    trim().takeIf { it.all(::isDigit) }?.toIntOrNull()?.takeIf { it in CONNECTION_PORTS }

/**
 * A name or an address without anything else that a URL can hold, or null. IPv6 addresses are returned without
 * brackets, and international names in the form that is sent to the name server.
 *
 * The parser of the HTTP client decides, so what is accepted here is what can be connected to.
 */
private fun validatedConnectionHost(typedHost: String): String? {
    // The parser would decode this first, and "%2F" would become a path.
    if ('%' in typedHost) return null
    val host = try {
        HttpUrl.Builder().scheme("http").host(typedHost).build().host
    } catch (_: IllegalArgumentException) {
        return null
    }
    // A fully qualified name may end in a dot.
    val isNumeric = host.removeSuffix(".").substringAfterLast('.').all(::isDigit)
    return when {
        isNumeric && !host.isIpv4Address() -> null
        host.equals(typedHost, ignoreCase = true) -> typedHost
        else -> host
    }
}

/** Only the usual form. With leading zeros or fewer numbers, systems disagree about which address is meant. */
private fun String.isIpv4Address(): Boolean {
    val octets = split('.')
    return octets.size == IPV4_OCTETS && octets.all { octet ->
        octet.all(::isDigit) && octet.toIntOrNull()?.let { it <= MAX_OCTET && it.toString() == octet } == true
    }
}

/** The path with one slash before each part and none at the end, or null when it is more than a path. */
private fun validatedApiPath(typedPath: String): String? {
    if ("://" in typedPath || typedPath.any { it in "?#\\" }) return null
    val parts = typedPath.split('/').filter { it.isNotEmpty() }
    if (parts.isEmpty()) return ""
    val url = HttpUrl.Builder().scheme("http").host("localhost")
        .addEncodedPathSegments(parts.joinToString("/"))
        .build()
    // Fewer or empty parts mean that there was a "." or ".." in it.
    val isPlain = url.pathSegments.size == parts.size && url.pathSegments.none { it.isEmpty() }
    return url.encodedPath.takeIf { isPlain }
}
