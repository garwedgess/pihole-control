package eu.wedgess.piholecontrol.presentation.connections.modify

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.CertificateDetails
import eu.wedgess.piholecontrol.domain.model.CertificateInspection
import eu.wedgess.piholecontrol.domain.model.CertificateProblem
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.CredentialProblem
import eu.wedgess.piholecontrol.presentation.connections.modify.ModifyConnectionsContract.Event
import eu.wedgess.piholecontrol.presentation.connections.modify.ModifyConnectionsContract.UiState
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType
import eu.wedgess.piholecontrol.presentation.connections.modify.view.ModifyConnectionScreen
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.utils.UiText
import io.ktor.http.URLProtocol
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Date

@RunWith(AndroidJUnit4::class)
class ModifyConnectionScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var uiState by mutableStateOf(UiState.initial())
    private val events = mutableListOf<Event>()

    @Before
    fun setUp() = composeRule.setContent {
        PiHoleControlTheme { ModifyConnectionScreen(uiState, onEvent = { events += it }) }
    }

    private fun show(dialog: ModifyConnectionDialogType) {
        uiState = UiState.initial().copy(dialogType = dialog)
    }

    @Test
    fun `each problem is explained, and Save waits until there is none`() {
        composeRule.onNodeWithText("Save").performScrollTo().assertIsEnabled()
        val input = uiState.input
        val messages = mapOf(
            input.copy(name = "") to "Name cannot be blank",
            input.copy(host = "") to "Host cannot be blank",
            input.copy(host = "http://pi.hole") to
                "Not a host name or IP address. Leave out http://, the port and the path.",
            input.copy(port = "") to "Port cannot be blank",
            input.copy(port = "80a") to "Port must be a number",
            input.copy(port = "65536") to "Port must be between 1 and 65535",
            input.copy(apiPath = "/api?x") to "Not a path. An example is /api, or /pihole/api behind a proxy."
        )

        messages.forEach { (wrongInput, message) ->
            uiState = uiState.copy(input = wrongInput)
            composeRule.onNodeWithText(message).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Save").performScrollTo().assertIsNotEnabled()
        }
    }

    @Test
    fun `there is no realm to fill in, only the user name and password of a proxy`() {
        uiState = uiState.copy(showAdvancedSettings = true)

        composeRule.onNodeWithText("Basic Auth Username").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Basic Auth Realm").assertDoesNotExist()
    }

    @Test
    fun `a refused password is marked`() {
        uiState = UiState.initial().copy(isPasswordRefused = true)

        composeRule.onNodeWithText("The Pi-hole refused this password").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a running test can be cancelled`() {
        show(
            ModifyConnectionDialogType.LoadingDialog(
                UiText.StringResource(R.string.connection_loading_dialog_testing_message)
            )
        )

        composeRule.onNodeWithText("Testing the connection…").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        assertThat(events).containsExactly(Event.OnDismissDialog)
    }

    @Test
    fun `a failed test offers Retry and Cancel, and no way to save without a test`() {
        val message = UiText.StringResource(R.string.connection_failure_unreachable)
        show(ModifyConnectionDialogType.FailedToSaveConnection(message, canRetry = true))

        composeRule.onNodeWithText("Not saved").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        assertThat(events).containsExactly(Event.SaveConnection, Event.OnDismissDialog).inOrder()

        show(ModifyConnectionDialogType.FailedToSaveConnection(message, canRetry = false))
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun `a connection whose password cannot be used says why`() {
        val notes = mapOf(
            CredentialProblem.NotYetSecured to R.string.connection_credentials_not_yet_secured,
            CredentialProblem.Unreadable to R.string.connection_credentials_unreadable,
            CredentialProblem.TemporarilyUnavailable to R.string.connection_credentials_temporarily_unavailable
        )
        notes.forEach { (problem, note) ->
            showSaved(problem)

            composeRule.onNodeWithText(text(note)).performScrollTo().assertExists()
            composeRule.onAllNodesWithText(text(R.string.connection_credentials_delete_old))
                .assertCountEquals(if (problem == CredentialProblem.NotYetSecured) 1 else 0)
        }
    }

    @Test
    fun `an old password that is not encrypted can be deleted from the form`() {
        showSaved(CredentialProblem.NotYetSecured)

        composeRule.onNodeWithText(text(R.string.connection_credentials_delete_old)).performScrollTo().performClick()

        assertThat(events).contains(Event.DeleteClearTextPasswords)
    }

    private fun showSaved(problem: CredentialProblem) {
        val connection = ConnectionEntity.default.copy(credentialProblem = problem)
        uiState = UiState.initial(connection).copy(currentConnection = connection)
        composeRule.waitForIdle()
    }

    private fun text(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun httpsInput(host: String = "pihole.lan") =
        uiState.input.copy(protocol = URLProtocol.HTTPS, host = host, port = "443")

    private fun review(problem: CertificateProblem?, approvedBefore: String? = null) =
        ModifyConnectionDialogType.CertificateReview(
            address = "pihole.lan:443",
            inspection = CertificateInspection(
                CertificateDetails("ab01", "CN=pi.hole", "CN=pi.hole", Date(0), Date(0), listOf("pi.hole")),
                problem
            ),
            approvedBefore = approvedBefore
        )

    @Test
    fun `HTTP is warned about, more strongly beyond the local network, and HTTPS is not`() {
        val plain = "Not encrypted. Others on the network can read the password and your DNS queries."
        val beyond = "This address may be reachable from outside your network."
        uiState = uiState.copy(input = uiState.input.copy(protocol = URLProtocol.HTTP, host = "192.168.1.2"))
        composeRule.onNodeWithText(plain).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(beyond).assertDoesNotExist()

        uiState = uiState.copy(input = uiState.input.copy(host = "pihole.example.com"))
        composeRule.onNodeWithText(beyond).performScrollTo().assertIsDisplayed()

        uiState = uiState.copy(input = httpsInput())
        composeRule.onNodeWithText(plain).assertDoesNotExist()
    }

    @Test
    fun `there is no choice that accepts every certificate`() {
        uiState = uiState.copy(input = httpsInput(), showAdvancedSettings = true)

        composeRule.onNodeWithText("Trust All Certificates", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Also trust authorities installed on this phone").performScrollTo().performClick()
        composeRule.onNodeWithText("Check certificate").performScrollTo().performClick()

        assertThat(events).containsExactly(Event.OnTrustUserAuthoritiesChanged(true), Event.InspectCertificate)
    }

    @Test
    fun `an approved certificate is shown and can be forgotten`() {
        val saved = ConnectionEntity.default.copy(
            protocol = URLProtocol.HTTPS,
            certificateTrust = CertificateTrust.Approved("ab01")
        )
        uiState = uiState.copy(
            currentConnection = saved,
            input = httpsInput().withApproved("ab01"),
            showAdvancedSettings = true
        )

        composeRule.onNodeWithText("AB:01").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Also trust authorities installed on this phone").assertDoesNotExist()
        composeRule.onNodeWithText("Forget certificate").performScrollTo().performClick()

        assertThat(events).containsExactly(Event.OnCertificateForgotten)
    }

    @Test
    fun `a certificate can be trusted or left alone, and shows what it says about itself`() {
        show(review(CertificateProblem.UntrustedIssuer))

        composeRule.onNodeWithText("pihole.lan:443").assertIsDisplayed()
        composeRule.onNodeWithText("AB:01").assertExists()
        composeRule.onNodeWithText("Details").performScrollTo().performClick()
        composeRule.onNodeWithText("Issued by: CN=pi.hole").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Not now").performClick()
        composeRule.onNodeWithText("Trust this certificate").performClick()

        assertThat(events).containsExactly(Event.OnDismissDialog, Event.OnCertificateApproved("ab01")).inOrder()
    }

    @Test
    fun `a certificate that is out of date cannot be trusted`() {
        listOf(CertificateProblem.Expired, CertificateProblem.NotYetValid).forEach {
            show(review(it))

            composeRule.onNodeWithText("Not now").assertIsDisplayed()
            composeRule.onNodeWithText("Trust this certificate").assertDoesNotExist()
        }
    }

    @Test
    fun `a replaced certificate is shown beside the one approved before`() {
        show(review(CertificateProblem.UntrustedIssuer, approvedBefore = "cd02"))

        composeRule.onNodeWithText("This is not the certificate you approved.", substring = true).assertExists()
        composeRule.onNodeWithText("CD:02").assertExists()
        composeRule.onNodeWithText("AB:01").assertExists()
    }

    @Test
    fun `a connection that accepted any certificate says so until its certificate is checked`() {
        val old = ConnectionEntity.default.copy(protocol = URLProtocol.HTTPS, needsCertificateReview = true)
        uiState = uiState.copy(currentConnection = old, input = httpsInput())

        composeRule.onNodeWithText("This connection was set to accept any certificate.", substring = true)
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Check certificate").performScrollTo().performClick()

        assertThat(events).containsExactly(Event.InspectCertificate)
    }

    @Test
    fun `a save that failed for the certificate offers to check it`() {
        show(
            ModifyConnectionDialogType.FailedToSaveConnection(
                message = UiText.StringResource(R.string.certificate_failure_untrusted),
                canRetry = true,
                offersCertificate = true
            )
        )

        composeRule.onNodeWithText("Check certificate").performClick()

        assertThat(events).containsExactly(Event.InspectCertificate)
    }

    @Test
    fun `a certificate that was just trusted is shown before it is saved`() {
        val old = ConnectionEntity.default.copy(protocol = URLProtocol.HTTPS, needsCertificateReview = true)
        uiState = uiState.copy(currentConnection = old, input = httpsInput().withApproved("ab01"))

        composeRule.onNodeWithText("Only this certificate is accepted. Save to apply a change.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("AB:01").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("This connection was set to accept any certificate.", substring = true)
            .assertDoesNotExist()
    }
}
