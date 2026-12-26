package eu.wedgess.piholecontrol.presentation.filters

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleUpdateEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.repository.FilterRulesRepository
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.RemoveFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.FetchAllGroupsUseCase
import eu.wedgess.piholecontrol.fakes.FakeConnectionRepository
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.filters.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.filters.view.components.FilterDialogs
import eu.wedgess.piholecontrol.presentation.filters.viewmodel.FiltersViewModel
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.utils.UiText
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/**
 * PHC-001. Drives the real dialogs, ViewModel and use case, and watches what reaches the Pi-hole.
 */
@RunWith(AndroidJUnit4::class)
class FilterRuleDeletionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val livingRoomPiHole = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Living room")
    private val officePiHole = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Office")
    private val connectionRepository = FakeConnectionRepository(livingRoomPiHole, officePiHole)
    private val filterRulesRepository = RecordingFilterRulesRepository()
    private val rule = FilterRuleEntity(
        connection = livingRoomPiHole,
        id = 7,
        enabled = true,
        comment = null,
        dateAdded = "2026-01-01 10:00:00",
        dateModified = "2026-01-01 10:00:00",
        domain = "ads.example",
        groups = listOf(0),
        type = FilterRuleTypeEntity.DENY
    ).toInfo()
    private lateinit var viewModel: FiltersViewModel

    @Before
    fun setUp() {
        val fetchAllGroupsUseCase = mockk<FetchAllGroupsUseCase>()
        coEvery { fetchAllGroupsUseCase(any()) } returns Result.success(emptyList<GroupEntity>())
        viewModel = FiltersViewModel(
            addFilterRuleUseCase = mockk(),
            removeFilterRuleUseCase = RemoveFilterRuleUseCase(filterRulesRepository),
            updateFilterRuleUseCase = mockk(),
            fetchAllGroupsUseCase = fetchAllGroupsUseCase,
            confirmedChanges = ConfirmedChanges(),
            observeActiveUserUseCase = ObserveActiveUserUseCase(connectionRepository)
        )
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            PiHoleControlTheme {
                FilterDialogs(dialogType = uiState.dialogType, onEvent = viewModel::onEvent)
            }
        }
    }

    @Test
    fun `opening the details offers no generic confirmation and deletes nothing`() {
        openDetails()

        composeRule.onNodeWithText("Filter rule").assertIsDisplayed()
        composeRule.onNodeWithText("ads.example").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm").assertDoesNotExist()
        assertThat(filterRulesRepository.removals).isEmpty()
    }

    @Test
    fun `closing the details deletes nothing`() {
        openDetails()

        composeRule.onNodeWithText("Close").performClick()

        composeRule.onNodeWithText("Filter rule").assertDoesNotExist()
        assertThat(filterRulesRepository.removals).isEmpty()
    }

    @Test
    fun `editing from the details deletes nothing`() {
        openDetails()
        // A labelled text field in a dialog never lets the test clock settle.
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("Edit").performClick()

        assertThat(viewModel.uiState.value.dialogType).isInstanceOf(FilterDialogType.RuleForm::class.java)
        assertThat(filterRulesRepository.removals).isEmpty()
    }

    @Test
    fun `delete rule in the details asks first and names the rule`() {
        openDetails()

        composeRule.onNodeWithText("Delete rule").performClick()

        composeRule.onNodeWithText(
            "Delete the rule for ads.example from Living room? This cannot be undone."
        ).assertIsDisplayed()
        assertThat(filterRulesRepository.removals).isEmpty()
    }

    @Test
    fun `cancelling the confirmation keeps the rule`() {
        openDeleteConfirmation()

        composeRule.onNodeWithText("Cancel").performClick()

        assertThat(viewModel.uiState.value.dialogType).isEqualTo(FilterDialogType.None)
        assertThat(filterRulesRepository.removals).isEmpty()
    }

    @Test
    fun `confirming deletes exactly that rule and reports success`() {
        openDeleteConfirmation()

        confirmDeletion()

        assertThat(filterRulesRepository.removals)
            .containsExactly(Removal("Living room", "ads.example", FilterRuleTypeEntity.DENY))
        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleRemoved("Living room"))
    }

    @Test
    fun `a refused deletion is reported as a failure`() {
        filterRulesRepository.outcome = CompletableDeferred(
            Result.failure(PiHoleRequestException.ChangeRefused("refused"))
        )
        openDeleteConfirmation()

        confirmDeletion()

        val reason = UiText.DynamicString("refused")
        assertThat(nextEffect()).isEqualTo(FiltersContract.Effect.Toast.RuleRemovalFailed("Living room", reason))
    }

    @Test
    fun `confirming twice while the first request is running sends one request`() {
        filterRulesRepository.outcome = CompletableDeferred()
        openDeleteConfirmation()

        repeat(2) { viewModel.onEvent(FiltersContract.Event.OnDeleteFilterRuleConfirmed) }

        composeRule.waitForIdle()
        assertThat(filterRulesRepository.removals).hasSize(1)
    }

    @Test
    fun `confirming without an open confirmation does nothing`() {
        openDetails()

        viewModel.onEvent(FiltersContract.Event.OnDeleteFilterRuleConfirmed)
        viewModel.onEvent(FiltersContract.Event.OnDeleteSelectedFilterRulesConfirmed)

        composeRule.waitForIdle()
        assertThat(filterRulesRepository.removals).isEmpty()
    }

    @Test
    fun `a finished deletion leaves a dialog opened in the meantime alone`() {
        val runningDeletion = CompletableDeferred<Result<Unit>>()
        filterRulesRepository.outcome = runningDeletion
        openDeleteConfirmation()
        confirmDeletion()
        val otherRule = rule.copy(id = 8, domain = "other.example")
        viewModel.onEvent(FiltersContract.Event.OnFilterRuleItemClick(otherRule))

        runningDeletion.complete(SUCCESS)

        composeRule.waitForIdle()
        composeRule.onNodeWithText("other.example").assertIsDisplayed()
    }

    @Test
    fun `the rule is deleted on the Pi-hole it was read from after another one becomes active`() {
        openDeleteConfirmation()
        runBlocking { connectionRepository.setActiveById(officePiHole.id) }

        confirmDeletion()

        assertThat(filterRulesRepository.removals.single().piHoleName).isEqualTo("Living room")
    }

    @Test
    fun `selected rules are deleted once each and only after confirmation`() {
        val secondRule = rule.copy(id = 8, domain = "tracker.example")
        listOf(rule, secondRule).forEach {
            viewModel.onEvent(FiltersContract.Event.OnFilterRuleItemLongClick(it))
        }
        viewModel.onEvent(FiltersContract.Event.OnDeleteSelectedFilterRulesClick)
        composeRule.waitForIdle()
        assertThat(filterRulesRepository.removals).isEmpty()

        composeRule.onNode(hasText("Delete rules") and hasClickAction()).performClick()
        viewModel.onEvent(FiltersContract.Event.OnDeleteSelectedFilterRulesConfirmed)

        composeRule.waitForIdle()
        assertThat(filterRulesRepository.removals.map { it.domain })
            .containsExactly("ads.example", "tracker.example")
    }

    private fun openDetails() {
        viewModel.onEvent(FiltersContract.Event.OnFilterRuleItemClick(rule))
        composeRule.waitForIdle()
    }

    private fun openDeleteConfirmation() {
        openDetails()
        composeRule.onNodeWithText("Delete rule").performClick()
        composeRule.waitForIdle()
    }

    private fun confirmDeletion() {
        composeRule.onNode(hasText("Delete rule") and hasClickAction()).performClick()
        composeRule.waitForIdle()
    }

    private fun nextEffect() = runBlocking { withTimeout(5.seconds) { viewModel.sideEffect.first() } }

    private data class Removal(val piHoleName: String, val domain: String, val type: FilterRuleTypeEntity)

    private class RecordingFilterRulesRepository : FilterRulesRepository {
        val removals = mutableListOf<Removal>()
        var outcome = CompletableDeferred(SUCCESS)

        override suspend fun removeFilterRule(
            activeConnection: ConnectionEntity,
            domain: String,
            domainType: FilterRuleTypeEntity
        ): Result<Unit> {
            removals += Removal(activeConnection.name, domain, domainType)
            return outcome.await()
        }

        override suspend fun fetchFilterRules(
            activeConnection: ConnectionEntity,
            domainType: FilterRuleTypeEntity
        ) = error("not used")

        override suspend fun addFilterRule(
            activeConnection: ConnectionEntity,
            domain: String,
            groups: List<Int>,
            comment: String?,
            domainType: FilterRuleTypeEntity,
            enabled: Boolean
        ) = error("not used")

        override suspend fun updateFilterRule(
            activeConnection: ConnectionEntity,
            update: FilterRuleUpdateEntity
        ) = error("not used")
    }

    private companion object {
        val SUCCESS = Result.success(Unit)
    }
}
