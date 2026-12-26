package eu.wedgess.piholecontrol.journeys

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isOff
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

    /** Each change is checked by asking the Pi-hole itself, not by what the app shows afterwards. */
    @Test
    fun groupsAndListsAreManagedOnThePiHole() {
        val host = arguments.getString("piholeHost")
        assumeTrue("no disposable Pi-hole was given", host != null)
        val port = arguments.getString("piholePort", "80")
        val password = arguments.getString("piholePassword", "")
        connect(host!!, port, password)

        DisposablePiHole("http://$host:$port/api", password).use { piHole ->
            ActivityScenario.launch(SplashActivity::class.java).use {
                await(hasText("Total Queries"))
                tap(hasText("Tools"))
                addRenameAndSwitchAGroup(piHole)
                addSwitchAndDeleteLists(piHole)
                deleteTheGroup(piHole)
                deleteTheConnection()
            }
        }
    }

    /** The way to the Pi-hole is slowed, so that the screen is gone long before the change has been sent. */
    @Test
    fun aConfirmedChangeIsMadeAfterTheScreenIsLeft() {
        val host = arguments.getString("piholeHost")
        assumeTrue("no disposable Pi-hole was given", host != null)
        val port = arguments.getString("piholePort", "80")
        val password = arguments.getString("piholePassword", "")

        SlowRoute(host!!, port.toInt()).use { route ->
            DisposablePiHole("http://$host:$port/api", password).use { piHole ->
                connect(SlowRoute.ADDRESS, route.localPort.toString(), password)
                ActivityScenario.launch(SplashActivity::class.java).use {
                    await(hasText("Total Queries"))
                    tap(hasText("Tools"))
                    tap(hasText("Groups"))
                    tap(hasContentDescription("Add group"))
                    type("Name", LEFT_GROUP)
                    tap(hasText("Save"))
                    awaitGone(isDialog())
                    await(hasContentDescription("Group $LEFT_GROUP") and isEnabled())

                    route.delayMillis = DELAY
                    tap(hasContentDescription("Group $LEFT_GROUP"))
                    leaveTheScreen()
                    check(piHole.group(LEFT_GROUP)?.enabled == true) { "the change was sent before the screen closed" }
                    awaitOnPiHole("the group is off") { piHole.group(LEFT_GROUP)?.enabled == false }

                    route.delayMillis = 0
                    tap(hasText("Groups"))
                    await(hasContentDescription("Group $LEFT_GROUP") and isOff() and isEnabled())
                    tap(hasText(LEFT_GROUP))
                    tap(hasText("Delete group") and hasClickAction())
                    await(hasText("This cannot be undone", substring = true))
                    route.delayMillis = DELAY
                    tap(hasText("Delete group") and hasClickAction())
                    leaveTheScreen()
                    check(piHole.group(LEFT_GROUP) != null) { "the deletion was sent before the screen closed" }
                    awaitOnPiHole("the group is deleted") { piHole.group(LEFT_GROUP) == null }

                    route.delayMillis = 0
                    deleteTheConnection()
                }
            }
        }
    }

    /** Goes back, and lets the transition end: only then is the screen's ViewModel gone. */
    private fun leaveTheScreen() {
        tap(hasContentDescription("Back"))
        await(hasText("Local DNS"))
        compose.mainClock.advanceTimeBy(TRANSITION)
        awaitGone(hasContentDescription("Add group"))
        compose.waitForIdle()
    }

    private fun addRenameAndSwitchAGroup(piHole: DisposablePiHole) {
        tap(hasText("Groups"))
        tap(hasContentDescription("Add group"))
        type("Name", FIRST_NAME)
        tap(hasText("Save"))
        awaitGone(isDialog())
        awaitOnPiHole("the group is added") { piHole.group(FIRST_NAME)?.enabled == true }

        // A name that is taken is refused by Pi-hole 6.0 in another way than by later versions.
        tap(hasContentDescription("Add group"))
        type("Name", FIRST_NAME)
        tap(hasText("Save"))
        await(hasText("already has this one", substring = true))
        tap(hasText("Cancel"))

        tap(hasText(FIRST_NAME))
        type("Name", GROUP)
        type("Comment", "renamed")
        tap(hasText("Save"))
        awaitGone(isDialog())
        awaitOnPiHole("the group is renamed") {
            piHole.group(GROUP)?.comment == "renamed" && piHole.group(FIRST_NAME) == null
        }

        tap(hasContentDescription("Group $GROUP"))
        awaitOnPiHole("the group is off") { piHole.group(GROUP)?.enabled == false }
        await(hasContentDescription("Group $GROUP") and isOff() and isEnabled())
        tap(hasContentDescription("Group $GROUP"))
        awaitOnPiHole("the group is on") { piHole.group(GROUP)?.enabled == true }

        tap(hasContentDescription("Group Default"))
        tap(hasText("Turn off"))
        awaitOnPiHole("the Default group is off") { piHole.group("Default")?.enabled == false }
        await(hasContentDescription("Group Default") and isOff() and isEnabled())
        tap(hasContentDescription("Group Default"))
        awaitOnPiHole("the Default group is on") { piHole.group("Default")?.enabled == true }
        tap(hasContentDescription("Back"))
    }

    private fun addSwitchAndDeleteLists(piHole: DisposablePiHole) {
        tap(hasText("Lists"))
        addSwitchAndDeleteList(piHole, "block")
        tap(hasText("Allow lists"))
        addSwitchAndDeleteList(piHole, "allow")
        tap(hasContentDescription("Back"))
    }

    private fun addSwitchAndDeleteList(piHole: DisposablePiHole, type: String) {
        val groupId = checkNotNull(piHole.group(GROUP)).id
        tap(hasContentDescription("Add $type list"))
        type("Address", LIST)
        // Both the Default group and the new one.
        tap(hasText("Group") and hasSetTextAction().not())
        tap(hasText(GROUP))
        pressBack()
        tap(hasText("Save"))
        awaitGone(isDialog())
        awaitOnPiHole("the $type list is added with both groups") {
            piHole.list(LIST, type)?.groups == setOf(0, groupId)
        }

        tap(hasContentDescription("List $LIST"))
        awaitOnPiHole("the $type list is off") { piHole.list(LIST, type)?.enabled == false }
        await(hasContentDescription("List $LIST") and isOff() and isEnabled())

        tap(hasText(LIST))
        type("Comment", "edited")
        tap(hasText("Save"))
        awaitGone(isDialog())
        awaitOnPiHole("the $type list is edited and keeps the rest") {
            piHole.list(LIST, type)?.let {
                it.comment == "edited" && !it.enabled && it.groups == setOf(0, groupId)
            } == true
        }

        tap(hasText(LIST))
        tap(hasText("Delete list") and hasClickAction())
        await(hasText("This cannot be undone", substring = true))
        tap(hasText("Delete list") and hasClickAction())
        awaitOnPiHole("the $type list is deleted") { piHole.list(LIST, type) == null }
        awaitGone(hasText(LIST))
    }

    private fun deleteTheGroup(piHole: DisposablePiHole) {
        tap(hasText("Groups"))
        tap(hasText(GROUP))
        tap(hasText("Delete group") and hasClickAction())
        await(hasText("This cannot be undone", substring = true))
        tap(hasText("Delete group") and hasClickAction())
        awaitOnPiHole("the group is deleted") { piHole.group(GROUP) == null }
        awaitGone(hasText(GROUP))
        tap(hasContentDescription("Back"))
    }

    private fun awaitOnPiHole(what: String, isTrue: () -> Boolean) = compose.waitUntil(what, TIMEOUT) { isTrue() }

    private fun pressBack() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(GLOBAL_ACTION_BACK)
        compose.waitForIdle()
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
        const val DELAY = 3_000L
        const val TRANSITION = 1_000L
        const val LEFT_GROUP = "Left behind"
        const val FIRST_NAME = "Visitors"
        const val GROUP = "Visitors /?#+"
        const val LIST = "http://lists.invalid/hosts.txt?token=a+b"
    }
}
