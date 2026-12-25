package eu.wedgess.piholecontrol.presentation.connections.modify

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.SavedStateHandleRule
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import eu.wedgess.piholecontrol.domain.usecases.connections.DeleteClearTextPasswordsUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchConnectionByIdUseCase
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.lostConnection
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import eu.wedgess.piholecontrol.fakes.awaitFirst
import eu.wedgess.piholecontrol.fakes.awaitUntil
import eu.wedgess.piholecontrol.fakes.onMainThread
import eu.wedgess.piholecontrol.presentation.connections.modify.ModifyConnectionsContract.Event
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType.FailedToSaveConnection
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType.LoadingDialog
import eu.wedgess.piholecontrol.presentation.connections.modify.viewmodel.ModifyConnectionViewModel
import eu.wedgess.piholecontrol.presentation.navigation.Screens
import eu.wedgess.piholecontrol.utils.UiText
import io.ktor.http.URLProtocol
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.milliseconds

/** PHC-023. The form with the app's own database, session code and HTTP client, against servers like Pi-holes. */
@RunWith(AndroidJUnit4::class)
class SaveConnectionTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    @get:Rule
    val savedStateHandleRule = SavedStateHandleRule()

    private val newPiHole = FakePiHole("New")
    private val home by lazy { piHoles.home.connection }

    @After
    fun tearDown() = newPiHole.close()

    private fun form(
        connection: ConnectionEntity? = null,
        repository: ConnectionRepository = piHoles.connections
    ): ModifyConnectionViewModel {
        savedStateHandleRule.setRoute(Screens.ModifyConnection(connection?.id?.toString()))
        return piHoles.endedAfterwards(
            ModifyConnectionViewModel(
                FetchConnectionByIdUseCase(piHoles.connections),
                piHoles.saveConnectionUseCase(repository),
                DeleteClearTextPasswordsUseCase(repository),
                mockk(),
                savedStateHandleRule.savedStateHandleMock
            )
        )
    }

    private suspend fun editing(connection: ConnectionEntity): ModifyConnectionViewModel = form(connection).also {
        it.on(Event.FetchCurrentConnection)
        it.uiState.awaitFirst { state -> !state.isLoading }
    }

    private suspend fun ModifyConnectionViewModel.on(vararg events: Event) = onMainThread { events.forEach(::onEvent) }

    /** Enters the address and password of [target]. */
    private suspend fun ModifyConnectionViewModel.enter(target: ConnectionEntity) = on(
        Event.OnHostChanged(target.host),
        Event.OnPortChanged(target.port.toString()),
        Event.OnPasswordChanged(target.password)
    )

    private suspend fun ModifyConnectionViewModel.awaitSaved() = sideEffect.awaitFirst()

    private suspend fun ModifyConnectionViewModel.awaitFailure(): Int {
        val dialog = uiState.awaitFirst { it.dialogType is FailedToSaveConnection }.dialogType
        return ((dialog as FailedToSaveConnection).message as UiText.StringResource).id
    }

    private fun stored(connection: ConnectionEntity) = checkNotNull(piHoles.storedConnection(connection))

    private fun session(connection: ConnectionEntity) = checkNotNull(piHoles.storedSession(connection))

    // Creating

    @Test
    fun `a new connection is saved with the session of its test, which stays open`(): Unit = runBlocking {
        val form = form()
        form.enter(newPiHole.connection())
        form.on(Event.OnNameChanged("Attic"), Event.SaveConnection)
        form.awaitSaved()

        val saved = piHoles.connections.fetchActive().getOrThrow()
        assertThat(saved.name).isEqualTo("Attic")
        assertThat(saved.hasSameAccessAs(newPiHole.connection().copy(id = saved.id))).isTrue()
        assertThat(newPiHole.sessions).containsExactly(session(saved))
        assertThat(newPiHole.requests).containsExactly("GET /api/dns/blocking ${session(saved)}")
        assertThat(piHoles.home.server.requestCount + piHoles.office.server.requestCount).isEqualTo(0)
    }

    @Test
    fun `a Pi-hole without a password can be added`(): Unit = runBlocking {
        newPiHole.answerInstead = {
            if (it.method == "POST") {
                json(200, """{"session":{"valid":true,"totp":false,"sid":null,"validity":-1},"took":0.1}""")
            } else {
                json(200, """{"blocking":"enabled","timer":null,"took":0.1}""")
            }
        }
        val form = form()
        form.enter(newPiHole.connection().copy(password = ""))
        form.on(Event.SaveConnection)
        form.awaitSaved()

        assertThat(piHoles.connections.fetchActive().getOrThrow().port).isEqualTo(newPiHole.connection().port)
    }

    // Editing

    @Test
    fun `a new name is saved without a request, and the session stays`(): Unit = runBlocking {
        val before = stored(home)
        val sessionBefore = session(home)
        val form = editing(home)

        form.on(Event.OnNameChanged("New name"), Event.SaveConnection)
        form.awaitSaved()

        assertThat(stored(home)).isEqualTo(before.copy(name = "New name"))
        assertThat(session(home)).isEqualTo(sessionBefore)
        assertThat(piHoles.home.server.requestCount).isEqualTo(0)
    }

    @Test
    fun `a new address is saved after its own Pi-hole accepted its own password`(): Unit = runBlocking {
        val target = newPiHole.connection()
        val form = editing(home)

        form.enter(target)
        form.on(Event.SaveConnection)
        form.awaitSaved()

        assertThat(stored(home).hasSameAccessAs(target.copy(id = home.id))).isTrue()
        assertThat(stored(home).isActive).isTrue()
        assertThat(newPiHole.sessions).containsExactly(session(home))
        assertThat(piHoles.home.server.requestCount).isEqualTo(0)
        assertThat(piHoles.home.server.sessions).containsExactly("session-id")
    }

    @Test
    fun `every kind of access is tested before it is saved`(): Unit = runBlocking {
        val changes = mapOf(
            "path" to Event.OnApiPathChanged("/other"),
            "password" to Event.OnPasswordChanged("wrong"),
            "port" to Event.OnPortChanged("1"),
            "host" to Event.OnHostChanged("nowhere.invalid"),
            "https" to Event.OnProtocolChanged(URLProtocol.HTTPS)
        )
        changes.forEach { (name, change) ->
            // A plain HTTP server that is spoken to in TLS may wait for more, depending on random bytes.
            if (name == "https") piHoles.home.server.close()
            val before = stored(home)
            val form = editing(home)
            form.on(change, Event.SaveConnection)
            form.awaitFailure()
            assertWithMessage(name).that(stored(home)).isEqualTo(before)
        }
    }

    // Failures

    @Test
    fun `a failed test keeps what was saved and what was typed, and says what to check`(): Unit = runBlocking {
        val unauthorized = json(401, """{"error":{"key":"x","message":"2FA token required","hint":null},"took":0.1}""")
        val answers = mapOf<String, Pair<(String) -> MockResponse?, Int>>(
            "password" to Pair({ json(401, FakePiHole.REFUSED_SIGN_IN) }, R.string.connection_failure_sign_in_refused),
            "2FA" to Pair({ unauthorized }, R.string.connection_failure_sign_in_refused),
            "proxy" to Pair({ json(401, "<html>") }, R.string.connection_failure_authentication_required),
            "forbidden" to Pair({ json(403, "<html>") }, R.string.connection_failure_access_denied),
            "path" to Pair({ json(404, "<html>") }, R.string.connection_failure_not_a_pi_hole),
            "other" to Pair({ json(200, "<html>") }, R.string.connection_failure_not_a_pi_hole),
            "other API" to Pair({ json(200, "{}") }, R.string.connection_failure_not_a_pi_hole),
            "seats" to Pair({ json(429, "{}") }, R.string.connection_failure_rate_limited),
            "error" to Pair({ json(502, "<html>") }, R.string.connection_failure_server_error),
            "broken" to Pair({ lostConnection() }, R.string.connection_failure_unreachable),
            "no status" to Pair(
                { method -> json(404, "<html>").takeIf { method == "GET" } },
                R.string.connection_failure_not_a_pi_hole
            )
        )
        val before = stored(home)
        val target = newPiHole.connection()

        answers.forEach { (name, answer) ->
            newPiHole.answerInstead = { answer.first(it.method) }
            val form = editing(home)
            form.enter(target)
            form.on(Event.SaveConnection)

            assertWithMessage(name).that(form.awaitFailure()).isEqualTo(answer.second)
            assertThat(form.uiState.value.input.port).isEqualTo(target.port.toString())
            assertThat(stored(home)).isEqualTo(before)
            assertWithMessage(name).that(newPiHole.sessions).isEmpty()
        }
        assertThat(piHoles.home.server.sessions).containsExactly("session-id")
        assertThat(piHoles.home.server.requestCount).isEqualTo(0)
    }

    @Test
    fun `Retry after a refused password saves once the Pi-hole accepts it`(): Unit = runBlocking {
        val form = editing(home)
        form.enter(newPiHole.connection().copy(password = "wrong"))
        form.on(Event.SaveConnection)
        assertThat(form.awaitFailure()).isEqualTo(R.string.connection_failure_sign_in_refused)
        assertThat(form.uiState.value.isPasswordRefused).isTrue()

        newPiHole.password = "wrong"
        form.on(Event.SaveConnection)
        form.awaitSaved()

        assertThat(stored(home).password).isEqualTo("wrong")
        assertThat(newPiHole.signIns.get()).isEqualTo(2)
    }

    @Test
    fun `Cancel after a failure keeps the edits, and a new password removes its error`(): Unit = runBlocking {
        val form = editing(home)
        form.on(Event.OnPasswordChanged("wrong"), Event.SaveConnection)
        form.awaitFailure()

        form.on(Event.OnDismissDialog)
        assertThat(form.uiState.value.input.password).isEqualTo("wrong")
        assertThat(form.uiState.value.isPasswordRefused).isTrue()
        assertThat(form.uiState.value.canSave).isTrue()
        form.on(Event.OnNameChanged("New name"))
        assertThat(form.uiState.value.isPasswordRefused).isTrue()
        form.on(Event.OnPasswordChanged("wrong2"))

        assertThat(form.uiState.value.isPasswordRefused).isFalse()
        assertThat(stored(home).password).isEqualTo(home.password)
    }

    @Test
    fun `repeated tests that fail leave no session open`(): Unit = runBlocking {
        newPiHole.answerInstead = { json(503, "{}").takeIf { _ -> it.method == "GET" } }
        val form = editing(home)
        form.enter(newPiHole.connection())

        repeat(20) {
            form.on(Event.SaveConnection)
            form.awaitFailure()
            form.on(Event.OnDismissDialog)
        }

        assertThat(newPiHole.signIns.get()).isEqualTo(20)
        assertThat(newPiHole.sessions).isEmpty()
    }

    @Test
    fun `saving an unchanged connection lets a refused sign-in be tried again`(): Unit = runBlocking {
        val password = piHoles.home.server.password
        suspend fun read() = runCatching { piHoles.rulesOf(piHoles.home, FilterRuleTypeEntity.DENY) }
        piHoles.home.server.password = "changed on the Pi-hole"
        piHoles.home.server.expireSession()
        assertThat(read().isFailure).isTrue()
        piHoles.home.server.password = password
        assertThat(read().isFailure).isTrue()

        val form = editing(home)
        form.on(Event.SaveConnection)
        form.awaitSaved()

        assertThat(read().isSuccess).isTrue()
    }

    // While a test is running

    private suspend fun testing(edit: ConnectionEntity = newPiHole.connection()): ModifyConnectionViewModel {
        newPiHole.holdSignIns()
        val form = editing(home)
        form.enter(edit)
        form.on(Event.SaveConnection)
        assertThat(newPiHole.awaitSignIn()).isTrue()
        assertThat(form.uiState.value.dialogType).isInstanceOf(LoadingDialog::class.java)
        return form
    }

    /** The answer comes, and nothing may happen because of it. */
    private suspend fun assertNothingIsSaved() {
        val before = stored(home)
        newPiHole.releaseSignIns()
        awaitUntil { newPiHole.requests.any { it.startsWith("DELETE /api/auth") } }
        delay(100.milliseconds)
        assertThat(stored(home)).isEqualTo(before)
        assertThat(newPiHole.sessions).isEmpty()
    }

    @Test
    fun `cancelling a test saves nothing and closes its session`(): Unit = runBlocking {
        val form = testing()

        form.on(Event.OnDismissDialog)

        assertNothingIsSaved()
        assertThat(form.uiState.value.input.port).isEqualTo(newPiHole.connection().port.toString())
        assertThat(form.uiState.value.canSave).isTrue()
    }

    @Test
    fun `the result of a test does not save what was entered after it started`(): Unit = runBlocking {
        val form = testing()

        form.on(Event.OnHostChanged("nowhere.invalid"))

        assertNothingIsSaved()
        assertThat(form.uiState.value.input.host).isEqualTo("nowhere.invalid")
    }

    @Test
    fun `saving again after Cancel signs in only when the earlier sign-in has ended`(): Unit = runBlocking {
        val form = testing()

        form.on(Event.OnDismissDialog, Event.SaveConnection, Event.OnDismissDialog, Event.SaveConnection)
        delay(200.milliseconds)
        assertThat(newPiHole.signIns.get()).isEqualTo(1)
        newPiHole.releaseSignIns()
        form.awaitSaved()

        assertThat(newPiHole.signIns.get()).isEqualTo(2)
        assertThat(newPiHole.sessions).containsExactly(session(home))
    }

    @Test
    fun `a Cancel that comes when the connection is already written still closes the form`(): Unit = runBlocking {
        lateinit var form: ModifyConnectionViewModel
        val cancelsAfterWriting = object : ConnectionRepository by piHoles.connections {
            override suspend fun insert(connection: ConnectionEntity, sessionId: String) =
                piHoles.connections.insert(connection, sessionId).also { form.onEvent(Event.OnDismissDialog) }
        }
        form = form(repository = cancelsAfterWriting)
        form.enter(newPiHole.connection())

        form.on(Event.OnNameChanged("Attic"), Event.SaveConnection)
        form.awaitSaved()

        assertThat(piHoles.connections.fetchActive().getOrThrow().name).isEqualTo("Attic")
    }

    @Test
    fun `saving twice tests and saves once`(): Unit = runBlocking {
        val form = testing()

        form.on(Event.SaveConnection, Event.SaveConnection)
        newPiHole.releaseSignIns()
        form.awaitSaved()

        assertThat(newPiHole.signIns.get()).isEqualTo(1)
    }

    @Test
    fun `a connection that was edited or removed during the test is not overwritten`(): Unit = runBlocking {
        val changes = listOf<() -> Unit>(
            { piHoles.edit(home.copy(name = "Changed elsewhere")) },
            { piHoles.remove(home) }
        )
        changes.forEach { change ->
            newPiHole.holdSignIns()
            val form = editing(piHoles.connections.fetchById(home.id).getOrThrow())
            form.enter(newPiHole.connection())
            form.on(Event.SaveConnection)
            form.uiState.awaitFirst { it.dialogType is LoadingDialog }
            change()
            val before = stored(home)
            newPiHole.releaseSignIns()

            assertThat(form.awaitFailure()).isEqualTo(R.string.connection_failure_changed)
            assertThat((form.uiState.value.dialogType as FailedToSaveConnection).canRetry).isFalse()
            assertThat(stored(home)).isEqualTo(before)
            assertThat(newPiHole.sessions).isEmpty()
        }
    }

    @Test
    fun `a new name does not overwrite a connection that was changed elsewhere`(): Unit = runBlocking {
        val form = editing(home)
        piHoles.edit(home.copy(name = "Changed elsewhere"))

        form.on(Event.OnNameChanged("New name"), Event.SaveConnection)

        assertThat(form.awaitFailure()).isEqualTo(R.string.connection_failure_changed)
        assertThat(stored(home).name).isEqualTo("Changed elsewhere")
    }

    @Test
    fun `a new connection that cannot be written keeps the form and ends its session`(): Unit = runBlocking {
        val cannotWrite = object : ConnectionRepository by piHoles.connections {
            override suspend fun insert(connection: ConnectionEntity, sessionId: String) =
                Result.failure<Unit>(IllegalStateException("disk full"))
        }
        val form = form(repository = cannotWrite)
        form.enter(newPiHole.connection())

        form.on(Event.OnNameChanged("Attic"), Event.SaveConnection)
        form.awaitFailure()

        assertThat(form.uiState.value.input.name).isEqualTo("Attic")
        assertThat(newPiHole.sessions).isEmpty()
    }

    @Test
    fun `the saved connection goes on working during a test`(): Unit = runBlocking {
        testing()

        val rules = piHoles.rulesOf(piHoles.home, FilterRuleTypeEntity.DENY)

        assertThat(rules).isEmpty()
        assertThat(piHoles.home.server.requests).isNotEmpty()
        assertThat(newPiHole.requests).isEmpty()
        assertThat(piHoles.home.server.signIns.get()).isEqualTo(0)
        newPiHole.releaseSignIns()
    }
}
