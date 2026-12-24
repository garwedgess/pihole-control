package eu.wedgess.piholecontrol.presentation.app

import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.domain.usecases.app.ChangeBlockingUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchAppInfoUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchBlockingTargetsUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.ObserveNetworkConnectivityUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import eu.wedgess.piholecontrol.fakes.FakeConnectionRepository
import eu.wedgess.piholecontrol.fakes.refreshed
import eu.wedgess.piholecontrol.presentation.app.model.AppDialogType
import eu.wedgess.piholecontrol.presentation.app.model.PiHoleAppInfo
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.AppDialogs
import eu.wedgess.piholecontrol.presentation.app.viewmodel.AppViewModel
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.IOException
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

/** PHC-009. Changes blocking on three Pi-holes through the real dialogs, ViewModel and use cases. */
@RunWith(AndroidJUnit4::class)
class BlockingChangeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val piHoles = listOf("Living room", "Office", "Garage").map {
        ConnectionEntity.default.copy(id = UUID.randomUUID(), name = it)
    }
    private val connectionRepository = FakeConnectionRepository(*piHoles.toTypedArray())
    private val statusRepository = ScriptedStatusRepository()
    private val appInfo = MutableStateFlow(
        PiHoleAppInfo(
            connections = piHoles,
            currentConnection = piHoles[0],
            blocking = refreshed(BlockingStatus(StatusEntity.DISABLED), piHoles[0])
        )
    )
    private val fetchAppInfoUseCase = mockk<FetchAppInfoUseCase>(relaxed = true)
    private lateinit var viewModel: AppViewModel

    @Before
    fun setUp() {
        every { fetchAppInfoUseCase() } returns appInfo
        val settingsRepository = mockk<SettingsRepository>()
        every { settingsRepository.changeStatusOnAllConnection() } returns flowOf(true)
        val observeNetworkConnectivityUseCase = mockk<ObserveNetworkConnectivityUseCase>()
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        viewModel = AppViewModel(
            fetchAppInfoUseCase = fetchAppInfoUseCase,
            fetchBlockingTargetsUseCase = FetchBlockingTargetsUseCase(
                settingsRepository,
                FetchAllConnectionsUseCase(connectionRepository)
            ),
            changeBlockingUseCase = ChangeBlockingUseCase(statusRepository, mockk(relaxed = true)),
            setConnectionAsActiveUseCase = mockk(),
            observeNetworkConnectivityUseCase = observeNetworkConnectivityUseCase
        )
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            PiHoleControlTheme {
                AppDialogs(dialogType = uiState.dialogType, onEvent = viewModel::onEvent, onEditConnection = {})
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `the dialog names every Pi-hole before anything is sent`() {
        openEnableDialog()

        composeRule.onNodeWithText("Applies to: Living room, Office, Garage").assertIsDisplayed()
        assertThat(statusRepository.requests).isEmpty()
    }

    @Test
    fun `success everywhere closes the dialog and is said once, with the names`() = runBlocking {
        enableEverywhere()

        assertThat(statusRepository.requests).containsExactly("Living room", "Office", "Garage")
        assertThat(viewModel.uiState.value.dialogType).isEqualTo(AppDialogType.None)
        viewModel.sideEffect.test {
            val message = (awaitItem() as AppContract.Effect.ShowMessage).message
            assertThat(message.asString(ApplicationProvider.getApplicationContext()))
                .isEqualTo("Blocking is on: Living room, Office, Garage")
            expectNoEvents()
        }
    }

    @Test
    fun `each Pi-hole is listed with its own result`() {
        statusRepository.fail("Living room", PiHoleRequestException.Unreachable(IOException("marker 192.0.2.1")))
        statusRepository.fail("Garage", PiHoleRequestException.SignInRefused(""))

        enableEverywhere()

        composeRule.onNodeWithText("Not changed everywhere").assertIsDisplayed()
        assertResult("Living room", "Not changed. The Pi-hole could not be reached or refused the change.")
        assertResult("Office", "Blocking is on.")
        assertResult("Garage", "Not changed. Sign-in was refused. Check the password of this connection.")
        composeRule.onAllNodes(hasText("marker", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `a change without confirmation is not called a failure`() {
        piHoles.forEach { statusRepository.fail(it.name, PiHoleRequestException.OutcomeUnknown(IOException())) }

        enableEverywhere()

        composeRule.onNodeWithText("Change not confirmed").assertIsDisplayed()
        assertResult("Office", "No confirmation. The change may have been made.")
    }

    @Test
    fun `failure everywhere is said to be one`() {
        piHoles.forEach { statusRepository.fail(it.name, PiHoleRequestException.Unreachable(IOException())) }

        enableEverywhere()

        composeRule.onNodeWithText("Blocking not changed").assertIsDisplayed()
    }

    @Test
    fun `retrying goes only to the Pi-holes that did not succeed`() {
        statusRepository.fail("Office", PiHoleRequestException.Unreachable(IOException()))
        enableEverywhere()
        statusRepository.requests.clear()
        statusRepository.answers.clear()

        composeRule.onNodeWithText("Retry these").performClick()
        composeRule.waitForIdle()

        assertThat(statusRepository.requests).containsExactly("Office")
        assertThat(viewModel.uiState.value.dialogType).isEqualTo(AppDialogType.None)
    }

    @Test
    fun `retrying an unconfirmed or cancelled change looks before it asks again`() {
        statusRepository.fail("Office", PiHoleRequestException.OutcomeUnknown(IOException()))
        statusRepository.answers["Garage"] = CompletableDeferred()
        enableEverywhere()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        statusRepository.requests.clear()
        statusRepository.answers.clear()
        statusRepository.inEffect += "Office"

        composeRule.onNodeWithText("Retry these").performClick()
        composeRule.waitForIdle()

        assertThat(statusRepository.requests).containsExactly("Garage")
        assertThat(viewModel.uiState.value.dialogType).isEqualTo(AppDialogType.None)
    }

    @Test
    fun `the status is read again after enabling`() {
        enableEverywhere()
        passRefreshDelay()

        verify { fetchAppInfoUseCase.refresh() }
    }

    @Test
    fun `selecting another Pi-hole after the dialog opened does not change the targets`() {
        openEnableDialog()
        runBlocking { connectionRepository.setActiveById(piHoles[2].id) }

        confirm()

        assertThat(statusRepository.requests).containsExactly("Living room", "Office", "Garage")
    }

    @Test
    fun `cancelling keeps what is known and says the rest may have been made`() {
        statusRepository.answers["Garage"] = CompletableDeferred()
        enableEverywhere()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText("Changing blocking…").assertIsDisplayed()
        assertResult("Garage", "Waiting for an answer…")

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Change cancelled").assertIsDisplayed()
        assertResult("Living room", "Blocking is on.")
        assertResult("Garage", "You stopped waiting. The change may have been made.")
        statusRepository.answers.getValue("Garage").complete(Result.success(StatusEntity.ENABLED))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Change cancelled").assertIsDisplayed()
    }

    @Test
    fun `confirming twice sends every change once`() {
        statusRepository.answers["Garage"] = CompletableDeferred()
        openEnableDialog()

        repeat(2) { viewModel.onEvent(AppContract.Event.SetEnabledStatus) }
        viewModel.onEvent(AppContract.Event.RetryBlockingChange)
        viewModel.onEvent(AppContract.Event.ShowEnabledStatusDialog)
        composeRule.waitForIdle()

        assertThat(statusRepository.requests).containsExactly("Living room", "Office", "Garage")
        assertThat(viewModel.uiState.value.dialogType).isInstanceOf(AppDialogType.BlockingChangeProgress::class.java)
    }

    // All Pi-holes are meant, but it is not known which those are

    @Test
    fun `nothing is sent when the list of Pi-holes cannot be read`() {
        connectionRepository.isListUnreadable = true

        openEnableDialog()
        viewModel.onEvent(AppContract.Event.SetEnabledStatus)
        viewModel.onEvent(AppContract.Event.RetryBlockingChange)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("the list of configured Pi-holes could not be loaded", substring = true)
            .assertIsDisplayed()
        assertThat(statusRepository.requests).isEmpty()
    }

    @Test
    fun `loading the list again leads to the usual confirmation for all`() {
        connectionRepository.isListUnreadable = true
        openEnableDialog()

        composeRule.onNodeWithText("Retry").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Retry").assertIsDisplayed()
        connectionRepository.isListUnreadable = false
        composeRule.onNodeWithText("Retry").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Applies to: Living room, Office, Garage").assertIsDisplayed()
        assertThat(statusRepository.requests).isEmpty()
        confirm()
        assertThat(statusRepository.requests).containsExactly("Living room", "Office", "Garage")
    }

    @Test
    fun `changing only the selected Pi-hole is chosen and then confirmed`() {
        connectionRepository.isListUnreadable = true
        openEnableDialog()

        composeRule.onNodeWithText("Only Living room").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Applies to: Living room").assertIsDisplayed()
        assertThat(statusRepository.requests).isEmpty()
        confirm()
        assertThat(statusRepository.requests).containsExactly("Living room")
    }

    @Test
    fun `cancelling after the list could not be read changes nothing`() {
        connectionRepository.isListUnreadable = true
        openEnableDialog()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        assertThat(viewModel.uiState.value.dialogType).isEqualTo(AppDialogType.None)
        assertThat(statusRepository.requests).isEmpty()
    }

    @Test
    fun `without any Pi-hole nothing is sent and nothing can be confirmed`() {
        runBlocking { piHoles.forEach { connectionRepository.deleteById(it.id) } }

        openEnableDialog()

        composeRule.onNodeWithText("No Pi-holes are configured", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Confirm").assertDoesNotExist()
        viewModel.onEvent(AppContract.Event.ChooseSelectedConnectionOnly)
        viewModel.onEvent(AppContract.Event.SetEnabledStatus)
        composeRule.waitForIdle()
        assertThat(statusRepository.requests).isEmpty()
    }

    @Test
    fun `selecting another Pi-hole while the list is loading does not change what the dialog is about`() {
        connectionRepository.listGate = CompletableDeferred()
        connectionRepository.isListUnreadable = true
        viewModel.onEvent(AppContract.Event.ShowEnabledStatusDialog)
        composeRule.waitForIdle()
        appInfo.value = appInfo.value.copy(currentConnection = piHoles[1])
        composeRule.waitForIdle()
        connectionRepository.listGate.complete(Unit)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Only Living room").performClick()
        composeRule.waitForIdle()
        confirm()

        assertThat(statusRepository.requests).containsExactly("Living room")
    }

    @Test
    fun `a Pi-hole added after the dialog opened is not changed`() {
        openEnableDialog()
        runBlocking {
            connectionRepository.insert(piHoles[0].copy(id = UUID.randomUUID(), name = "Attic"), sessionId = "")
        }

        confirm()

        assertThat(statusRepository.requests).containsExactly("Living room", "Office", "Garage")
    }

    @Test
    fun `a Pi-hole removed after the dialog opened is reported and the others are changed`() {
        statusRepository.fail("Office", PiHoleRequestException.ConnectionChanged())

        enableEverywhere()

        assertResult("Living room", "Blocking is on.")
        assertResult("Office", "Not changed. This connection was edited or removed.")
        assertResult("Garage", "Blocking is on.")
    }

    @Test
    fun `results are announced to screen readers`() {
        statusRepository.fail("Office", PiHoleRequestException.Unreachable(IOException()))

        enableEverywhere()

        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assertExists()
    }

    private fun passRefreshDelay() = shadowOf(Looper.getMainLooper()).idleFor(1.seconds.toJavaDuration())

    private fun openEnableDialog() {
        viewModel.onEvent(AppContract.Event.ShowEnabledStatusDialog)
        composeRule.waitForIdle()
    }

    private fun confirm() {
        composeRule.onNodeWithText("Confirm").performClick()
        composeRule.waitForIdle()
    }

    private fun enableEverywhere() {
        openEnableDialog()
        confirm()
    }

    private fun assertResult(name: String, result: String) {
        composeRule.onNode(hasText(name) and hasText(result)).assertExists()
    }

    /** Enables at once, unless [answers] says otherwise for that Pi-hole. */
    private class ScriptedStatusRepository : StatusRepository {
        val requests = mutableListOf<String>()
        val answers = mutableMapOf<String, CompletableDeferred<Result<StatusEntity>>>()

        /** The Pi-holes where the change turns out to have been made. */
        val inEffect = mutableSetOf<String>()

        fun fail(name: String, error: PiHoleRequestException) {
            answers[name] = CompletableDeferred(Result.failure(error))
        }

        override suspend fun enableAdBlocking(activeConnection: ConnectionEntity): Result<StatusEntity> {
            requests += activeConnection.name
            return answers[activeConnection.name]?.await() ?: Result.success(StatusEntity.ENABLED)
        }

        override suspend fun disableAdBlocking(activeConnection: ConnectionEntity, duration: Duration) =
            error("not used")

        override suspend fun fetchStatus(activeConnection: ConnectionEntity) = error("not used")

        override suspend fun isInEffect(connection: ConnectionEntity, change: BlockingChange) =
            Result.success(connection.name in inEffect)
    }
}
