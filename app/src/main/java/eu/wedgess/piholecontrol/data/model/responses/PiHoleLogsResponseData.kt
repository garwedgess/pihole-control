package eu.wedgess.piholecontrol.data.model.responses

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement

/** Holds only what the app uses. The rest, such as `cursor`, can be missing or null without hiding the log. */
@Serializable
data class PiHoleLogsResponseData(val queries: LogEntriesData) {

    /** The kinds of things that a Pi-hole can add to (type, status, reply, DNSSEC) are kept as the text it sent. */
    @Serializable
    data class PiHoleLogEntryData(
        val id: Int,
        val time: Double,
        val type: String,
        val status: String?,
        val dnssec: String?,
        val domain: String,
        val upstream: String?,
        val reply: PiHoleLogEntryReply,
        val client: PiHoleLogEntryClient,
        @SerialName("list_id")
        val listId: Int?,
        val ede: PiHoleLogEntryEde,
        val cname: String?
    ) {
        @Serializable
        data class PiHoleLogEntryClient(
            val ip: String,
            val name: String?
        ) {
            val combinedName: String get() = if (name.isNullOrBlank()) ip else "$name|$ip"
        }

        @Serializable
        data class PiHoleLogEntryReply(
            val type: String?,
            val time: Double
        )

        @Serializable
        data class PiHoleLogEntryEde(
            val code: Int,
            val text: String?
        )
    }
}

/** The entries that could be read, and how many could not. */
@Serializable(with = LogEntriesSerializer::class)
data class LogEntriesData(
    val readable: List<PiHoleLogsResponseData.PiHoleLogEntryData>,
    val unreadableCount: Int = 0
)

/**
 * Reads each entry on its own, so that one that breaks the format does not hide all others. An answer that is no list
 * at all still fails.
 */
private object LogEntriesSerializer : KSerializer<LogEntriesData> {
    private val entrySerializer = PiHoleLogsResponseData.PiHoleLogEntryData.serializer()
    private val rawEntriesSerializer = ListSerializer(JsonElement.serializer())

    override val descriptor = rawEntriesSerializer.descriptor

    override fun deserialize(decoder: Decoder): LogEntriesData {
        val json = (decoder as JsonDecoder).json
        val rawEntries = decoder.decodeSerializableValue(rawEntriesSerializer)
        val readable = rawEntries.mapNotNull {
            try {
                json.decodeFromJsonElement(entrySerializer, it)
            } catch (_: SerializationException) {
                null
            }
        }
        return LogEntriesData(readable, unreadableCount = rawEntries.size - readable.size)
    }

    override fun serialize(encoder: Encoder, value: LogEntriesData) =
        encoder.encodeSerializableValue(ListSerializer(entrySerializer), value.readable)
}
