package eu.wedgess.piholecontrol.presentation.filters

import TestDispatcherProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.jakewharton.threetenabp.AndroidThreeTen
import eu.wedgess.piholecontrol.data.api.FilterRulesApiServiceImpl
import eu.wedgess.piholecontrol.data.api.requestExecutor
import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType.REGEX_DENY
import eu.wedgess.piholecontrol.data.repository.FilterRulesRepositoryImpl
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.AddFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.RemoveFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.UpdateFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.FetchAllGroupsUseCase
import eu.wedgess.piholecontrol.fakes.FakeConnectionRepository
import eu.wedgess.piholecontrol.fakes.FakeFilterRules
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.filters.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.filters.view.components.FilterDialogs
import eu.wedgess.piholecontrol.presentation.filters.viewmodel.FiltersViewModel
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * PHC-004. Two Pi-holes have the same two rules, which differ only in "+" and a space. The real dialogs, ViewModel, use
 * cases and HTTP client change one rule on one of them.
 */
@RunWith(AndroidJUnit4::class)
class FilterRuleManagementTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val livingRoom = FakePiHole("living-room")
    private val office = FakePiHole("office")
    private val livingRoomRules = rulesOf(livingRoom)
    private val officeRules = rulesOf(office)
    private val livingRoomConnection = livingRoom.connection()
    private val officeConnection = office.connection()
    private val connectionRepository = FakeConnectionRepository(livingRoomConnection, officeConnection)
    private val httpClient = NetworkModule.buildHttpClient(
        NetworkModule.provideOkHttpClient()
    )
    private val filterRulesRepository = FilterRulesRepositoryImpl(
        FilterRulesApiServiceImpl(requestExecutor(httpClient, httpClient)),
        TestDispatcherProvider(io = Dispatchers.IO)
    )
    private lateinit var viewModel: FiltersViewModel

    @Before
    fun setUp() {
        AndroidThreeTen.init(ApplicationProvider.getApplicationContext())
        val fetchAllGroupsUseCase = mockk<FetchAllGroupsUseCase>()
        coEvery { fetchAllGroupsUseCase(any()) } returns Result.success(emptyList<GroupEntity>())
        viewModel = FiltersViewModel(
            addFilterRuleUseCase = AddFilterRuleUseCase(filterRulesRepository),
            removeFilterRuleUseCase = RemoveFilterRuleUseCase(filterRulesRepository),
            updateFilterRuleUseCase = UpdateFilterRuleUseCase(filterRulesRepository),
            fetchAllGroupsUseCase = fetchAllGroupsUseCase,
            confirmedChanges = ConfirmedChanges(),
            observeActiveUserUseCase = ObserveActiveUserUseCase(connectionRepository)
        )
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            PiHoleControlTheme {
                // A labelled text field in a dialog never settles in tests, so they send the events of the form.
                if (uiState.dialogType !is FilterDialogType.RuleForm) {
                    FilterDialogs(dialogType = uiState.dialogType, onEvent = viewModel::onEvent)
                }
            }
        }
    }

    @After
    fun tearDown() {
        httpClient.close()
        livingRoom.close()
        office.close()
    }

    @Test
    fun `the details show the regex rule as it is on the Pi-hole`() {
        openDetails()

        composeRule.onNodeWithText(REGEX).assertExists()
        assertThat(livingRoom.changes).isEmpty()
    }

    @Test
    fun `disabling a regex rule disables that rule`() {
        openEditForm()
        setEnabled(false)
        update()

        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleUpdated("living-room"))
        assertThat(livingRoomRules.isEnabled(REGEX)).isFalse()
        assertOnlyTheChosenRuleDiffers()
    }

    @Test
    fun `enabling a disabled regex rule enables that rule`() {
        val rule = FakeFilterRules.Rule(REGEX_DENY, REGEX)
        livingRoomRules.stored.computeIfPresent(rule) { _, settings -> settings.copy(enabled = false) }

        openEditForm()
        setEnabled(true)
        update()

        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleUpdated("living-room"))
        assertThat(livingRoomRules.isEnabled(REGEX)).isTrue()
        assertOnlyTheChosenRuleDiffers()
    }

    @Test
    fun `changing the text of a regex rule replaces it`() {
        openEditForm()
        viewModel.onEvent(FiltersContract.Event.OnFilterRuleDomainChanged(RENAMED))
        update()

        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleUpdated("living-room"))
        assertThat(livingRoomRules.domains(REGEX_DENY)).containsExactly(RENAMED, SIMILAR)
        assertThat(officeRules.domains(REGEX_DENY)).containsExactly(REGEX, SIMILAR)
    }

    @Test
    fun `cancelling the edit form changes nothing`() {
        openEditForm()
        setEnabled(false)
        viewModel.onEvent(FiltersContract.Event.OnDismissDialog)
        update()

        assertThat(livingRoom.changes).isEmpty()
    }

    @Test
    fun `cancelling the confirmation deletes nothing`() {
        openDeleteConfirmation()
        composeRule.onNodeWithText("Cancel").performClick()

        assertThat(livingRoom.changes).isEmpty()
    }

    @Test
    fun `confirming deletes the regex rule and not the similar one`() {
        openDeleteConfirmation()
        confirmDeletion()

        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleRemoved("living-room"))
        assertThat(livingRoomRules.domains(REGEX_DENY)).containsExactly(SIMILAR)
        assertThat(officeRules.domains(REGEX_DENY)).containsExactly(REGEX, SIMILAR)
    }

    @Test
    fun `a rule shown for one Pi-hole is deleted there after another one is selected`() {
        openDeleteConfirmation()
        select(officeConnection.id)
        confirmDeletion()

        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleRemoved("living-room"))
        assertThat(livingRoomRules.domains(REGEX_DENY)).containsExactly(SIMILAR)
        assertThat(office.requests).isEmpty()
    }

    @Test
    fun `a rule shown for one Pi-hole is changed there after another one is selected`() {
        openEditForm()
        setEnabled(false)
        select(officeConnection.id)
        update()

        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleUpdated("living-room"))
        assertThat(livingRoomRules.isEnabled(REGEX)).isFalse()
        assertThat(office.requests).isEmpty()
    }

    @Test
    fun `a renewed session keeps the Pi-hole and the rule`() {
        openDeleteConfirmation()
        livingRoom.acceptSession("renewed-session-id")
        select(officeConnection.id)
        confirmDeletion()

        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleRemoved("living-room"))
        assertThat(livingRoomRules.domains(REGEX_DENY)).containsExactly(SIMILAR)
        assertThat(office.requests).isEmpty()
    }

    @Test
    fun `trying again after a failure deletes the same rule on the same Pi-hole`() {
        openDeleteConfirmation()
        livingRoom.answerInstead = { FakePiHole.json(500, "{}") }
        confirmDeletion()
        assertThat(messageOfNextEffect()).contains("Failed to remove filter rule")
        livingRoom.answerInstead = { null }
        select(officeConnection.id)

        openDeleteConfirmation()
        confirmDeletion()

        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleRemoved("living-room"))
        assertThat(livingRoomRules.domains(REGEX_DENY)).containsExactly(SIMILAR)
        assertThat(office.requests).isEmpty()
    }

    @Test
    fun `a rule that is already gone is not reported as removed`() {
        openDeleteConfirmation()
        livingRoomRules.stored.clear()
        confirmDeletion()

        assertThat(messageOfNextEffect())
            .isEqualTo("Failed to remove filter rule from living-room: The Pi-hole does not have this item any more.")
    }

    @Test
    fun `a refused change says why in the form`() {
        openEditForm()
        livingRoom.answerSignedIn = { request ->
            if (request.method == "GET") {
                livingRoomRules.answer(request)
            } else {
                FakePiHole.json(200, FakeFilterRules.refused(REGEX, "not valid"))
            }
        }
        update()

        assertThat(problemInForm()).isEqualTo("$REGEX: not valid")
    }

    @Test
    fun `a change without confirmation asks to check it and is not sent again`() {
        openEditForm()
        livingRoom.answerSignedIn = { request ->
            if (request.method == "GET") livingRoomRules.answer(request) else FakePiHole.lostConnection()
        }
        update()

        assertThat(problemInForm()).contains("Check whether it was applied")
        assertThat(livingRoom.changes).hasSize(1)
    }

    @Test
    fun `tapping update twice sends one change`() {
        openEditForm()
        repeat(2) { update() }

        nextEffect()
        assertThat(viewModel.uiState.value.dialogType).isEqualTo(FilterDialogType.None)
        assertThat(livingRoom.changes).hasSize(1)
    }

    private fun rulesOf(piHole: FakePiHole) = FakeFilterRules().apply {
        store(REGEX_DENY, REGEX, SIMILAR)
        piHole.acceptSession("session-id")
        piHole.answerSignedIn = ::answer
    }

    private fun FakeFilterRules.isEnabled(domain: String) =
        stored.getValue(FakeFilterRules.Rule(REGEX_DENY, domain)).enabled

    private fun assertOnlyTheChosenRuleDiffers() {
        assertThat(livingRoomRules.domains(REGEX_DENY)).containsExactly(REGEX, SIMILAR)
        assertThat(livingRoomRules.isEnabled(SIMILAR)).isTrue()
        assertThat(office.requests).isEmpty()
    }

    /** Reads the rule from the living room, as the list does, and taps it. */
    private fun openDetails() {
        val rules = runBlocking {
            filterRulesRepository.fetchFilterRules(livingRoomConnection, FilterRuleTypeEntity.DENY).getOrThrow()
        }
        viewModel.onEvent(FiltersContract.Event.OnFilterRuleItemClick(rules.single { it.domain == REGEX }.toInfo()))
        composeRule.waitForIdle()
    }

    private fun openEditForm() {
        openDetails()
        composeRule.onNodeWithText("Edit").performClick()
        composeRule.waitForIdle()
    }

    private fun setEnabled(enabled: Boolean) =
        viewModel.onEvent(FiltersContract.Event.OnFilterRuleEnabledChanged(enabled))

    private fun update() = viewModel.onEvent(FiltersContract.Event.OnRuleFormConfirmed)

    private fun openDeleteConfirmation() {
        openDetails()
        composeRule.onNodeWithText("Delete rule").performClick()
        composeRule.waitForIdle()
    }

    private fun confirmDeletion() {
        composeRule.onNode(hasText("Delete rule") and hasClickAction()).performClick()
    }

    private fun select(connectionId: UUID) = runBlocking { connectionRepository.setActiveById(connectionId) }

    /** The answer arrives on another thread and is handled on the main thread, so that one has to keep running. */
    private fun nextEffect(): FiltersContract.Effect {
        val effect = CoroutineScope(Dispatchers.IO).async { viewModel.sideEffect.first() }
        composeRule.waitUntil(WAIT_MILLIS) {
            composeRule.waitForIdle()
            effect.isCompleted
        }
        return runBlocking { effect.await() }
    }

    private fun problemInForm(): String {
        composeRule.waitUntil(WAIT_MILLIS) {
            composeRule.waitForIdle()
            (viewModel.uiState.value.dialogType as? FilterDialogType.RuleForm)?.problem != null
        }
        return (viewModel.uiState.value.dialogType as FilterDialogType.RuleForm).problem
            ?.asString(ApplicationProvider.getApplicationContext()).orEmpty()
    }

    private fun messageOfNextEffect() = (nextEffect() as FiltersContract.Effect.Toast).message
        .asString(ApplicationProvider.getApplicationContext())

    private companion object {
        const val WAIT_MILLIS = 10_000L
        const val REGEX = "^ad[0-9]+$"
        const val SIMILAR = "^ad[0-9] $"
        const val RENAMED = "^ad[0-9]+\\.example$"
    }
}
