package eu.wedgess.piholecontrol.presentation.filters.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleUpdateEntity
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.GroupsNotSaved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.GroupsRemoved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OriginalNotRemoved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.RuleCreatedAgain
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.AddFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.RemoveFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.UpdateFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.FetchAllGroupsUseCase
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import eu.wedgess.piholecontrol.presentation.base.UiStateViewModel
import eu.wedgess.piholecontrol.presentation.base.UiStateViewModelImpl
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.changes.failureNotice
import eu.wedgess.piholecontrol.presentation.common.model.SelectionMode
import eu.wedgess.piholecontrol.presentation.common.model.selectedItems
import eu.wedgess.piholecontrol.presentation.common.model.toggle
import eu.wedgess.piholecontrol.presentation.compose.toFailureText
import eu.wedgess.piholecontrol.presentation.filters.FiltersContract
import eu.wedgess.piholecontrol.presentation.filters.extensions.toBaseFilterRuleType
import eu.wedgess.piholecontrol.presentation.filters.extensions.toDraft
import eu.wedgess.piholecontrol.presentation.filters.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.filters.extensions.withRegexFilterRuleType
import eu.wedgess.piholecontrol.presentation.filters.model.FilterByOption
import eu.wedgess.piholecontrol.presentation.filters.model.FilterDialogType
import eu.wedgess.piholecontrol.presentation.filters.model.FilterRuleDraft
import eu.wedgess.piholecontrol.presentation.filters.model.FilterRuleIdentity
import eu.wedgess.piholecontrol.presentation.filters.model.RuleGroups
import eu.wedgess.piholecontrol.presentation.filters.tab.model.FilterRuleInfo
import eu.wedgess.piholecontrol.presentation.navigation.tabs.FilterTab
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class FiltersViewModel @Inject constructor(
    private val addFilterRuleUseCase: AddFilterRuleUseCase,
    private val removeFilterRuleUseCase: RemoveFilterRuleUseCase,
    private val updateFilterRuleUseCase: UpdateFilterRuleUseCase,
    private val fetchAllGroupsUseCase: FetchAllGroupsUseCase,
    private val confirmedChanges: ConfirmedChanges,
    observeActiveUserUseCase: ObserveActiveUserUseCase
) : ViewModel(),
    EventDrivenViewModel<FiltersContract.Event>,
    SideEffectViewModel<FiltersContract.Effect> by SideEffectViewModelImpl(),
    UiStateViewModel<FiltersContract.UiState> by UiStateViewModelImpl(
        FiltersContract.UiState.initial()
    ) {

    private var currentTabType: FilterTab = FilterTab.AllowList
    private var selectedConnection: ConnectionEntity? = null
    private var loadingGroups: Job? = null

    init {
        observeActiveUserUseCase()
            .onEach { onConnectionSelected(it.getOrNull()) }
            .launchIn(viewModelScope)
    }

    override fun onEvent(event: FiltersContract.Event) {
        when (event) {
            is FiltersContract.Event.OnClearSearchQuery -> handleClearSearchQuery(event.query)

            is FiltersContract.Event.OnSearchExpandedChanged -> updateUiState {
                copy(showSearchView = event.expanded)
            }

            is FiltersContract.Event.OnSearchQueryChanged -> updateUiState {
                copy(searchQuery = event.query)
            }

            FiltersContract.Event.OnShowSearchView -> updateUiState { copy(showSearchView = true) }

            FiltersContract.Event.OnRuleFormConfirmed -> saveRuleForm()

            FiltersContract.Event.OnRetryLoadingGroups -> retryLoadingGroups()

            FiltersContract.Event.OnDeleteFilterRuleConfirmed -> removeRuleAwaitingConfirmation()

            FiltersContract.Event.OnDeleteSelectedFilterRulesClick -> updateUiState {
                val selectedRules = selectionMode.selectedItems()
                if (selectedRules.isEmpty()) {
                    copy(selectionMode = SelectionMode.Inactive)
                } else {
                    copy(dialogType = FilterDialogType.OnConfirmSelectedFiltersDelete(selectedRules))
                }
            }

            FiltersContract.Event.OnDeleteSelectedFilterRulesConfirmed -> removeRulesAwaitingConfirmation()

            FiltersContract.Event.OnClearSelection -> updateUiState {
                copy(selectionMode = SelectionMode.Inactive)
            }

            FiltersContract.Event.OnDismissDialog -> updateUiState {
                copy(dialogType = FilterDialogType.None)
            }

            is FiltersContract.Event.OnFilterRuleItemClick ->
                if (uiState.value.selectionMode is SelectionMode.Active) {
                    updateUiState { copy(selectionMode = selectionMode.toggle(event.item.identity)) }
                } else {
                    openDetails(event.item)
                }

            is FiltersContract.Event.OnFilterRuleItemLongClick -> updateUiState {
                copy(selectionMode = selectionMode.toggle(event.item.identity))
            }

            FiltersContract.Event.AddFilterRuleClick -> openFormToAdd()

            is FiltersContract.Event.OnFilterTabChanged -> handleTabChange(event.type)

            is FiltersContract.Event.OnDeleteFilterRuleClick -> updateUiState {
                copy(dialogType = FilterDialogType.OnConfirmFilterDelete(filterRule = event.rule))
            }

            is FiltersContract.Event.OnEditFilterRuleClick -> openFormToEdit(event.rule)

            FiltersContract.Event.OnDismissFilterBy -> updateUiState {
                copy(showFilterByMenu = false)
            }

            FiltersContract.Event.OnShowFilterByMenu -> updateUiState {
                copy(showFilterByMenu = true)
            }

            is FiltersContract.Event.OnFilterByOptionClick -> handleFilterOptionClick(event.option)

            is FiltersContract.Event.OnFilterRuleCommentChanged ->
                updateDraft { copy(comment = event.comment) }

            is FiltersContract.Event.OnFilterRuleDomainChanged ->
                updateDraft { copy(domain = event.domain) }

            is FiltersContract.Event.OnFilterRuleEnabledChanged ->
                updateDraft { copy(enabled = event.enabled) }

            is FiltersContract.Event.OnFilterRuleGroupsChanged ->
                updateDraft { copy(groups = event.groups.map { it.id }.toSet()) }

            is FiltersContract.Event.OnFilterRuleRegexChanged ->
                updateDraft { copy(type = type.toBaseFilterRuleType().withRegexFilterRuleType(event.isRegex)) }
        }
    }

    private fun onConnectionSelected(connection: ConnectionEntity?) {
        // What is selected carries its connection, so any edit, even of the name, sets it apart from the list.
        if (connection != selectedConnection) updateUiState { copy(selectionMode = SelectionMode.Inactive) }
        selectedConnection = connection
    }

    private fun openFormToAdd() {
        val connection = selectedConnection ?: return
        updateUiState {
            copy(
                dialogType = FilterDialogType.RuleForm(
                    connection = connection,
                    draft = FilterRuleDraft(type = currentTabType.toFilterRuleType())
                )
            )
        }
        loadGroups(connection)
    }

    private fun openDetails(rule: FilterRuleInfo) {
        updateUiState { copy(dialogType = FilterDialogType.ShowFilterRuleInfo(rule)) }
        loadGroups(rule.connection)
    }

    private fun openFormToEdit(rule: FilterRuleInfo) {
        val groupsInDetails = (uiState.value.dialogType as? FilterDialogType.ShowFilterRuleInfo)
            ?.takeIf { it.filterRule == rule }
            ?.groups as? RuleGroups.Loaded
        updateUiState {
            copy(
                dialogType = FilterDialogType.RuleForm(
                    connection = rule.connection,
                    draft = rule.toDraft(),
                    original = rule,
                    groups = groupsInDetails ?: RuleGroups.Loading
                )
            )
        }
        if (groupsInDetails == null) loadGroups(rule.connection)
    }

    private fun retryLoadingGroups() {
        val form = uiState.value.dialogType as? FilterDialogType.RuleForm ?: return
        updateUiState { copy(dialogType = form.copy(groups = RuleGroups.Loading)) }
        loadGroups(form.connection)
    }

    private fun loadGroups(connection: ConnectionEntity) {
        loadingGroups?.cancel()
        loadingGroups = viewModelScope.launch {
            val groups = fetchAllGroupsUseCase(connection).fold(
                onSuccess = { RuleGroups.Loaded(it) },
                onFailure = {
                    Timber.e(it, "Failed to fetch groups")
                    RuleGroups.Unavailable
                }
            )
            updateUiState { copy(dialogType = dialogType.withGroupsOf(connection, groups)) }
        }
    }

    /** A dialog that belongs to another Pi-hole must not get these groups: their numbers mean something else there. */
    private fun FilterDialogType.withGroupsOf(connection: ConnectionEntity, groups: RuleGroups) = when (this) {
        is FilterDialogType.RuleForm -> if (this.connection == connection) {
            copy(groups = groups, draft = if (original == null) draft.withDefaultGroup(groups) else draft)
        } else {
            this
        }

        is FilterDialogType.ShowFilterRuleInfo ->
            if (filterRule.connection == connection) copy(groups = groups) else this

        else -> this
    }

    /** Suggests the group that Pi-hole itself uses for new rules, if it is on. The user sees it and can change it. */
    private fun FilterRuleDraft.withDefaultGroup(available: RuleGroups): FilterRuleDraft {
        val defaultGroup = (available as? RuleGroups.Loaded)?.groups
            ?.find { it.id == GroupEntity.DEFAULT_ID && it.enabled }
        return if (groups.isEmpty() && defaultGroup != null) copy(groups = setOf(defaultGroup.id)) else this
    }

    private fun handleFilterOptionClick(option: FilterByOption) {
        updateUiState {
            val newOptions = toggleFilterOption(
                previouslySelectedOptions = when (currentTabType) {
                    is FilterTab.AllowList -> allowSelectedFilterBy
                    is FilterTab.DenyList -> denySelectedFilterBy
                },
                option = option,
                availableOptions = filterByOptions
            )
            when (currentTabType) {
                is FilterTab.AllowList -> copy(
                    allowSelectedFilterBy = newOptions,
                    showFilterByMenu = false
                )

                is FilterTab.DenyList -> copy(
                    denySelectedFilterBy = newOptions,
                    showFilterByMenu = false
                )
            }
        }
    }

    private fun handleTabChange(tabType: FilterTab) {
        this.currentTabType = tabType
        val newOptions = FilterByOption.getByTab(tabType)

        updateUiState {
            copy(filterByOptions = newOptions, selectedTabType = tabType)
        }
    }

    private fun toggleFilterOption(
        previouslySelectedOptions: List<FilterByOption>,
        option: FilterByOption,
        availableOptions: List<FilterByOption>
    ): List<FilterByOption> {
        val newOptions = previouslySelectedOptions.toMutableList()
        val otherOption = availableOptions.firstOrNull { it != option }

        if (newOptions.contains(option)) {
            newOptions.remove(option)
        } else {
            newOptions.add(option)
        }

        return if (newOptions.isEmpty() && otherOption != null) {
            newOptions.add(otherOption)
            newOptions.toList()
        } else {
            newOptions.toList()
        }
    }

    /**
     * Deletes the rule named in the open confirmation dialog, and nothing else. Closing the dialog
     * first means a second tap finds no confirmation and sends no request.
     */
    private fun removeRuleAwaitingConfirmation() {
        val confirmation = uiState.value.dialogType as? FilterDialogType.OnConfirmFilterDelete ?: return
        updateUiState { copy(dialogType = FilterDialogType.None) }
        val rule = confirmation.filterRule
        val piHole = rule.connection.name
        fun failed(error: Throwable) = FiltersContract.Effect.Toast.RuleRemovalFailed(piHole, error.toFailureText())
        viewModelScope.launch {
            confirmedChanges.carryOut<Result<Unit>>({ it.failureNotice { error -> failed(error).message } }) {
                removeFilterRuleUseCase(rule.connection, rule.domain, rule.type)
            }
                .onFailure {
                    Timber.e(it, "Failed to remove filter rule")
                    emitSideEffect(failed(it))
                }
                .onSuccess { emitSideEffect(FiltersContract.Effect.Toast.RuleRemoved(piHole)) }
        }
    }

    /** Deletes the rules that were confirmed. The selection is over then, also for a rule that could not be deleted. */
    private fun removeRulesAwaitingConfirmation() {
        val confirmation = uiState.value.dialogType as? FilterDialogType.OnConfirmSelectedFiltersDelete ?: return
        updateUiState { copy(dialogType = FilterDialogType.None, selectionMode = SelectionMode.Inactive) }
        val rules = confirmation.rules
        val piHole = rules.first().connection.name
        fun partly(failed: Int) =
            FiltersContract.Effect.Toast.SelectedRulesRemovalFailed(piHole, failed, rules.size)
        viewModelScope.launch {
            val failed = confirmedChanges.carryOut<List<FilterRuleIdentity>>(
                { notDeleted -> partly(notDeleted.size).message.takeIf { notDeleted.isNotEmpty() } }
            ) {
                rules.filter { rule ->
                    removeFilterRuleUseCase(rule.connection, rule.domain, rule.type)
                        .onFailure { Timber.e(it, "Failed to remove a selected filter rule") }
                        .isFailure
                }
            }
            emitSideEffect(
                if (failed.isEmpty()) {
                    FiltersContract.Effect.Toast.SelectedRulesRemoved(piHole)
                } else {
                    partly(failed.size)
                }
            )
            nameNotDeleted(rules.first().connection, failed)
        }
    }

    /** Unless another Pi-hole was selected or another dialog was opened in the meantime. */
    private fun nameNotDeleted(connection: ConnectionEntity, failed: List<FilterRuleIdentity>) {
        val isStillShown = selectedConnection?.hasSameAccessAs(connection) == true
        if (failed.isNotEmpty() && isStillShown && uiState.value.dialogType == FilterDialogType.None) {
            val notDeleted = FilterDialogType.SelectedRulesNotDeleted(connection.name, failed.map { it.domain })
            updateUiState { copy(dialogType = notDeleted) }
        }
    }

    /** The form stays open until the Pi-hole confirmed the rule, so that a failure does not lose the input. */
    private fun saveRuleForm() {
        val form = (uiState.value.dialogType as? FilterDialogType.RuleForm)?.takeIf { it.canConfirm } ?: return
        val savingForm = form.copy(isSaving = true, problem = null)
        updateUiState { copy(dialogType = savingForm) }
        val piHole = form.connection.name
        viewModelScope.launch {
            confirmedChanges.carryOut<Result<Unit>>(
                { it.failureNotice { error -> savingForm.toFailureToast(error).message } }
            ) { save(form) }
                .onSuccess {
                    replaceIfOpen(savingForm, FilterDialogType.None)
                    emitSideEffect(
                        if (form.original == null) {
                            FiltersContract.Effect.Toast.RuleAdded(piHole)
                        } else {
                            FiltersContract.Effect.Toast.RuleUpdated(piHole)
                        }
                    )
                }
                .onFailure {
                    Timber.e(it, "Failed to save filter rule")
                    showProblem(savingForm, it)
                }
        }
    }

    private suspend fun save(form: FilterDialogType.RuleForm): Result<Unit> {
        val draft = form.draft
        val chosenGroups = form.chosenGroups.map { it.id }
        return if (form.original == null) {
            addFilterRuleUseCase(form.connection, draft.domain, chosenGroups, draft.comment, draft.type)
        } else {
            updateFilterRuleUseCase(
                FilterRuleUpdateEntity(
                    connection = form.connection,
                    originalDomain = form.original.domain,
                    domain = draft.domain,
                    groups = chosenGroups.takeUnless { form.keepsGroups },
                    shownGroups = form.original.groups,
                    comment = draft.comment,
                    enabled = draft.enabled,
                    originalType = form.original.type,
                    type = draft.type
                )
            )
        }
    }

    private fun showProblem(savingForm: FilterDialogType.RuleForm, error: Throwable) {
        val savedRule = (error as? GroupsNotSaved)?.savedRule?.toInfo()
        val nextDialog = when {
            // The form no longer matches what the Pi-hole has, so saving it again would not help.
            error is OriginalNotRemoved || error is RuleCreatedAgain -> FilterDialogType.None

            savedRule != null -> savingForm.toChooseGroupsAgain(savedRule)

            error is GroupsRemoved -> savingForm.toChooseRemovedGroups(error.currentRule.toInfo())

            else -> savingForm.copy(isSaving = false, problem = error.toFailureText())
        }
        val isFormOpen = replaceIfOpen(savingForm, nextDialog)
        if (isFormOpen && nextDialog is FilterDialogType.RuleForm) {
            if (nextDialog.groups == RuleGroups.Loading) loadGroups(savingForm.connection)
            viewModelScope.emitSideEffect(FiltersContract.Effect.RefreshRules)
        } else {
            viewModelScope.emitSideEffect(savingForm.toFailureToast(error))
        }
    }

    private fun FilterDialogType.RuleForm.toFailureToast(error: Throwable): FiltersContract.Effect.Toast {
        val piHole = connection.name
        val wasPartlySaved = error is GroupsNotSaved || error is OriginalNotRemoved || error is RuleCreatedAgain
        return when {
            wasPartlySaved -> FiltersContract.Effect.Toast.RulePartlySaved(piHole, error.toFailureText())
            original == null -> FiltersContract.Effect.Toast.RuleAddFailed(piHole, error.toFailureText())
            else -> FiltersContract.Effect.Toast.RuleUpdateFailed(piHole, error.toFailureText())
        }
    }

    /** From now on the form shows that the rule has no group. Whoever saves it like that has been told. */
    private fun FilterDialogType.RuleForm.toChooseRemovedGroups(currentRule: FilterRuleInfo) = copy(
        original = currentRule,
        draft = draft.copy(groups = emptySet()),
        groups = RuleGroups.Loading,
        isSaving = false,
        problem = UiText.StringResource(R.string.filters_problem_groups_removed)
    )

    /** Goes on with the rule that the Pi-hole did save, because adding it again would be refused. */
    private fun FilterDialogType.RuleForm.toChooseGroupsAgain(savedRule: FilterRuleInfo): FilterDialogType.RuleForm {
        val isReplacement = original != null && original.identity != savedRule.identity
        return copy(
            original = savedRule,
            draft = draft.copy(domain = savedRule.domain),
            groups = RuleGroups.Loading,
            isSaving = false,
            problem = UiText.StringResource(
                if (isReplacement) {
                    R.string.filters_problem_groups_of_new_version_not_saved
                } else {
                    R.string.filters_problem_groups_not_saved
                }
            )
        )
    }

    /** Leaves the dialogs alone if the user closed this form while it was being saved. */
    private fun replaceIfOpen(savingForm: FilterDialogType.RuleForm, dialog: FilterDialogType): Boolean {
        val openForm = uiState.value.dialogType as? FilterDialogType.RuleForm
        val isOpen = openForm?.copy(groups = savingForm.groups) == savingForm
        if (isOpen) updateUiState { copy(dialogType = dialog) }
        return isOpen
    }

    private fun handleClearSearchQuery(query: String) {
        if (query.isEmpty()) {
            updateUiState { copy(showSearchView = false) }
        } else {
            updateUiState { copy(searchQuery = "") }
        }
    }

    private fun updateDraft(change: FilterRuleDraft.() -> FilterRuleDraft) {
        val form = uiState.value.dialogType as? FilterDialogType.RuleForm ?: return
        if (!form.isSaving) updateUiState { copy(dialogType = form.copy(draft = form.draft.change())) }
    }
}
