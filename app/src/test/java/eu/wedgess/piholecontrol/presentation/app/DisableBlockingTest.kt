package eu.wedgess.piholecontrol.presentation.app

import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.model.StatusEntity
import eu.wedgess.piholecontrol.domain.repository.StatusRepository
import eu.wedgess.piholecontrol.domain.usecases.app.DisableAdBlockingConditionalUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.DisableAdBlockingUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchAppInfoUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.FetchShouldChangeStatusOnAllConnectionsUseCase
import eu.wedgess.piholecontrol.domain.usecases.app.ObserveNetworkConnectivityUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchAllConnectionsUseCase
import eu.wedgess.piholecontrol.fakes.FakeConnectionRepository
import eu.wedgess.piholecontrol.presentation.app.model.AppDialogType
import eu.wedgess.piholecontrol.presentation.app.model.PiHoleAppInfo
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.AppDialogs
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.components.DISABLE_HOURS_TAG
import eu.wedgess.piholecontrol.presentation.app.view.components.dialog.components.DISABLE_MINUTES_TAG
import eu.wedgess.piholecontrol.presentation.app.viewmodel.AppViewModel
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

/**
 * PHC-005. Drives the real dialog, ViewModel and use cases, and watches what reaches the Pi-hole.
 */
@RunWith(AndroidJUnit4::class)
class DisableBlockingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val livingRoomPiHole = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Living room")
    private val officePiHole = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Office")
    private val connectionRepository = FakeConnectionRepository(livingRoomPiHole, officePiHole)
    private val statusRepository = RecordingStatusRepository()
    private val fetchAppInfoUseCase = mockk<FetchAppInfoUseCase>(relaxed = true)
    private val fetchShouldChangeStatusOnAllConnectionsUseCase =
        mockk<FetchShouldChangeStatusOnAllConnectionsUseCase>()
    private lateinit var viewModel: AppViewModel

    @Before
    fun setUp() {
        every { fetchAppInfoUseCase() } returns flowOf(
            PiHoleAppInfo(
                status = StatusEntity.ENABLED,
                currentConnection = livingRoomPiHole,
                connections = listOf(livingRoomPiHole, officePiHole)
            )
        )
        coEvery { fetchShouldChangeStatusOnAllConnectionsUseCase() } returns false
        val observeNetworkConnectivityUseCase = mockk<ObserveNetworkConnectivityUseCase>()
        every { observeNetworkConnectivityUseCase() } returns flowOf(NetworkConnectionState.Available)
        viewModel = AppViewModel(
            fetchAppInfoUseCase = fetchAppInfoUseCase,
            enableAdBlockingConditionalUseCase = mockk(),
            disableAdBlockingConditionalUseCase = DisableAdBlockingConditionalUseCase(
                fetchShouldChangeStatusOnAllConnectionsUseCase,
                FetchAllConnectionsUseCase(connectionRepository),
                connectionRepository,
                DisableAdBlockingUseCase(statusRepository)
            ),
            setConnectionAsActiveUseCase = mockk(),
            observeNetworkConnectivityUseCase = observeNetworkConnectivityUseCase
        )
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            PiHoleControlTheme {
                AppDialogs(dialogType = uiState.dialogType, onEvent = viewModel::onEvent)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `nothing can be confirmed before a choice is made`() {
        openDialog()

        composeRule.onNodeWithText("Choose how long blocking stays off.").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm").assertIsNotEnabled()
        viewModel.onEvent(AppContract.Event.SetDisabledStatus)

        composeRule.waitForIdle()
        assertThat(statusRepository.requests).isEmpty()
    }

    @Test
    fun `every preset is applied exactly`() {
        mapOf(
            "30 seconds" to 30.seconds,
            "1 minute" to 1.minutes,
            "2 minutes" to 2.minutes,
            "5 minutes" to 5.minutes
        ).forEach { (label, duration) ->
            statusRepository.requests.clear()
            openDialog()
            composeRule.onNodeWithText(label).performClick()
            composeRule.onNodeWithText("Blocking turns back on after $label.").assertIsDisplayed()

            confirm()

            assertThat(statusRepository.requests).containsExactly("Living room" to duration)
        }
    }

    @Test
    fun `a preset replaces a custom time entered before it`() {
        openDialog()
        enterCustomTime(hours = "2", minutes = "30")

        composeRule.onNodeWithText("30 seconds").performClick()
        confirm()

        assertThat(statusRepository.requests).containsExactly("Living room" to 30.seconds)
    }

    @Test
    fun `a custom time replaces a preset selected before it`() {
        openDialog()
        composeRule.onNodeWithText("30 seconds").performClick()

        enterCustomTime(hours = "2", minutes = "30")
        composeRule.onNodeWithText("Blocking turns back on after 2 hours 30 minutes.").assertIsDisplayed()
        confirm()

        assertThat(statusRepository.requests).containsExactly("Living room" to 2.hours + 30.minutes)
    }

    @Test
    fun `an empty or impossible custom time cannot be confirmed`() {
        openDialog()
        composeRule.onNodeWithText("Custom").performClick()
        composeRule.onNodeWithText("Confirm").assertIsNotEnabled()

        composeRule.onNodeWithTag(DISABLE_MINUTES_TAG).performTextInput("0")
        composeRule.onNodeWithText("Confirm").assertIsNotEnabled()
        composeRule.onNodeWithTag(DISABLE_MINUTES_TAG).performTextReplacement("75")

        composeRule.onNodeWithText("Confirm").assertIsNotEnabled()
        composeRule.onNodeWithText("Enter at least 1 minute, and at most 99 hours and 59 minutes.").assertIsDisplayed()
        composeRule.onNodeWithTag(DISABLE_MINUTES_TAG).performTextReplacement("45")
        composeRule.onNodeWithText("Confirm").assertIsEnabled()
    }

    @Test
    fun `text that is not a short number is refused as a whole`() {
        openDialog()
        enterCustomTime(hours = "", minutes = "7")

        listOf("-5", "1e", "123").forEach {
            composeRule.onNodeWithTag(DISABLE_MINUTES_TAG).performTextReplacement(it)
        }

        composeRule.onNodeWithText("Blocking turns back on after 7 minutes.").assertIsDisplayed()
    }

    @Test
    fun `blocking stays off for good only when that is chosen and said`() {
        openDialog()
        composeRule.onNodeWithText("Indefinitely").performClick()

        composeRule.onNodeWithText("Blocking stays off until you turn it on again.").assertIsDisplayed()
        confirm()

        assertThat(statusRepository.requests).containsExactly("Living room" to Duration.INFINITE)
    }

    @Test
    fun `cancelling changes nothing and the next dialog starts empty`() {
        openDialog()
        enterCustomTime(hours = "3", minutes = "0")

        composeRule.onNodeWithText("Cancel").performClick()
        openDialog()

        composeRule.onNodeWithText("Confirm").assertIsNotEnabled()
        composeRule.onNodeWithTag(DISABLE_HOURS_TAG).assertDoesNotExist()
        assertThat(statusRepository.requests).isEmpty()
    }

    @Test
    fun `confirming twice while the first request is running sends one request`() {
        statusRepository.outcome = CompletableDeferred()
        openDialog()
        composeRule.onNodeWithText("5 minutes").performClick()

        repeat(2) { viewModel.onEvent(AppContract.Event.SetDisabledStatus) }

        composeRule.waitForIdle()
        assertThat(statusRepository.requests).hasSize(1)
    }

    @Test
    fun `the status is read again after success and not after failure`() {
        statusRepository.outcome = CompletableDeferred(Result.failure(Exception("refused")))
        openDialog()
        composeRule.onNodeWithText("5 minutes").performClick()
        confirm()
        passRefreshDelay()
        verify(exactly = 0) { fetchAppInfoUseCase.refresh() }
        assertThat(viewModel.uiState.value.dialogType).isEqualTo(AppDialogType.None)

        statusRepository.outcome = CompletableDeferred(Result.success(StatusEntity.DISABLED))
        openDialog()
        composeRule.onNodeWithText("5 minutes").performClick()
        confirm()
        passRefreshDelay()

        verify(exactly = 1) { fetchAppInfoUseCase.refresh() }
    }

    @Test
    fun `the Pi-hole shown when the dialog opened is changed after another one becomes active`() {
        openDialog()
        composeRule.onNodeWithText("5 minutes").performClick()
        runBlocking { connectionRepository.setActiveById(officePiHole.id) }

        confirm()

        assertThat(statusRepository.requests).containsExactly("Living room" to 5.minutes)
    }

    @Test
    fun `every Pi-hole is changed when the setting asks for it`() {
        coEvery { fetchShouldChangeStatusOnAllConnectionsUseCase() } returns true
        openDialog()
        composeRule.onNodeWithText("5 minutes").performClick()

        confirm()

        assertThat(statusRepository.requests)
            .containsExactly("Living room" to 5.minutes, "Office" to 5.minutes)
    }

    private fun openDialog() {
        viewModel.onEvent(AppContract.Event.ShowDisabledStatusDialog)
        composeRule.waitForIdle()
    }

    private fun enterCustomTime(hours: String, minutes: String) {
        composeRule.onNodeWithText("Custom").performClick()
        composeRule.onNodeWithTag(DISABLE_HOURS_TAG).performTextInput(hours)
        composeRule.onNodeWithTag(DISABLE_MINUTES_TAG).performTextInput(minutes)
    }

    private fun passRefreshDelay() = shadowOf(Looper.getMainLooper()).idleFor(1.seconds.toJavaDuration())

    private fun confirm() {
        composeRule.onNodeWithText("Confirm").performClick()
        composeRule.waitForIdle()
    }

    private class RecordingStatusRepository : StatusRepository {
        val requests = mutableListOf<Pair<String, Duration>>()
        var outcome = CompletableDeferred(Result.success(StatusEntity.DISABLED))

        override suspend fun disableAdBlocking(
            activeConnection: ConnectionEntity,
            duration: Duration
        ): Result<StatusEntity> {
            requests += activeConnection.name to duration
            return outcome.await()
        }

        override suspend fun fetchStatus(activeConnection: ConnectionEntity) = error("not used")

        override suspend fun enableAdBlocking(activeConnection: ConnectionEntity) = error("not used")
    }
}
