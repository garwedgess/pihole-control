package eu.wedgess.piholecontrol.data.mappers

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.model.responses.PiHoleQueryTypesResponseData
import eu.wedgess.piholecontrol.domain.model.QueryTypeEntity
import org.junit.Test

class QueryTypeMapperTest {

    @Test
    fun `each type that was asked for gets its share`() {
        val counts = mapOf(
            "A" to 10, "AAAA" to 20, "ANY" to 0, "SRV" to 30, "PTR" to 40, "NAPTR" to 50,
            "DS" to 60, "DNSKEY" to 70, "OTHER" to 80, "SVCB" to 0, "HTTPS" to 90
        )

        assertThat(PiHoleQueryTypesResponseData(counts).toEntityList()).containsExactly(
            QueryTypeEntity("A (IPv4)", 2.22f),
            QueryTypeEntity("AAAA (IPv6)", 4.44f),
            QueryTypeEntity("SRV", 6.66f),
            QueryTypeEntity("PTR", 8.88f),
            QueryTypeEntity("NAPTR", 11.11f),
            QueryTypeEntity("DS", 13.33f),
            QueryTypeEntity("DNSKEY", 15.55f),
            QueryTypeEntity("OTHER", 17.77f),
            QueryTypeEntity("HTTPS", 20.0f)
        ).inOrder()
    }

    @Test
    fun `a type that the app has never heard of keeps its share`() {
        val counts = mapOf("A" to 1, "FUTURE" to 2, "TYPE257" to 1)

        assertThat(PiHoleQueryTypesResponseData(counts).toEntityList()).containsExactly(
            QueryTypeEntity("A (IPv4)", 25f),
            QueryTypeEntity("FUTURE", 50f),
            QueryTypeEntity("CAA (TYPE257)", 25f)
        ).inOrder()
    }

    @Test
    fun `without any query there is nothing to show`() {
        assertThat(PiHoleQueryTypesResponseData(mapOf("A" to 0, "HTTPS" to 0)).toEntityList()).isEmpty()
        assertThat(PiHoleQueryTypesResponseData(emptyMap()).toEntityList()).isEmpty()
    }
}
