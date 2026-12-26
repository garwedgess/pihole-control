package eu.wedgess.piholecontrol.journeys

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.wedgess.piholecontrol.presentation.connections.initial.InitialConnectionActivity
import eu.wedgess.piholecontrol.presentation.splash.SplashActivity
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The app on a device against a real Pi-hole: what a fake server cannot vouch for. It changes rules and DNS records,
 * so it only runs when it is given a Pi-hole, which must be a disposable one:
 *
 * `-e piholeHost <address> -e piholePort <port> -e piholePassword <password>`
 *
 * It needs an app without a connection, and leaves it that way when it passes. See docs/development/testing.md.
 */
@RunWith(AndroidJUnit4::class)
class RealPiHoleTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val arguments = InstrumentationRegistry.getArguments()

    @Test
    fun rulesAndLocalRecordsAreAddedAndDeletedOnThePiHole() {
        val host = arguments.getString("piholeHost")
        assumeTrue("no disposable Pi-hole was given", host != null)
        connect(host!!, arguments.getString("piholePort", "80"), arguments.getString("piholePassword", ""))

        ActivityScenario.launch(SplashActivity::class.java).use {
            await(hasText("Total Queries"))
            addAndDeleteRule("contract.example.com", isRegex = false)
            // "+" and "\" have to arrive as typed, in the body when adding and in the path when deleting.
            addAndDeleteRule("""(^|\.)a\+b\.example$""", isRegex = true)
            addAndDeleteLocalRecord("contract.home", "192.0.2.10")
            deleteTheConnection()
        }
    }

    private fun connect(host: String, port: String, password: String) {
        ActivityScenario.launch(InitialConnectionActivity::class.java).use {
            type("Name", CONNECTION)
            type("Host", host)
            type("Port", port)
            type("Password", password)
            tap(hasText("Save"))
            // The activity closes itself once the Pi-hole has accepted the connection.
            compose.waitUntil(
                "the connection is saved",
                TIMEOUT
            ) { it.state == androidx.lifecycle.Lifecycle.State.DESTROYED }
        }
    }

    private fun addAndDeleteRule(domain: String, isRegex: Boolean) {
        tap(hasText("Filters"))
        tap(hasText(if (isRegex) "Deny List" else "Allow List"))
        tap(hasContentDescription("Add rule"))
        type("Domain", domain)
        if (isRegex) tap(hasText("Add as regex"))
        tap(hasText("Add"))
        // Until the dialog has closed, its field holds the same text as the new row. The field stops accepting
        // input while the Pi-hole is asked, so it is the dialog itself that has to be gone.
        awaitGone(isDialog())

        longPress(hasText(domain))
        tap(hasContentDescription("Delete selected"))
        tap(hasText("Delete rules"))
        awaitGone(hasText(domain))
    }

    private fun addAndDeleteLocalRecord(domain: String, address: String) {
        tap(hasText("Tools"))
        tap(hasText("Local DNS"))
        tap(hasContentDescription("Add local DNS record"))
        type("Domain", domain)
        type("IP address", address)
        tap(hasText("Add"))
        awaitGone(isDialog())

        longPress(hasText(domain))
        tap(hasContentDescription("Delete selected"))
        tap(hasText("Delete"))
        awaitGone(hasText(domain))
        tap(hasContentDescription("Back"))
    }

    private fun deleteTheConnection() {
        tap(hasContentDescription("More options"))
        tap(hasText("Settings"))
        tap(hasText("Connections"))
        tap(hasContentDescription("Show details"))
        tap(hasText("Delete"))
        // It is deleted for good once the offer to undo it has gone.
        awaitGone(hasText("Undo"))
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil("${matcher.description} is shown", TIMEOUT) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
        return compose.onAllNodes(matcher)[0]
    }

    private fun awaitGone(matcher: SemanticsMatcher) =
        compose.waitUntil("${matcher.description} is gone", TIMEOUT) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()
        }

    private fun tap(matcher: SemanticsMatcher) = await(matcher).performClick()

    /** Through the row's own long-press action, which does not depend on where the row is on the screen. */
    private fun longPress(matcher: SemanticsMatcher) =
        await(matcher and SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick))
            .performSemanticsAction(SemanticsActions.OnLongClick)

    private fun type(label: String, value: String) {
        val field = await(hasSetTextAction() and hasText(label))
        field.performTextClearance()
        field.performTextInput(value)
    }

    private companion object {
        const val CONNECTION = "Contract"
        const val TIMEOUT = 30_000L
    }
}
