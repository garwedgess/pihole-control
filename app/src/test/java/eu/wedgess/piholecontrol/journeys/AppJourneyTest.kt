package eu.wedgess.piholecontrol.journeys

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ActivityScenario
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.ManagedPiHole
import eu.wedgess.piholecontrol.initThreeTen
import eu.wedgess.piholecontrol.presentation.splash.SplashActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * The whole app, from its launcher activity to a Pi-hole on a local socket: screens, navigation, view models,
 * repositories, network and storage are the real ones.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class AppJourneyTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject
    lateinit var connections: ConnectionDao

    private lateinit var home: ManagedPiHole
    private lateinit var app: ActivityScenario<SplashActivity>

    @Before
    fun setUp() {
        initThreeTen()
        hilt.inject()
        home = journeyPiHole("Home").apply {
            hosts += "192.0.2.5 nas.home"
            messages[1] = "The load is high"
        }
        runBlocking { connections.insert(home.connection, sessionId = "session-id") }
        app = ActivityScenario.launch(SplashActivity::class.java)
    }

    @After
    fun tearDown() {
        app.close()
        home.close()
    }

    @Test
    fun `the dashboard and the statistics show what the Pi-hole counted`() {
        await("11,253")
        tap("Statistics")
        // One tab each for query types, upstream servers, domains and clients.
        await("AAAA (IPv6)")
        tap("Servers")
        await("Forward Destinations")
        tap("Domains")
        await("chat.avatar.ext.hp.com")
        tap("Clients")
        await("Top Clients (all)")
    }

    @Test
    fun `a logged domain can be blocked from the log`() {
        tap("Logs")
        await("www.gstatic.com")
        compose.onAllNodesWithText("www.gstatic.com").onFirst().performClick()
        tap("Add to Block List")

        await("Domain added to the deny list of Home")
        assertThat(home.rules.domains(PiHoleFilterRuleType.DENY)).contains("www.gstatic.com")
    }

    /** Adding one needs a text field in a dialog, which this kind of test cannot render: the emulator covers it. */
    @Test
    fun `rules are selected and deleted from their list`() {
        home.rules.store(PiHoleFilterRuleType.ALLOW, "good.example.com")
        tap("Filters")
        await("good.example.com")
        compose.onNodeWithText("good.example.com").performTouchInput { longClick() }
        tapNamed("Delete selected")
        tap("Delete rules")

        awaitThat("the rule is gone from the Pi-hole") { home.rules.stored.isEmpty() }
    }

    @Test
    fun `local DNS records and diagnosis messages are managed from Tools`() {
        tap("Tools")
        tap("Local DNS")
        await("nas.home")
        app.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        tap("Diagnosis")
        await("The load is high")
        tapNamed("Dismiss message")

        await("Dismiss the LOAD diagnosis message on Home?")
        tap("Dismiss")

        awaitThat("the message is gone from the Pi-hole") { home.messages.isEmpty() }
    }

    @Test
    fun `settings lead to the connections and to the form of one`() {
        tapNamed("More options")
        tap("Settings")
        tap("Connections")
        tapNamed("Show details")
        tap("Edit")

        await("API Path")
        await(home.connection.host)
    }

    @Test
    fun `choosing another Pi-hole shows its records and none of the first one's`() {
        val office = journeyPiHole("Office").apply { hosts += "192.0.2.9 printer.office" }
        runBlocking {
            connections.insert(office.connection, sessionId = "session-id")
            connections.setActive(home.connection.id)
        }
        try {
            tap("Tools")
            tap("Local DNS")
            await("nas.home")

            runBlocking { connections.setActive(office.connection.id) }

            await("printer.office")
            compose.onNodeWithText("nas.home").assertDoesNotExist()
        } finally {
            office.close()
        }
    }

    @Test
    fun `a deleted connection can be brought back before it is gone`() {
        tapNamed("More options")
        tap("Settings")
        tap("Connections")
        await("Home")
        // Further than the name is wide: the whole row has to move.
        compose.onNodeWithText("Home").performTouchInput { swipeLeft(startX = right, endX = right - width * 8) }
        await("Connection Home has been deleted")
        tap("Undo")

        await("Home")
        assertThat(runBlocking { connections.fetchEvery() }.map { it.name }).containsExactly("Home")
    }

    @Test
    fun `the offer to undo a deletion is still there after the screen is made again`() {
        tapNamed("More options")
        tap("Settings")
        tap("Connections")
        await("Home")
        compose.onNodeWithText("Home").performTouchInput { swipeLeft(startX = right, endX = right - width * 8) }
        await("Connection Home has been deleted")

        app.recreate()

        await("Connection Home has been deleted")
        tap("Undo")
        await("Home")
        assertThat(runBlocking { connections.fetchEvery() }.map { it.name }).containsExactly("Home")
    }

    @Test
    fun `blocking is paused from the shield for a chosen time, and turned on again`() {
        var isBlocking = true
        home.server.answerInstead = { request ->
            if (request.url.encodedPath != "/api/dns/blocking") {
                null
            } else {
                if (request.method == "POST") isBlocking = "false" !in request.body?.utf8().orEmpty()
                val state = if (isBlocking) "enabled" else "disabled"
                json(200, """{"blocking":"$state","timer":null,"took":0.1}""")
            }
        }
        tapNamed("Blocking enabled")
        tap("5 minutes")
        tap("Confirm")
        awaitThat("the Pi-hole stopped blocking") { !isBlocking }

        tapNamed("Blocking disabled")
        tap("Confirm")

        awaitThat("the Pi-hole blocks again") { isBlocking }
    }

    @Test
    fun `a search of the log is asked of the Pi-hole`() {
        tap("Logs")
        await("www.gstatic.com")
        tapNamed("Search logs")
        await("Search for logs…")
        compose.onNode(hasSetTextAction()).performTextInput("gstatic")

        awaitThat("the Pi-hole was searched") {
            // The app waits for the typing to stop, and the test's main thread clock only moves when told to.
            ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
            home.server.targets.any { it.startsWith("/api/queries?") && "gstatic" in it }
        }
    }

    @Test
    fun `a Pi-hole that cannot be reached is said so, and Retry brings the log`() {
        val normal = home.server.answerInstead
        home.server.answerInstead = { request ->
            if (request.url.encodedPath.startsWith("/api/queries")) FakePiHole.lostConnection() else normal(request)
        }
        tap("Logs")
        await("The query log could not be loaded")

        home.server.answerInstead = normal
        tap("Retry")

        await("www.gstatic.com")
    }

    private fun await(text: String) = compose.waitUntil("\"$text\" is shown", TIMEOUT) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    /** For what happens outside the screen. Waiting for idle lets the app's main thread work go on meanwhile. */
    private fun awaitThat(what: String, condition: () -> Boolean) = compose.waitUntil(what, TIMEOUT) {
        compose.waitForIdle()
        condition()
    }

    private fun tap(text: String) {
        await(text)
        compose.onAllNodesWithText(text).onFirst().performClick()
    }

    private fun tapNamed(name: String) {
        compose.waitUntil("\"$name\" is shown", TIMEOUT) {
            compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithContentDescription(name).onFirst().performClick()
    }

    private companion object {
        const val TIMEOUT = 20_000L
    }
}
