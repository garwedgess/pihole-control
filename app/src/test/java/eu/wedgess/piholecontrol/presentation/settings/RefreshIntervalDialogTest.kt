package eu.wedgess.piholecontrol.presentation.settings

import TestDispatcherProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.core.DataStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.model.UserPreferences
import eu.wedgess.piholecontrol.data.repository.SettingsRepositoryImpl
import eu.wedgess.piholecontrol.data.utils.serializers.UserPreferencesSerializer
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.settings.FetchAppPreferencesUseCase
import eu.wedgess.piholecontrol.domain.usecases.settings.UpdateRefreshIntervalUseCase
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.settings.view.SettingsScreen
import eu.wedgess.piholecontrol.presentation.settings.viewmodel.SettingsViewModel
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PHC-012. Drives the real settings screen, ViewModel and repository on preferences kept in memory.
 */
@RunWith(AndroidJUnit4::class)
class RefreshIntervalDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val preferences = InMemoryPreferences()

    @Test
    fun `an empty field cannot be confirmed and does not crash`() {
        openDialog()

        enter("")

        confirmButton().assertIsNotEnabled().performClick()
        assertThat(preferences.savedInterval).isEqualTo(5_000L)
    }

    @Test
    fun `zero and values above the maximum are explained and not saved`() {
        openDialog()

        listOf("0", "61", "99").forEach {
            enter(it)
            composeRule.onNodeWithText("Enter a number from 1 to 60.").assertIsDisplayed()
            confirmButton().assertIsNotEnabled()
        }

        assertThat(preferences.savedInterval).isEqualTo(5_000L)
    }

    @Test
    fun `input that is not a short number leaves the text as it was`() {
        openDialog()
        enter("12")

        listOf("-3", "abc", " ", "99999999999999999999").forEach(::enter)

        composeRule.onNode(hasSetTextAction()).assertTextEquals("12")
        confirmButton().assertIsEnabled()
    }

    @Test
    fun `the smallest and largest value can be saved`() {
        mapOf("1" to 1_000L, "60" to 60_000L).forEach { (text, savedInterval) ->
            openDialog()
            enter(text)

            confirmButton().performClick()
            composeRule.waitForIdle()

            assertThat(preferences.savedInterval).isEqualTo(savedInterval)
            composeRule.onNodeWithText("Confirm").assertDoesNotExist()
            composeRule.onNodeWithText("$text seconds").assertIsDisplayed()
        }
    }

    @Test
    fun `cancelling keeps the saved value and the next dialog starts from it`() {
        openDialog()
        enter("42")

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Data Refresh Interval").performClick()

        assertThat(preferences.savedInterval).isEqualTo(5_000L)
        composeRule.onNode(hasSetTextAction()).assertTextEquals("5")
    }

    @Test
    fun `an invalid value saved by an older version is shown as the default`() {
        preferences.data.value = preferences.data.value.toBuilder().setRefreshTime(0).build()

        openDialog()

        composeRule.onNode(hasSetTextAction()).assertTextEquals("5")
        confirmButton().assertIsEnabled()
    }

    private var isScreenShown = false

    private fun openDialog() {
        if (!isScreenShown) showScreen()
        composeRule.onNodeWithText("Data Refresh Interval").performClick()
        composeRule.waitForIdle()
    }

    private fun showScreen() {
        val settingsRepository = SettingsRepositoryImpl(preferences, TestDispatcherProvider())
        val observeActiveUserUseCase = mockk<ObserveActiveUserUseCase>()
        every { observeActiveUserUseCase() } returns flowOf(Result.success(ConnectionEntity.default))
        val viewModel = SettingsViewModel(
            fetchAppPreferencesUseCase = FetchAppPreferencesUseCase(settingsRepository),
            observeActiveUserUseCase = observeActiveUserUseCase,
            updateRefreshIntervalUseCase = UpdateRefreshIntervalUseCase(settingsRepository),
            updateDynamicThemeUseCase = mockk(),
            updateSelectedThemeUseCase = mockk(),
            updateStatusChangeOnAllConnectionsUseCase = mockk()
        )
        composeRule.setContent {
            val uiResult by viewModel.uiResult.collectAsState()
            PiHoleControlTheme {
                (uiResult as? UIResult.Loaded)?.let { SettingsScreen(uiState = it.data, onEvent = viewModel::onEvent) }
            }
        }
        composeRule.waitForIdle()
        isScreenShown = true
    }

    private fun enter(text: String) = composeRule.onNode(hasSetTextAction()).performTextReplacement(text)

    private fun confirmButton() = composeRule.onNodeWithText("Confirm")

    private class InMemoryPreferences : DataStore<UserPreferences> {
        override val data = MutableStateFlow(UserPreferencesSerializer.defaultValue)
        val savedInterval get() = data.value.refreshTime

        override suspend fun updateData(transform: suspend (t: UserPreferences) -> UserPreferences): UserPreferences =
            transform(data.value).also { data.value = it }
    }
}
