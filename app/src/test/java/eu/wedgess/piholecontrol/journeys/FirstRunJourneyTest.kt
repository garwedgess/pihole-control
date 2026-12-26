package eu.wedgess.piholecontrol.journeys

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.fakes.ManagedPiHole
import eu.wedgess.piholecontrol.initThreeTen
import eu.wedgess.piholecontrol.presentation.connections.initial.InitialConnectionActivity
import eu.wedgess.piholecontrol.presentation.splash.SplashActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import javax.inject.Inject

/** A fresh installation, up to the first saved connection. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class FirstRunJourneyTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject
    lateinit var connections: ConnectionDao

    private lateinit var piHole: ManagedPiHole

    @Before
    fun setUp() {
        initThreeTen()
        hilt.inject()
        piHole = journeyPiHole("Home")
    }

    @After
    fun tearDown() = piHole.close()

    @Test
    fun `without a connection the app asks for one`() {
        ActivityScenario.launch(SplashActivity::class.java).use {
            val application = ApplicationProvider.getApplicationContext<android.app.Application>()
            compose.waitUntil("the form is opened", TIMEOUT) {
                compose.waitForIdle()
                shadowOf(application).peekNextStartedActivity()?.component?.className ==
                    InitialConnectionActivity::class.java.name
            }
        }
    }

    /** As after the phone was turned while the form was open. */
    @Test
    fun `a connection is asked for only once`() {
        ActivityScenario.launch(SplashActivity::class.java).use {
            val application = ApplicationProvider.getApplicationContext<android.app.Application>()
            compose.waitUntil("the form is opened", TIMEOUT) {
                compose.waitForIdle()
                shadowOf(application).peekNextStartedActivity() != null
            }
            shadowOf(application).nextStartedActivity

            it.recreate()
            compose.waitForIdle()

            assertThat(shadowOf(application).peekNextStartedActivity()).isNull()
        }
    }

    @Test
    fun `a connection that the Pi-hole accepts is saved`() {
        ActivityScenario.launch(InitialConnectionActivity::class.java).use {
            type("Name", "Home")
            type("Host", piHole.connection.host)
            type("Port", piHole.connection.port.toString())
            type("Password", piHole.server.password)
            compose.onAllNodesWithText("Save")[0].performScrollTo().performClick()

            compose.waitUntil("the connection is stored", TIMEOUT) {
                compose.waitForIdle()
                runBlocking { connections.fetchEvery() }.isNotEmpty()
            }
            assertThat(runBlocking { connections.fetchEvery() }.single().name).isEqualTo("Home")
        }
    }

    @Test
    fun `a wrong password saves nothing, and the right one then does`() {
        ActivityScenario.launch(InitialConnectionActivity::class.java).use {
            type("Name", "Home")
            type("Host", piHole.connection.host)
            type("Port", piHole.connection.port.toString())
            type("Password", "not the password")
            compose.onAllNodesWithText("Save")[0].performScrollTo().performClick()
            await("Not saved")
            assertThat(runBlocking { connections.fetchEvery() }).isEmpty()
            compose.onAllNodesWithText("Cancel")[0].performClick()

            type("Password", piHole.server.password)
            compose.onAllNodesWithText("Save")[0].performScrollTo().performClick()

            compose.waitUntil("the connection is stored", TIMEOUT) {
                compose.waitForIdle()
                runBlocking { connections.fetchEvery() }.isNotEmpty()
            }
        }
    }

    private fun await(text: String) = compose.waitUntil("\"$text\" is shown", TIMEOUT) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun type(label: String, value: String) {
        val field = hasSetTextAction() and hasText(label)
        compose.waitUntil("the $label field is shown", TIMEOUT) {
            compose.onAllNodes(field).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodes(field)[0].performScrollTo().performTextClearance()
        compose.onAllNodes(field)[0].performTextInput(value)
    }

    private companion object {
        const val TIMEOUT = 20_000L
    }
}
