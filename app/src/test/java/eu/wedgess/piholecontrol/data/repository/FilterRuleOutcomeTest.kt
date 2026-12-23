package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.FilterRulesApiServiceImpl
import eu.wedgess.piholecontrol.data.api.requestExecutor
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.DENY
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.REGEX_DENY
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleUpdateEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OutcomeUnknown
import eu.wedgess.piholecontrol.fakes.FakeFilterRules
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** PHC-004. A change counts as done only if the Pi-hole says so, and a failed one leaves the original rule alone. */
@RunWith(AndroidJUnit4::class)
class FilterRuleOutcomeTest {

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

    @Before
    fun setUp() {
        piHole.acceptSession("session-id")
        piHole.answerSignedIn = filterRules::answer
        filterRules.store(REGEX_DENY, ORIGINAL, "^other+$")
    }

    @After
    fun tearDown() {
        httpClient.close()
        piHole.close()
    }

    // Changing the text or the kind of a rule. Pi-hole cannot rename, so the new rule is added before the old one goes.

    @Test
    fun `a rule with a new text replaces the original`() = runTest {
        val result = repository.updateFilterRule(connection, update(domain = RENAMED, comment = "new"))

        assertThat(result.isSuccess).isTrue()
        assertThat(filterRules.domains(REGEX_DENY)).containsExactly(RENAMED, "^other+$")
        assertThat(filterRules.stored.getValue(FakeFilterRules.Rule(REGEX_DENY, RENAMED)).comment).isEqualTo("new")
    }

    @Test
    fun `a new text that already exists changes nothing`() = runTest {
        val before = filterRules.stored.toMap()

        val result = repository.updateFilterRule(connection, update(domain = "^other+$"))

        assertThat(result.exceptionOrNull()?.message).contains("The item is already present")
        assertThat(filterRules.stored).isEqualTo(before)
        assertThat(piHole.requests).hasSize(1)
    }

    @Test
    fun `the original stays when the Pi-hole refuses its replacement in a successful answer`() = runTest {
        piHole.answerSignedIn = {
            if (it.method == "POST") {
                json(
                    201,
                    FakeFilterRules.refused(ORIGINAL, "not valid")
                )
            } else {
                filterRules.answer(it)
            }
        }

        val result = repository.updateFilterRule(connection, update(type = FilterRuleTypeEntity.DENY))

        assertThat(result.exceptionOrNull()?.message).contains("not valid")
        assertThat(filterRules.domains(REGEX_DENY)).contains(ORIGINAL)
        assertThat(piHole.requests.none { it.startsWith("DELETE") }).isTrue()
    }

    @Test
    fun `a replacement whose original cannot be removed says that both exist`() = runTest {
        piHole.answerSignedIn = { if (it.method == "DELETE") json(500, "{}") else filterRules.answer(it) }

        val result = repository.updateFilterRule(connection, update(type = FilterRuleTypeEntity.DENY))

        assertThat(result.exceptionOrNull()?.message)
            .isEqualTo("The changed rule was added, but the old one could not be removed. Delete it yourself.")
        assertThat(filterRules.domains(DENY)).containsExactly(ORIGINAL)
        assertThat(filterRules.domains(REGEX_DENY)).contains(ORIGINAL)
    }

    // Answers that do not confirm the change

    @Test
    fun `a rule refused in a successful answer is not added`() = runTest {
        piHole.answerSignedIn = { json(201, FakeFilterRules.refused("new+", "not valid")) }

        val result = repository.addFilterRule(connection, "new+", listOf(0), "", FilterRuleTypeEntity.REGEX_DENY)

        assertThat(result.exceptionOrNull()?.message).isEqualTo("new+: not valid")
    }

    @Test
    fun `a change refused in a successful answer is not done`() = runTest {
        piHole.answerSignedIn = { json(200, FakeFilterRules.refused(ORIGINAL, "not valid")) }

        val result = repository.updateFilterRule(connection, update(enabled = false))

        assertThat(result.exceptionOrNull()?.message).isEqualTo("$ORIGINAL: not valid")
    }

    @Test
    fun `an answer that lists no changed rule is not a success`() = runTest {
        piHole.answerSignedIn = { json(200, """{"domains":[],"processed":{"errors":[],"success":[]},"took":0.1}""") }

        assertThat(repository.updateFilterRule(connection, update(enabled = false)).isFailure).isTrue()
    }

    @Test
    fun `a web page is not a confirmation`() = runTest {
        piHole.answerSignedIn = {
            MockResponse.Builder().addHeader("Content-Type", "text/html").body("<html>Sign in</html>").build()
        }

        assertThat(repository.updateFilterRule(connection, update(enabled = false)).isFailure).isTrue()
        assertThat(repository.removeFilterRule(connection, ORIGINAL, FilterRuleTypeEntity.REGEX_DENY).isFailure)
            .isTrue()
    }

    @Test
    fun `deleting a rule that is already gone is reported`() = runTest {
        val result = repository.removeFilterRule(connection, "gone", FilterRuleTypeEntity.REGEX_DENY)

        assertThat(result.exceptionOrNull()?.message).isEqualTo("The Pi-hole does not have this item any more.")
        assertThat(piHole.requests).hasSize(1)
    }

    @Test
    fun `an invalid rule is reported with the reason of the Pi-hole`() = runTest {
        piHole.answerSignedIn = {
            json(
                400,
                """{"error":{"key":"regex_error","message":"Regex validation failed","hint":"Missing ']'"},""" +
                    """"took":0.1}"""
            )
        }

        val result = repository.addFilterRule(connection, "[", listOf(0), "", FilterRuleTypeEntity.REGEX_DENY)

        assertThat(result.exceptionOrNull()?.message).isEqualTo("Regex validation failed: Missing ']'")
    }

    // Safe repeating, unchanged since Batch B

    @Test
    fun `a lost connection is an unknown outcome and is not repeated`() = runTest {
        piHole.answerSignedIn = { FakePiHole.lostConnection() }

        val result = repository.updateFilterRule(connection, update(domain = RENAMED))

        assertThat(result.exceptionOrNull()).isInstanceOf(OutcomeUnknown::class.java)
        assertThat(piHole.requests).hasSize(1)
        assertThat(filterRules.domains(REGEX_DENY)).contains(ORIGINAL)
    }

    @Test
    fun `renewing the session repeats the same change on the same rule`() = runTest {
        piHole.acceptSession("renewed-session-id")

        val result = repository.removeFilterRule(connection, ORIGINAL, FilterRuleTypeEntity.REGEX_DENY)

        assertThat(result.isSuccess).isTrue()
        assertThat(filterRules.domains(REGEX_DENY)).containsExactly("^other+$")
        val request = "DELETE /api/domains/deny/regex/%5Ead%5B0-9%5D%2B%24"
        assertThat(piHole.requests)
            .containsExactly("$request session-id", "$request renewed-session-id").inOrder()
    }

    /** OkHttp drops "." and ".." from a path in every notation, so these requests would address something else. */
    @Test
    fun `a rule that no path can carry is refused before anything is sent`() = runTest {
        for (domainRule in listOf(".", "..")) {
            filterRules.store(REGEX_DENY, domainRule)

            val removal = repository.removeFilterRule(connection, domainRule, FilterRuleTypeEntity.REGEX_DENY)
            val change = repository.updateFilterRule(connection, update(original = domainRule, enabled = false))

            assertThat(removal.isFailure).isTrue()
            assertThat(change.isFailure).isTrue()
            assertThat(filterRules.domains(REGEX_DENY)).contains(domainRule)
        }
        assertThat(piHole.requests).isEmpty()
    }

    private fun update(
        original: String = ORIGINAL,
        domain: String = original,
        comment: String = "",
        enabled: Boolean = true,
        type: FilterRuleTypeEntity = FilterRuleTypeEntity.REGEX_DENY
    ) = FilterRuleUpdateEntity(
        connectionId = connection.id,
        originalDomain = original,
        domain = domain,
        groups = listOf(0),
        comment = comment,
        enabled = enabled,
        originalType = FilterRuleTypeEntity.REGEX_DENY,
        type = type
    )

    private fun runTest(test: suspend CoroutineScope.() -> Unit) = runBlocking(block = test)

    private companion object {
        const val ORIGINAL = "^ad[0-9]+$"
        const val RENAMED = "^ad[0-9]+\\.example$"
    }
}
