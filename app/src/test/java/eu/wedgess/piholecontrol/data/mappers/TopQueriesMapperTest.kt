package eu.wedgess.piholecontrol.data.mappers

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopQueriesCombinedResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopQueriesResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleTopQueryData
import eu.wedgess.piholecontrol.domain.model.TopDomainEntity
import eu.wedgess.piholecontrol.domain.model.TopQueriesEntity
import org.junit.Test

class TopQueriesMapperTest {

    @Test
    fun `the share of a domain is of all queries, not of the domains in the list`() {
        val answers = PiHoleTopQueriesCombinedResponseData(
            permitted = answer(total = 200, blocked = 40, "domain2" to 5, "domain1" to 30),
            blocked = answer(total = 200, blocked = 40, "domain3" to 2, "domain4" to 3)
        )

        assertThat(answers.toEntity()).isEqualTo(
            TopQueriesEntity(
                allowed = listOf(TopDomainEntity("domain1", 30, 15f), TopDomainEntity("domain2", 5, 2.5f)),
                blocked = listOf(TopDomainEntity("domain4", 3, 7.5f), TopDomainEntity("domain3", 2, 5f))
            )
        )
    }

    @Test
    fun `a share is cut after two decimals, and is zero without any queries`() {
        assertThat(shareOfQueries(count = 2, total = 3)).isEqualTo(66.66f)
        assertThat(shareOfQueries(count = 2, total = 0)).isEqualTo(0f)
    }

    private fun answer(total: Int, blocked: Int, vararg domains: Pair<String, Int>) = PiHoleTopQueriesResponseData(
        domains = domains.map { (domain, count) -> PiHoleTopQueryData(domain, count) },
        totalQueries = total,
        blockedQueries = blocked,
        took = 0.0
    )
}
