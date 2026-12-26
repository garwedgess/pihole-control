package eu.wedgess.piholecontrol.presentation.logs.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.LogEntryStatus
import eu.wedgess.piholecontrol.domain.model.LogsRequest
import eu.wedgess.piholecontrol.domain.model.PiHoleLogsEntity
import eu.wedgess.piholecontrol.domain.model.QueryLog
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.AddRuleForQueryUseCase
import eu.wedgess.piholecontrol.domain.usecases.logs.FetchLogFilterSuggestionsUseCase
import eu.wedgess.piholecontrol.domain.usecases.logs.FetchLogsUseCase
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModel
import eu.wedgess.piholecontrol.presentation.base.SideEffectViewModelImpl
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.changes.failureNotice
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.stateOfSelectedPiHole
import eu.wedgess.piholecontrol.presentation.compose.toFailureText
import eu.wedgess.piholecontrol.presentation.compose.toUIResult
import eu.wedgess.piholecontrol.presentation.logs.LogsContract
import eu.wedgess.piholecontrol.presentation.logs.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryInfo
import eu.wedgess.piholecontrol.presentation.logs.model.LogSorting
import eu.wedgess.piholecontrol.presentation.logs.model.LogsDialogType
import eu.wedgess.piholecontrol.presentation.logs.model.PickerType
import eu.wedgess.piholecontrol.utils.UiText
import eu.wedgess.piholecontrol.utils.extensions.toEpochSeconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class LogsViewModel @Inject constructor(
    private val fetchLogsUseCase: FetchLogsUseCase,
    private val fetchLogsFilterSuggestionsUseCase: FetchLogFilterSuggestionsUseCase,
    private val addRuleForQueryUseCase: AddRuleForQueryUseCase,
    private val confirmedChanges: ConfirmedChanges,
    observeActiveUserUseCase: ObserveActiveUserUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel(),
    EventDrivenViewModel<LogsContract.Event>,
    SideEffectViewModel<LogsContract.Effect> by SideEffectViewModelImpl() {

    private val _uiState = MutableStateFlow(LogsContract.UiState.initial())

    /** Sorting, dialogs and the live switch, which work whether or not there is a log to show. */
    val viewState = _uiState.asStateFlow()
    private val _bottomSheetUiState = MutableStateFlow(LogsContract.BottomSheetUiState.initial())
    val bottomSheetUiState = _bottomSheetUiState.asStateFlow()
    private val _searchUiState = MutableStateFlow(LogsContract.SearchUiState.initial())
    val searchUiState = _searchUiState.asStateFlow()
    private var loadingFilterSuggestions: Job? = null

    init {
        viewModelScope.launch {
            LogViewMemory(savedStateHandle)
                .keep(followSelection(observeActiveUserUseCase()), _bottomSheetUiState, _searchUiState, _uiState)
        }
    }

    /**
     * Gives the filters to the selected Pi-hole, also while the log is not on screen. The clients go when that is
     * another one, or the same one reached in another way.
     */
    private fun followSelection(selection: Flow<Result<ConnectionEntity>>) = selection.onEach { selected ->
        val piHole = selected.getOrNull()
        _bottomSheetUiState.update { current ->
            val previous = current.piHole
            val isSame = previous == null || piHole != null && previous.hasSameAccessAs(piHole)
            val kept = if (isSame) current else current.withoutClients()
            kept.copy(piHole = piHole ?: previous)
        }
    }

    /** What was typed, once the typing has stopped. Clearing the search takes effect at once. */
    @OptIn(FlowPreview::class)
    private val searchQuery = _searchUiState
        .map { it.searchQuery }
        .distinctUntilChanged()
        .debounce { if (it.isEmpty()) 0L else SEARCH_PAUSE_MILLIS }

    private val request = combine(_bottomSheetUiState, searchQuery) { sheetState, query ->
        LogsRequest(
            limit = sheetState.logsLimit,
            status = sheetState.selectedLogEntryStatus,
            query = query,
            clientIp = sheetState.selectedClientIp,
            clientName = sheetState.selectedClientName,
            queryType = sheetState.selectedQueryType,
            advancedStatus = sheetState.selectedAdvancedStatus,
            from = sheetState.filterFromTime,
            until = sheetState.filterToTime
        )
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiResult =
        request
            .flatMapLatest { fetchLogsUseCase(it, isLive = _uiState.map { state -> state.liveLogging }) }
            .combine(_uiState) { logs, uiState ->
                logs.toUIResult(
                    errorTitle = UiText.StringResource(R.string.logs_error_title),
                    onRetry = fetchLogsUseCase::retry
                ) { log ->
                    if (log.entries.isEmpty()) {
                        UIResult.Empty(log.toEmptyType())
                    } else {
                        UIResult.Loaded(
                            uiState.copy(
                                logs = log.entries.sortBy(uiState.sorting).map { it.toInfo() },
                                unreadableEntries = log.unreadableEntries
                            )
                        )
                    }
                }
            }
            .onStart { fetchLogFilterSuggestions() }
            // Otherwise every visit would leave a copy behind that asks again after each switch.
            .onCompletion { loadingFilterSuggestions?.cancel() }
            .stateOfSelectedPiHole(
                viewModelScope,
                observeActiveUserUseCase(),
                UIResult.Loading(ResultType.Loading.WithTitle())
            )

    private fun fetchLogFilterSuggestions() {
        loadingFilterSuggestions?.cancel()
        loadingFilterSuggestions = fetchLogsFilterSuggestionsUseCase()
            .onEach { suggestionsResult ->
                suggestionsResult.onSuccess { suggestions ->
                    _bottomSheetUiState.update { current ->
                        current.copy(
                            availableClientNames = suggestions.clientNames,
                            availableClientIps = suggestions.clientIpAddresses,
                            availableQueryTypes = suggestions.queryTypes,
                            availableStatuses = suggestions.statuses
                        )
                    }
                }
            }
            .launchIn(viewModelScope)
    }

    private fun QueryLog.toEmptyType(): ResultType.Empty {
        val title = UiText.StringResource(R.string.logs_msg_empty)
        if (unreadableEntries == 0) return ResultType.Empty.WithTitle(title)
        val subTitle = UiText.Plural(R.plurals.logs_unreadable_entries, unreadableEntries, unreadableEntries)
        return ResultType.Empty.WithTitleAndSubTitle(title, subTitle)
    }

    private fun List<PiHoleLogsEntity>.sortBy(sortType: LogSorting) = when (sortType) {
        LogSorting.DATE_DESC -> sortedByDescending { it.timestamp }
        LogSorting.DATE_ASC -> sortedBy { it.timestamp }
        LogSorting.RESPONSE_TIME_ASC -> sortedBy { it.replyTime }
        LogSorting.RESPONSE_TIME_DESC -> sortedByDescending { it.replyTime }
    }

    override fun onEvent(event: LogsContract.Event) {
        when (event) {
            is LogsContract.Event.AddToAllowList -> addToAllowList(event.log)
            is LogsContract.Event.AddToBlockList -> addToBlockList(event.log)
            LogsContract.Event.OnDismissDialog -> _uiState.update {
                it.copy(dialogType = LogsDialogType.None)
            }

            is LogsContract.Event.OnLogLimitChanged -> _bottomSheetUiState.update {
                it.copy(logsLimit = event.limit)
            }

            is LogsContract.Event.OnLogSelected -> _uiState.update {
                it.copy(dialogType = LogsDialogType.ShowDetailsDialog(event.log))
            }

            is LogsContract.Event.OnSearchQueryChanged -> _searchUiState.update {
                it.copy(searchQuery = event.query)
            }

            LogsContract.Event.OnShowSearchView -> _searchUiState.update {
                it.copy(showSearchView = true)
            }

            is LogsContract.Event.OnDateConfirmed -> {
                _uiState.update {
                    it.copy(
                        dialogType = LogsDialogType.ShowTimePickerDialog(
                            event.type,
                            event.date
                        )
                    )
                }
            }

            is LogsContract.Event.OnShowDatePicker -> {
                _uiState.update {
                    it.copy(dialogType = LogsDialogType.ShowDatePickerDialog(event.type))
                }
            }

            is LogsContract.Event.OnTimeConfirmed -> {
                _uiState.update { it.copy(dialogType = LogsDialogType.None) }
                _bottomSheetUiState.update {
                    if (event.type == PickerType.FromTime) {
                        it.copy(filterFromTime = event.time.toEpochSeconds())
                    } else {
                        it.copy(filterToTime = event.time.toEpochSeconds())
                    }
                }
            }

            LogsContract.Event.OnToTimeCleared -> _bottomSheetUiState.update {
                it.copy(filterToTime = null)
            }

            LogsContract.Event.OnFromTimeCleared -> _bottomSheetUiState.update {
                it.copy(filterFromTime = null)
            }

            is LogsContract.Event.OnSortTypeSelected -> _uiState.update {
                it.copy(sorting = event.sorting)
            }

            LogsContract.Event.OnClearFiltersClick -> _bottomSheetUiState.update {
                it.copy(
                    selectedLogEntryStatus = LogEntryStatus.ALL,
                    selectedClientIp = "ALL",
                    selectedClientName = "ALL",
                    selectedQueryType = "ALL",
                    selectedAdvancedStatus = "ALL",
                    filterToTime = null,
                    filterFromTime = null
                )
            }

            is LogsContract.Event.OnStatusChanged -> handleStatusFilterChanged(event.status)
            is LogsContract.Event.OnClearSearchQuery -> handleClearSearchQuery(event.query)

            is LogsContract.Event.OnSearchExpandedChanged -> _searchUiState.update {
                it.copy(showSearchView = event.expanded)
            }

            is LogsContract.Event.OnLiveLoggingChanged -> _uiState.update {
                it.copy(liveLogging = event.isLive)
            }

            is LogsContract.Event.OnToggleFiltersBottomSheet -> _bottomSheetUiState.update {
                it.copy(showFilterBottomSheet = event.show)
            }

            is LogsContract.Event.OnToggleAdvancedFilteringOptions -> _bottomSheetUiState.update {
                it.copy(
                    showAdvancedFiltering = event.show,
                    showBasicFiltering = if (event.show) false else it.showBasicFiltering
                )
            }

            is LogsContract.Event.OnToggleBasicFilteringOptions -> _bottomSheetUiState.update {
                it.copy(
                    showBasicFiltering = event.show,
                    showAdvancedFiltering = if (event.show) false else it.showAdvancedFiltering
                )
            }

            is LogsContract.Event.OnAdvancedStatusFilterChanged -> _bottomSheetUiState.update {
                it.copy(selectedAdvancedStatus = event.advancedStatus)
            }

            is LogsContract.Event.OnClientIpFilterChanged -> _bottomSheetUiState.update {
                it.copy(selectedClientIp = event.ip)
            }

            is LogsContract.Event.OnClientNameFilterChanged -> _bottomSheetUiState.update {
                it.copy(selectedClientName = event.name)
            }

            is LogsContract.Event.OnQueryTypeFilterChanged -> _bottomSheetUiState.update {
                it.copy(selectedQueryType = event.type)
            }
        }
    }

    private fun handleStatusFilterChanged(status: LogEntryStatus) {
        _bottomSheetUiState.update { it.copy(selectedLogEntryStatus = status) }
    }

    private fun addToAllowList(log: LogEntryInfo) = addRule(
        log = log,
        type = FilterRuleTypeEntity.ALLOW,
        added = LogsContract.Effect.Snackbar.DomainAddedToAllowList(log.connection.name),
        failed = { reason -> LogsContract.Effect.Snackbar.AddDomainToAllowListFailed(log, reason) }
    )

    private fun addToBlockList(log: LogEntryInfo) = addRule(
        log = log,
        type = FilterRuleTypeEntity.DENY,
        added = LogsContract.Effect.Snackbar.DomainAddedToBlockList(log.connection.name),
        failed = { reason -> LogsContract.Effect.Snackbar.AddDomainToDenyListFailed(log, reason) }
    )

    /** Closing the dialog first means a second tap sends no second request. */
    private fun addRule(
        log: LogEntryInfo,
        type: FilterRuleTypeEntity,
        added: LogsContract.Effect,
        failed: (reason: UiText) -> LogsContract.Effect.Snackbar
    ) {
        _uiState.update { it.copy(dialogType = LogsDialogType.None) }
        viewModelScope.launch {
            confirmedChanges.carryOut<Result<Unit>>(
                { it.failureNotice { error -> failed(error.toFailureText()).message } }
            ) { addRuleForQueryUseCase(log.connection, log.domain, type) }
                .onSuccess { emitSideEffect(added) }
                .onFailure {
                    Timber.e(it, "Failed to add a rule for a logged domain")
                    emitSideEffect(failed(it.toFailureText()))
                }
        }
    }

    private fun handleClearSearchQuery(query: String) {
        if (query.isEmpty()) {
            _searchUiState.update { it.copy(showSearchView = false) }
        } else {
            _searchUiState.update { it.copy(searchQuery = "") }
        }
    }

    private companion object {
        const val SEARCH_PAUSE_MILLIS = 300L
    }
}
