package eu.wedgess.piholecontrol.presentation.app

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.BlockingChange
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OutcomeUnknown
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.Unreachable
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.RefreshFailure.Reason
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.domain.usecases.app.ChangeBlockingUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchAppInfoUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchBlockingTargetsUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.ObserveNetworkConnectivityUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import eu.wedgess.piholecontrol.fakes.FakeConnectionRepository
import eu.wedgess.piholecontrol.fakes.notRefreshed
import eu.wedgess.piholecontrol.fakes.refreshed
import eu.wedgess.piholecontrol.presentation.app.model.PiHoleAppInfo
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.AppDialogs
import eu.wedgess.piholecontrol.presentation.app.viewmodel.AppViewModel
import eu.wedgess.piholecontrol.presentation.common.components.CurrentConnectionStatus
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** PHC-008. A tap on the shield when it is not known whether the Pi-hole blocks, with the real shield and dialogs. */
@RunWith(AndroidJUnit4::class)
class UnconfirmedBlockingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val home = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Home")
    private val office = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Office")
    private val connectionRepository = FakeConnectionRepository(home, office)
    private val statusRepository = RecordingStatusRepository()
    private val appInfo = MutableStateFlow(
        PiHoleAppInfo(
            connections = listOf(home, office),
            currentConnection = home,
            blocking = refreshed(BlockingStatus(StatusEntity.ENABLED), home)
                .copy(failure = RefreshFailure(Reason.Unreachable))
        )
    )
    private val fetchAppInfoUseCase = mockk<FetchAppInfoUseCase>(relaxed = true) {
        every { this@mockk() } returns appInfo
    }
    private val settingsRepository = mockk<SettingsRepository>()
    private val editedConnections = mutableListOf<ConnectionEntity>()
    private lateinit var viewModel: AppViewModel

    @Before
    fun setUp() {
        every { settingsRepository.changeStatusOnAllConnection() } returns flowOf(false)
        viewModel = AppViewModel(
            fetchAppInfoUseCase = fetchAppInfoUseCase,
            fetchBlockingTargetsUseCase = FetchBlockingTargetsUseCase(
                settingsRepository,
                FetchAllConnectionsUseCase(connectionRepository)
            ),
            changeBlockingUseCase = ChangeBlockingUseCase(statusRepository, mockk(relaxed = true)),
            setConnectionAsActiveUseCase = mockk(),
            observeNetworkConnectivityUseCase = mockk<ObserveNetworkConnectivityUseCase> {
                every { this@mockk() } returns flowOf(NetworkConnectionState.Available)
            }
        )
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            PiHoleControlTheme {
                Column {
                    uiState.appBarState.currentConnection?.let {
                        CurrentConnectionStatus(
                            modifier = Modifier,
                            currentConnection = it,
                            blocking = uiState.appBarState.blocking,
                            connections = emptyList(),
                            onConnectionClick = {},
                            onStatusClick = { viewModel.onEvent(AppContract.Event.OnBlockingStatusClick) }
                        )
                    }
                    AppDialogs(uiState.dialogType, viewModel::onEvent, onEditConnection = { editedConnections += it })
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun tapShield() {
        composeRule.onNodeWithContentDescription("Last known status", substring = true).performClick()
        composeRule.waitForIdle()
    }

    private fun tap(text: String) {
        composeRule.onNodeWithText(text).performClick()
        composeRule.waitForIdle()
    }

    private fun signInWasRefused() {
        appInfo.value = appInfo.value.copy(
            blocking = refreshed(BlockingStatus(StatusEntity.ENABLED), home)
                .copy(failure = RefreshFailure(Reason.SignInRefused))
        )
        composeRule.waitForIdle()
    }

    @Test
    fun `both changes are offered by name, with what is known`() {
        tapShield()

        composeRule.onNodeWithText("Whether Home is blocking now could not be confirmed. ", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Last known status: blocking enabled.").assertIsDisplayed()
        composeRule.onNodeWithText("Enable blocking").assertIsDisplayed()
        composeRule.onNodeWithText("Disable blocking").assertIsDisplayed()
        assertThat(statusRepository.requests).isEmpty()
    }

    @Test
    fun `enabling asks for its own confirmation and names the Pi-hole`() {
        tapShield()
        tap("Enable blocking")
        composeRule.onNodeWithText("Applies to: Home").assertIsDisplayed()
        assertThat(statusRepository.requests).isEmpty()

        tap("Confirm")

        assertThat(statusRepository.requests).containsExactly("enable Home")
    }

    @Test
    fun `disabling uses exactly the chosen time`() {
        tapShield()
        tap("Disable blocking")
        tap("5 minutes")
        tap("Confirm")

        assertThat(statusRepository.requests).containsExactly("disable Home ${5.minutes}")
    }

    @Test
    fun `cancelling at either step sends nothing`() {
        tapShield()
        tap("Cancel")
        tapShield()
        tap("Enable blocking")
        tap("Cancel")

        assertThat(statusRepository.requests).isEmpty()
        composeRule.onNodeWithText("Enable blocking").assertDoesNotExist()
    }

    @Test
    fun `the change goes to the Pi-hole that the dialog was about`() {
        tapShield()
        appInfo.value = appInfo.value.copy(currentConnection = office, blocking = notRefreshed(connection = office))
        composeRule.waitForIdle()

        tap("Enable blocking")
        tap("Confirm")

        assertThat(statusRepository.requests).containsExactly("enable Home")
    }

    @Test
    fun `a failure and an unknown outcome are told apart, and nothing is repeated`() {
        statusRepository.outcome = Result.failure(Unreachable(IOException()))
        tapShield()
        tap("Enable blocking")
        tap("Confirm")
        composeRule.onNodeWithText("Blocking not changed").assertIsDisplayed()
        tap("Close")

        statusRepository.outcome = Result.failure(OutcomeUnknown(IOException()))
        tapShield()
        tap("Enable blocking")
        tap("Confirm")
        composeRule.onNodeWithText("Change not confirmed").assertIsDisplayed()

        assertThat(statusRepository.requests).containsExactly("enable Home", "enable Home")
    }

    /** An accepted change is no reading of the status. The shield follows the next answer of the Pi-hole. */
    @Test
    fun `after a change the shield still says what was last read`() {
        tapShield()
        tap("Disable blocking")
        tap("5 minutes")
        tap("Confirm")

        composeRule.onNodeWithContentDescription("Pi-hole unavailable. Last known status: blocking enabled.")
            .assertIsDisplayed()
    }

    @Test
    fun `a refused sign-in leads to the connection, and offers no change that cannot work`() {
        signInWasRefused()
        tapShield()

        composeRule.onNodeWithText("The app could not sign in to Home.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Enable blocking").assertDoesNotExist()
        tap("Edit connection")

        assertThat(editedConnections).containsExactly(home)
        composeRule.onNodeWithText("Edit connection").assertDoesNotExist()
    }

    @Test
    fun `signing in again is tried once, when the user asks`() {
        signInWasRefused()
        tapShield()
        verify(exactly = 0) { fetchAppInfoUseCase.retry() }

        tap("Retry")

        verify(exactly = 1) { fetchAppInfoUseCase.retry() }
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun `other Pi-holes can still be changed when all are meant`() {
        every { settingsRepository.changeStatusOnAllConnection() } returns flowOf(true)
        signInWasRefused()
        tapShield()
        composeRule.onNodeWithText("You can still attempt to change your other Pi-holes.").assertIsDisplayed()

        tap("Enable blocking")

        composeRule.onNodeWithText("Applies to: Home, Office").assertIsDisplayed()
    }

    @Test
    fun `when all are meant and their list cannot be read nothing is sent`() {
        every { settingsRepository.changeStatusOnAllConnection() } returns flowOf(true)
        connectionRepository.isListUnreadable = true
        tapShield()

        tap("Disable blocking")

        composeRule.onNodeWithText("the list of configured Pi-holes could not be loaded", substring = true)
            .assertIsDisplayed()
        assertThat(statusRepository.requests).isEmpty()
    }

    @Test
    fun `with a confirmed status the shield offers the opposite`() {
        appInfo.value = appInfo.value.copy(blocking = refreshed(BlockingStatus(StatusEntity.DISABLED), home))
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Blocking disabled").performClick()
        composeRule.waitForIdle()
        tap("Confirm")

        assertThat(statusRepository.requests).containsExactly("enable Home")
    }

    private class RecordingStatusRepository : StatusRepository {
        val requests = mutableListOf<String>()
        var outcome: Result<StatusEntity>? = null

        override suspend fun enableAdBlocking(activeConnection: ConnectionEntity): Result<StatusEntity> {
            requests += "enable ${activeConnection.name}"
            return outcome ?: Result.success(StatusEntity.ENABLED)
        }

        override suspend fun disableAdBlocking(
            activeConnection: ConnectionEntity,
            duration: Duration
        ): Result<StatusEntity> {
            requests += "disable ${activeConnection.name} $duration"
            return outcome ?: Result.success(StatusEntity.DISABLED)
        }

        override suspend fun fetchStatus(activeConnection: ConnectionEntity) = error("not used")

        override suspend fun isInEffect(connection: ConnectionEntity, change: BlockingChange) = error("not used")
    }
}
