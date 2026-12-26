package eu.wedgess.piholecontrol.domain.model

/**
 * What a DNS query asked for, in the words of the Pi-hole. It has names for the common types and writes all others as
 * "TYPE" and their number, for example "TYPE257". A type that did not exist when the app was made is kept as well.
 */
@JvmInline
value class DnsQueryType(val reportedName: String) {

    /** Adds the name that people know when the Pi-hole gave only a number. */
    val displayName: String
        get() = namesByNumber[reportedName.removePrefix(NUMBER_PREFIX).takeIf { it != reportedName }?.toIntOrNull()]
            ?.let { "$it ($reportedName)" }
            ?: reportedName

    private companion object {
        const val NUMBER_PREFIX = "TYPE"

        /** From the IANA list, those that are in use and that FTL 6.9 has no name for. */
        val namesByNumber = mapOf(
            5 to "CNAME",
            13 to "HINFO",
            29 to "LOC",
            39 to "DNAME",
            44 to "SSHFP",
            47 to "NSEC",
            52 to "TLSA",
            53 to "SMIMEA",
            59 to "CDS",
            60 to "CDNSKEY",
            61 to "OPENPGPKEY",
            252 to "AXFR",
            256 to "URI",
            257 to "CAA"
        )
    }
}
