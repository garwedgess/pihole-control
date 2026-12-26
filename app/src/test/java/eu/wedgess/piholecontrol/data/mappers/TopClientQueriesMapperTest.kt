package eu.wedgess.piholecontrol.data.mappers

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopClientData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopClientsCombinedResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopClientsResponseData
import eu.wedgess.piholecontrol.domain.model.TopClientEntity
import eu.wedgess.piholecontrol.domain.model.TopClientQueriesEntity
import org.junit.Test

class TopClientQueriesMapperTest {

    @Test
    fun `the share of a client is of all queries, not of the clients in the list`() {
        val answers = PiHoleTopClientsCombinedResponseData(
            all = answer(total = 100, blocked = 20, client("laptop", "10.0.0.2", 25), client("", "10.0.0.3", 40)),
            blocked = answer(total = 100, blocked = 20, client("10.0.0.3", "10.0.0.3", 5))
        )

        assertThat(answers.toEntity()).isEqualTo(
            TopClientQueriesEntity(
                all = listOf(
                    TopClientEntity("10.0.0.3", 40, 40f),
                    TopClientEntity("laptop|10.0.0.2", 25, 25f)
                ),
                blocked = listOf(TopClientEntity("10.0.0.3", 5, 25f))
            )
        )
    }

    private fun client(name: String, ip: String, count: Int) = PiHoleTopClientData(name, ip, count)

    private fun answer(total: Int, blocked: Int, vararg clients: PiHoleTopClientData) =
        PiHoleTopClientsResponseData(clients.toList(), total, blocked, took = 0.0)
}
