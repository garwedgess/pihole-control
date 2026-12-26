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
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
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
import java.util.concurrent.CopyOnWriteArrayList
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

    @Inject
    lateinit var driver: AndroidSqliteDriver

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
        assertThat(home.rules.domains(PiHoleFilterRuleType.DENY)).containsExactly("www.gstatic.com")
        assertThat(home.server.changes).containsExactly("POST /api/domains/deny/exact")
    }

    /** Adding one needs a text field in a dialog, which this kind of test cannot render: the emulator covers it. */
    @Test
    fun `only the selected rule is deleted, and only from the Pi-hole that is shown`() {
        val office = journeyPiHole("Office")
        runBlocking {
            connections.insert(office.connection, sessionId = "session-id")
            connections.setActive(home.connection.id)
        }
        listOf(home, office).forEach {
            it.rules.store(PiHoleFilterRuleType.ALLOW, "good.example.com", "kept.example.com")
        }
        try {
            tap("Filters")
            await("good.example.com")
            compose.onNodeWithText("good.example.com").performTouchInput { longClick() }
            tapNamed("Delete selected")
            tap("Delete rules")

            awaitThat("the rule is gone from the Pi-hole") {
                home.rules.domains(PiHoleFilterRuleType.ALLOW) == listOf("kept.example.com")
            }
            await("kept.example.com")
            assertThat(home.server.changes).hasSize(1)
            assertThat(office.server.changes).isEmpty()
            assertThat(office.rules.domains(PiHoleFilterRuleType.ALLOW))
                .containsExactly("good.example.com", "kept.example.com")
        } finally {
            office.close()
        }
    }

    @Test
    fun `only the selected local DNS record is deleted`() {
        home.hosts += "192.0.2.6 printer.home"
        tap("Tools")
        tap("Local DNS")
        await("nas.home")
        compose.onNodeWithText("nas.home").performTouchInput { longClick() }
        tapNamed("Delete selected")
        await("Delete selected local DNS records")
        tap("Delete")

        awaitThat("the record is gone from the Pi-hole") { home.hosts.toList() == listOf("192.0.2.6 printer.home") }
        assertThat(home.server.changes).hasSize(1)

        app.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("Diagnosis")
    }

    /** The form of a group has labelled text fields, which this kind of test cannot render in a dialog. */
    @Test
    fun `groups are switched off from Tools, the Default group only after a confirmation`() {
        home.addGroup(1, "Guests")
        tap("Tools")
        tap("Groups")

        tapNamed("Group Default")
        tap("Cancel")
        assertThat(home.server.changes).isEmpty()

        tapNamed("Group Guests")
        awaitThat("the group is off on the Pi-hole") { home.groups.named("Guests")?.enabled == false }

        tapNamed("Group Default")
        tap("Turn off")
        awaitThat("the Default group is off on the Pi-hole") { home.groups.named("Default")?.enabled == false }
    }

    @Test
    fun `a list is switched off from Tools and an empty tab says so`() {
        home.lists.add("https://lists.example/hosts")
        tap("Tools")
        tap("Lists")
        await("https://lists.example/hosts")

        tapNamed("List https://lists.example/hosts")
        awaitThat("the list is off on the Pi-hole") {
            home.lists.find("https://lists.example/hosts")?.enabled == false
        }
        tap("Allow lists")
        await("No allow lists")

        app.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("Diagnosis")
    }

    @Test
    fun `a diagnosis message is dismissed only after it is confirmed, and the others stay`() {
        home.messages[2] = "The disk is full"
        tap("Tools")
        tap("Diagnosis")
        await("The load is high")
        tapNamed("Dismiss message")
        await("Dismiss the LOAD diagnosis message on Home?")
        assertThat(home.server.changes).isEmpty()
        tap("Dismiss")

        awaitThat("that message is gone from the Pi-hole") {
            home.messages.values.toList() == listOf("The disk is full")
        }
        assertThat(home.server.changes).hasSize(1)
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
        val saved = runBlocking { connections.fetchEvery() }.single()
        tapNamed("More options")
        tap("Settings")
        tap("Connections")
        await("Home")
        // Further than the name is wide: the whole row has to move.
        compose.onNodeWithText("Home").performTouchInput { swipeLeft(startX = right, endX = right - width * 8) }
        await("Connection Home has been deleted")
        tap("Undo")

        await("Home")
        // Everything that was saved, password and selection included.
        awaitThat("the connection is as before") { runBlocking { connections.fetchEvery() } == listOf(saved) }
    }

    @Test
    fun `a deletion that is not undone removes the saved row, password and all`() {
        tapNamed("More options")
        tap("Settings")
        tap("Connections")
        await("Home")
        compose.onNodeWithText("Home").performTouchInput { swipeLeft(startX = right, endX = right - width * 8) }
        await("Connection Home has been deleted")

        awaitThat("the row is gone from the database") {
            compose.mainClock.advanceTimeBy(1_000)
            ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
            storedRows() == 0L
        }
    }

    @Test
    fun `the offer to undo a deletion is still there after the screen is made again`() {
        val saved = runBlocking { connections.fetchEvery() }.single()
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
        awaitThat("the connection is as before") { runBlocking { connections.fetchEvery() } == listOf(saved) }
    }

    @Test
    fun `blocking is paused from the shield for a chosen time, and turned on again`() {
        var isBlocking = true
        val asked = CopyOnWriteArrayList<String>()
        home.server.answerInstead = { request ->
            if (request.url.encodedPath != "/api/dns/blocking") {
                null
            } else {
                if (request.method == "POST") {
                    val body = request.body?.utf8().orEmpty().filterNot { it.isWhitespace() }
                    asked += body
                    isBlocking = "\"blocking\":true" in body
                }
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
        assertThat(asked).hasSize(2)
        assertThat(asked[0]).contains("\"blocking\":false")
        assertThat(asked[0]).contains("\"timer\":300")
        assertThat(asked[1]).contains("\"blocking\":true")
        assertThat(asked[1]).doesNotContain("\"timer\":300")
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

    private fun storedRows(): Long = driver.executeQuery(
        identifier = null,
        sql = "SELECT COUNT(*) FROM Connection",
        mapper = { cursor ->
            cursor.next()
            QueryResult.Value(checkNotNull(cursor.getLong(0)))
        },
        parameters = 0
    ).value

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
