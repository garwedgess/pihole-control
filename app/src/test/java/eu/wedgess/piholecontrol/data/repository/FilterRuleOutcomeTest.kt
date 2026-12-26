package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.jakewharton.threetenabp.AndroidThreeTen
import eu.wedgess.piholecontrol.data.api.FilterRulesApiServiceImpl
import eu.wedgess.piholecontrol.data.api.requestExecutor
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.DENY
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.REGEX_DENY
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleUpdateEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.GroupsNotSaved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.GroupsRemoved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.NotFound
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OutcomeUnknown
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.RuleCreatedAgain
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.UnexpectedAnswer
import eu.wedgess.piholecontrol.fakes.FakeFilterRules
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** PHC-004, PHC-014. A change counts as done only if the Pi-hole says so, and the app says what is there afterwards. */
@RunWith(AndroidJUnit4::class)
class FilterRuleOutcomeTest {

    private val piHole = FakePiHole("living-room")
    private val filterRules = FakeFilterRules()
    private val connection = piHole.connection()
    private val httpClient = NetworkModule.buildHttpClient(
        NetworkModule.provideOkHttpClient()
    )
    private val repository = FilterRulesRepositoryImpl(
        FilterRulesApiServiceImpl(requestExecutor(httpClient, httpClient)),
        TestDispatcherProvider(io = Dispatchers.IO)
    )

    @Before
    fun setUp() {
        AndroidThreeTen.init(ApplicationProvider.getApplicationContext())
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
        assertThat(piHole.changes).containsExactly("POST /api/domains/deny/regex")
    }

    @Test
    fun `the original stays when the Pi-hole refuses its replacement in a successful answer`() = runTest {
        answerChangesWith { json(201, FakeFilterRules.refused(ORIGINAL, "not valid")) }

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
            .isEqualTo("The new version was added, but the old one could not be removed. Delete it yourself.")
        assertThat(filterRules.domains(DENY)).containsExactly(ORIGINAL)
        assertThat(filterRules.domains(REGEX_DENY)).contains(ORIGINAL)
    }

    @Test
    fun `a replacement whose deletion is not confirmed does not claim that both exist`() = runTest {
        piHole.answerSignedIn = { request ->
            val answer = filterRules.answer(request)
            if (request.method == "DELETE") FakePiHole.lostConnection() else answer
        }

        val result = repository.updateFilterRule(connection, update(domain = RENAMED))

        assertThat(result.exceptionOrNull()?.message)
            .isEqualTo("The new version was added. Whether the old one was removed was not confirmed. Check the list.")
        assertThat(filterRules.domains(REGEX_DENY)).containsExactly(RENAMED, "^other+$")
    }

    @Test
    fun `a replacement succeeds when someone else removed the original in between`() = runTest {
        piHole.answerSignedIn = { request ->
            if (request.method == "DELETE") filterRules.remove(FakeFilterRules.Rule(REGEX_DENY, ORIGINAL))
            filterRules.answer(request)
        }

        val result = repository.updateFilterRule(connection, update(domain = RENAMED))

        assertThat(result.isSuccess).isTrue()
        assertThat(filterRules.domains(REGEX_DENY)).containsExactly(RENAMED, "^other+$")
    }

    @Test
    fun `a replacement that was started is finished when the user leaves`() = runTest {
        val deletionArrived = CompletableDeferred<Unit>()
        val userLeft = CompletableDeferred<Unit>()
        piHole.answerSignedIn = { request ->
            if (request.method == "DELETE") {
                deletionArrived.complete(Unit)
                runBlocking { userLeft.await() }
            }
            filterRules.answer(request)
        }

        val change = async(Dispatchers.Default) { repository.updateFilterRule(connection, update(domain = RENAMED)) }
        deletionArrived.await()
        change.cancel()
        userLeft.complete(Unit)
        change.join()

        assertThat(change.isCancelled).isTrue()
        assertThat(filterRules.domains(REGEX_DENY)).containsExactly(RENAMED, "^other+$")
    }

    // "auth" is also the last part of the path that signs in.

    @Test
    fun `an unclear answer to changing a rule called auth leaves the outcome open`() = runTest {
        filterRules.store(DENY, "auth")
        answerChangesWith { json(502, "{}") }

        val result = repository.removeFilterRule(connection, "auth", FilterRuleTypeEntity.DENY)

        assertThat((result.exceptionOrNull() as UnexpectedAnswer).isAboutChange).isTrue()
    }

    @Test
    fun `a rule called auth that is gone is reported as not found`() = runTest {
        answerChangesWith { json(404, "{}") }

        val result = repository.removeFilterRule(connection, "auth", FilterRuleTypeEntity.DENY)

        assertThat(result.exceptionOrNull()).isInstanceOf(NotFound::class.java)
    }

    @Test
    fun `a sign-in that fails is not a change with an open outcome`() = runTest {
        piHole.expireSession()
        piHole.answerInstead = { if (it.url.encodedPath == "/api/auth") json(502, "{}") else null }

        val result = repository.removeFilterRule(connection, ORIGINAL, FilterRuleTypeEntity.REGEX_DENY)

        assertThat(result.isFailure).isTrue()
        assertThat((result.exceptionOrNull() as? UnexpectedAnswer)?.isAboutChange ?: false).isFalse()
        assertThat(result.exceptionOrNull()).isNotInstanceOf(OutcomeUnknown::class.java)
        assertThat(piHole.changes).isEmpty()
    }

    // Rules that someone else removed or that the answer does not name

    @Test
    fun `changing a rule that was removed sends no change`() = runTest {
        filterRules.remove(FakeFilterRules.Rule(REGEX_DENY, ORIGINAL))

        val change = repository.updateFilterRule(connection, update(enabled = false))
        val replacement = repository.updateFilterRule(connection, update(domain = RENAMED))

        assertThat(change.exceptionOrNull()).isInstanceOf(NotFound::class.java)
        assertThat(replacement.exceptionOrNull()).isInstanceOf(NotFound::class.java)
        assertThat(piHole.changes).isEmpty()
    }

    /** The app reads the rule first, but it can still be removed right after that. */
    @Test
    fun `a rule that was removed at the last moment is reported as created again`() = runTest {
        piHole.answerSignedIn = { request ->
            if (request.method == "PUT") filterRules.remove(FakeFilterRules.Rule(REGEX_DENY, ORIGINAL))
            filterRules.answer(request)
        }

        val result = repository.updateFilterRule(connection, update(enabled = false))

        assertThat(result.exceptionOrNull()).isInstanceOf(RuleCreatedAgain::class.java)
        assertThat(filterRules.domains(REGEX_DENY)).contains(ORIGINAL)
    }

    /** What happens when a proxy turns "%2B" back into "+". */
    @Test
    fun `an answer that names another rule is not a success`() = runTest {
        filterRules.store(REGEX_DENY, "^ad[0-9] $")
        val similarRule = filterRules.dataOf(FakeFilterRules.Rule(REGEX_DENY, "^ad[0-9] $"))
        answerChangesWith { json(200, FakeFilterRules.accepted(similarRule)) }

        val result = repository.updateFilterRule(connection, update(enabled = false))

        assertThat(result.exceptionOrNull()).isInstanceOf(UnexpectedAnswer::class.java)
    }

    // Groups. A Pi-hole saves the rule first, and keeps it when a group does not exist.

    @Test
    fun `a new rule whose group is gone is reported as saved without it`() = runTest {
        val result = repository.addFilterRule(connection, "new", listOf(0, 7), "", FilterRuleTypeEntity.REGEX_DENY)

        val error = result.exceptionOrNull() as GroupsNotSaved
        assertThat(error.savedRule?.domain).isEqualTo("new")
        assertThat(error.savedRule?.groups).containsExactly(0)
        assertThat(piHole.changes).containsExactly("POST /api/domains/deny/regex")
    }

    @Test
    fun `a changed rule whose group is gone is reported with the groups it has now`() = runTest {
        val result = repository.updateFilterRule(connection, update(groups = listOf(7)))

        val error = result.exceptionOrNull() as GroupsNotSaved
        assertThat(error.savedRule?.groups).isEmpty()
        assertThat(error.message).doesNotContain("FOREIGN KEY")
    }

    @Test
    fun `a replacement whose group is gone keeps the original`() = runTest {
        val result = repository.updateFilterRule(connection, update(domain = RENAMED, groups = listOf(7)))

        assertThat((result.exceptionOrNull() as GroupsNotSaved).savedRule?.domain).isEqualTo(RENAMED)
        assertThat(filterRules.domains(REGEX_DENY)).containsExactly(ORIGINAL, RENAMED, "^other+$")
    }

    @Test
    fun `a rule that cannot be read after its groups were refused is reported as uncertain`() = runTest {
        piHole.answerSignedIn = { if (it.method == "GET") json(500, "{}") else filterRules.answer(it) }

        val result = repository.addFilterRule(connection, "new", listOf(7), "", FilterRuleTypeEntity.REGEX_DENY)

        assertThat((result.exceptionOrNull() as GroupsNotSaved).savedRule).isNull()
        assertThat(result.exceptionOrNull()?.message).contains("may have saved the rule")
    }

    @Test
    fun `groups that were not chosen again are kept`() = runTest {
        filterRules.groups += 3
        val rule = FakeFilterRules.Rule(REGEX_DENY, ORIGINAL)
        filterRules.stored.computeIfPresent(rule) { _, settings -> settings.copy(groups = listOf(0, 3)) }

        val change = repository.updateFilterRule(connection, update(comment = "new", groups = null))
        assertThat(filterRules.stored.getValue(rule).groups).containsExactly(0, 3)
        val replacement = repository.updateFilterRule(connection, update(domain = RENAMED, groups = null))

        assertThat(change.isSuccess).isTrue()
        assertThat(replacement.isSuccess).isTrue()
        assertThat(filterRules.stored.getValue(FakeFilterRules.Rule(REGEX_DENY, RENAMED)).groups)
            .containsExactly(0, 3)
    }

    /** Without its groups in the request, a new rule would go to the Default group. */
    @Test
    fun `replacing a rule without groups does not assign it to one`() = runTest {
        filterRules.stored.computeIfPresent(FakeFilterRules.Rule(REGEX_DENY, ORIGINAL)) { _, settings ->
            settings.copy(groups = emptyList())
        }

        repository.updateFilterRule(connection, update(domain = RENAMED, groups = null)).getOrThrow()

        assertThat(filterRules.stored.getValue(FakeFilterRules.Rule(REGEX_DENY, RENAMED)).groups).isEmpty()
    }

    @Test
    fun `a rule that was to keep its groups is left alone when it has none any more`() = runTest {
        filterRules.stored.computeIfPresent(FakeFilterRules.Rule(REGEX_DENY, ORIGINAL)) { _, settings ->
            settings.copy(groups = emptyList())
        }

        listOf(ORIGINAL, RENAMED).forEach { domain ->
            val result = repository.updateFilterRule(
                connection,
                update(domain = domain, comment = "new", groups = null, shownGroups = listOf(1))
            )

            assertThat((result.exceptionOrNull() as GroupsRemoved).currentRule.groups).isEmpty()
        }
        assertThat(piHole.changes).isEmpty()
    }

    @Test
    fun `a rule saved before the database failed is found, whatever the error says`() = runTest {
        piHole.answerSignedIn = { request ->
            val answer = filterRules.answer(request)
            if (request.method == "GET") answer else json(400, DATABASE_IS_LOCKED)
        }

        val result = repository.addFilterRule(connection, "new", listOf(0), "", FilterRuleTypeEntity.REGEX_DENY)

        assertThat((result.exceptionOrNull() as GroupsNotSaved).savedRule?.domain).isEqualTo("new")
    }

    @Test
    fun `a rule that was not saved when the database failed is a plain failure`() = runTest {
        answerChangesWith { json(400, DATABASE_IS_LOCKED) }

        val added = repository.addFilterRule(connection, "new", listOf(0), "", FilterRuleTypeEntity.REGEX_DENY)
        val changed = repository.updateFilterRule(connection, update(comment = "new"))

        listOf(added, changed).forEach {
            assertThat(it.exceptionOrNull()).isInstanceOf(ApiErrorThrowable::class.java)
            assertThat(it.exceptionOrNull()?.message).contains("database is locked")
        }
    }

    // Answers that do not confirm the change

    @Test
    fun `a rule refused in a successful answer is not added`() = runTest {
        answerChangesWith { json(201, FakeFilterRules.refused("new+", "not valid")) }

        val result = repository.addFilterRule(connection, "new+", listOf(0), "", FilterRuleTypeEntity.REGEX_DENY)

        assertThat(result.exceptionOrNull()?.message).isEqualTo("new+: not valid")
    }

    @Test
    fun `a change refused in a successful answer is not done`() = runTest {
        answerChangesWith { json(200, FakeFilterRules.refused(ORIGINAL, "not valid")) }

        val result = repository.updateFilterRule(connection, update(enabled = false))

        assertThat(result.exceptionOrNull()?.message).isEqualTo("$ORIGINAL: not valid")
    }

    @Test
    fun `an answer that lists no changed rule is not a success`() = runTest {
        answerChangesWith { json(200, """{"domains":[],"processed":{"errors":[],"success":[]},"took":0.1}""") }

        assertThat(repository.updateFilterRule(connection, update(enabled = false)).isFailure).isTrue()
    }

    @Test
    fun `a web page is not a confirmation`() = runTest {
        answerChangesWith {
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
        answerChangesWith {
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
        answerChangesWith { FakePiHole.lostConnection() }

        val result = repository.updateFilterRule(connection, update(domain = RENAMED))

        assertThat(result.exceptionOrNull()).isInstanceOf(OutcomeUnknown::class.java)
        assertThat(piHole.changes).containsExactly("POST /api/domains/deny/regex")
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
        for (domainRule in listOf(".", "..", "")) {
            filterRules.store(REGEX_DENY, domainRule)

            val removal = repository.removeFilterRule(connection, domainRule, FilterRuleTypeEntity.REGEX_DENY)
            val change = repository.updateFilterRule(connection, update(original = domainRule, enabled = false))
            val replacement = repository.updateFilterRule(connection, update(original = domainRule, domain = RENAMED))

            listOf(removal, change, replacement).forEach { assertThat(it.isFailure).isTrue() }
            assertThat(filterRules.domains(REGEX_DENY)).contains(domainRule)
        }
        assertThat(piHole.requests).isEmpty()
    }

    /** A proxy can give up, or answer itself, after the Pi-hole has done what was asked. */
    @Test
    fun `an unexplained answer to a change leaves its outcome open`() = runTest {
        filterRules.store(REGEX_DENY, "^x$")
        listOf(MockResponse(code = 502), MockResponse(code = 504), MockResponse(code = 200, body = "<html>")).forEach {
            answerChangesWith { it }

            val added = repository.addFilterRule(connection, "new", listOf(0), "", FilterRuleTypeEntity.REGEX_DENY)
            val changed = repository.updateFilterRule(connection, update(comment = "new"))

            listOf(added, changed).forEach { result ->
                assertThat((result.exceptionOrNull() as UnexpectedAnswer).isAboutChange).isTrue()
            }
        }
    }

    /** Reading still works, and changes are answered but not made. */
    private fun answerChangesWith(answer: () -> MockResponse) {
        piHole.answerSignedIn = { if (it.method == "GET") filterRules.answer(it) else answer() }
    }

    private fun update(
        original: String = ORIGINAL,
        domain: String = original,
        comment: String = "",
        enabled: Boolean = true,
        type: FilterRuleTypeEntity = FilterRuleTypeEntity.REGEX_DENY,
        groups: List<Int>? = listOf(0),
        shownGroups: List<Int> = emptyList()
    ) = FilterRuleUpdateEntity(
        connection = connection,
        originalDomain = original,
        domain = domain,
        groups = groups,
        shownGroups = shownGroups,
        comment = comment,
        enabled = enabled,
        originalType = FilterRuleTypeEntity.REGEX_DENY,
        type = type
    )

    private fun runTest(test: suspend CoroutineScope.() -> Unit) = runBlocking(block = test)

    private companion object {
        const val DATABASE_IS_LOCKED = """{"error":{"key":"database_error",""" +
            """"message":"Could not add to gravity database","hint":"database is locked"},"took":0.1}"""
        const val ORIGINAL = "^ad[0-9]+$"
        const val RENAMED = "^ad[0-9]+\\.example$"
    }
}
