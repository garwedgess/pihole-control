package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jakewharton.threetenabp.AndroidThreeTen
import eu.wedgess.piholecontrol.data.api.FilterRulesApiServiceImpl
import eu.wedgess.piholecontrol.data.api.requestExecutor
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.REGEX_DENY
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleUpdateEntity
import eu.wedgess.piholecontrol.fakes.FakeFilterRules
import eu.wedgess.piholecontrol.fakes.FakePiHole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

/** PHC-004. The app's own HTTP client changes exactly the rule that was chosen, whatever characters it contains. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class FilterRuleIdentityTest(private val domainRule: String, private val encodedDomainRule: String) {

    private val piHole = FakePiHole("living-room")
    private val filterRules = FakeFilterRules()
    private val connection = piHole.connection()
    private val httpClient = NetworkModule.provideHttpClient(
        NetworkModule.provideOkHttpClient(),
        ApplicationProvider.getApplicationContext<Application>()
    )
    private val repository = FilterRulesRepositoryImpl(
        FilterRulesApiServiceImpl(requestExecutor(httpClient, httpClient)),
        TestDispatcherProvider(io = Dispatchers.IO)
    )

    /** What the rule turns into when its characters are decoded once too often, or "+" is read as a space. */
    private val similarRules = listOf(domainRule.replace('+', ' '), decodedPercentSigns(domainRule), "other")
        .filter { it != domainRule }
        .distinct()

    @Before
    fun setUp() {
        AndroidThreeTen.init(ApplicationProvider.getApplicationContext())
        piHole.acceptSession("session-id")
        piHole.answerSignedIn = filterRules::answer
        filterRules.store(REGEX_DENY, domainRule, *similarRules.toTypedArray())
        PiHoleFilterRuleType.entries.filter { it != REGEX_DENY }.forEach { filterRules.store(it, domainRule) }
    }

    @After
    fun tearDown() {
        httpClient.close()
        piHole.close()
    }

    @Test
    fun `deleting removes that rule and no other`() = runBlocking {
        val result = repository.removeFilterRule(connection, domainRule, FilterRuleTypeEntity.REGEX_DENY)

        assertThat(result.isSuccess).isTrue()
        assertThat(filterRules.domains(REGEX_DENY)).containsExactlyElementsIn(similarRules)
        assertThat(filterRules.stored).hasSize(similarRules.size + OTHER_TYPES)
        assertThat(piHole.requests)
            .containsExactly("DELETE /api/domains/deny/regex/$encodedDomainRule session-id")
        Unit
    }

    @Test
    fun `disabling changes that rule and no other`() = runBlocking {
        val before = filterRules.stored.toMap()
        val rule = FakeFilterRules.Rule(REGEX_DENY, domainRule)

        val result = repository.updateFilterRule(connection, disabled(domainRule))

        assertThat(result.isSuccess).isTrue()
        assertThat(filterRules.stored.getValue(rule).enabled).isFalse()
        assertThat(filterRules.stored.getValue(rule).domain).isEqualTo(domainRule)
        assertThat(filterRules.stored - rule).isEqualTo(before - rule)
        assertThat(piHole.requests).containsExactly(
            "GET /api/domains/deny session-id",
            "PUT /api/domains/deny/regex/$encodedDomainRule session-id"
        ).inOrder()
        Unit
    }

    @Test
    fun `adding and reading keep the rule as it was written`() = runBlocking {
        filterRules.stored.clear()

        repository.addFilterRule(connection, domainRule, listOf(0), "", FilterRuleTypeEntity.REGEX_DENY)
        val rules = repository.fetchFilterRules(connection, FilterRuleTypeEntity.DENY).getOrThrow()

        assertThat(rules.map { it.domain to it.type }).containsExactly(domainRule to FilterRuleTypeEntity.REGEX_DENY)
        Unit
    }

    private fun disabled(domain: String) = FilterRuleUpdateEntity(
        connection = connection,
        originalDomain = domain,
        domain = domain,
        groups = listOf(0),
        shownGroups = listOf(0),
        comment = "",
        enabled = false,
        originalType = FilterRuleTypeEntity.REGEX_DENY,
        type = FilterRuleTypeEntity.REGEX_DENY
    )

    private fun decodedPercentSigns(domain: String) = domain.replace("%2B", "+").replace("%41", "A").replace("%25", "%")

    companion object {
        private const val OTHER_TYPES = 3

        @JvmStatic
        @Parameters(name = "{0}")
        fun domainRules() = listOf(
            arrayOf("^ad[0-9]+\\.x$", "%5Ead%5B0-9%5D%2B%5C.x%24"),
            arrayOf("a b", "a%20b"),
            arrayOf("a%b", "a%25b"),
            arrayOf("a/b", "a%2Fb"),
            arrayOf("a?b", "a%3Fb"),
            arrayOf("a#b", "a%23b"),
            arrayOf("a&b", "a%26b"),
            arrayOf("a=b", "a%3Db"),
            arrayOf("a\\b", "a%5Cb"),
            arrayOf("(a)", "%28a%29"),
            arrayOf("[ab]", "%5Bab%5D"),
            arrayOf("a{1,2}", "a%7B1%2C2%7D"),
            arrayOf("a|b", "a%7Cb"),
            arrayOf("münchen", "m%C3%BCnchen"),
            arrayOf("日本", "%E6%97%A5%E6%9C%AC"),
            arrayOf("a%2Bb", "a%252Bb"),
            arrayOf("a%41b", "a%2541b"),
            arrayOf("%25", "%2525"),
            arrayOf("../a", "..%2Fa"),
            arrayOf(
                "^(ads?|track+)[0-9]{1,3}\\.ex/am?ple#x&y=z%2B $",
                "%5E%28ads%3F%7Ctrack%2B%29%5B0-9%5D%7B1%2C3%7D%5C.ex%2Fam%3Fple%23x%26y%3Dz%252B%20%24"
            )
        )
    }
}
