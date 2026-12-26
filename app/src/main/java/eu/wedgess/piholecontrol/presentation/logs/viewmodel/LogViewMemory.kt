package eu.wedgess.piholecontrol.presentation.logs.viewmodel

import androidx.lifecycle.SavedStateHandle
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LogEntryStatus
import eu.wedgess.piholecontrol.presentation.logs.LogsContract
import eu.wedgess.piholecontrol.presentation.logs.model.LogSorting
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update

/**
 * How the log was being looked at, kept for when Android ends the process.
 *
 * It belongs to one Pi-hole: a filter for a client of another one would hide everything.
 */
class LogViewMemory(private val state: SavedStateHandle) {

    /** Brings back how the log was looked at, if the Pi-hole is still the same, and then keeps track of it. */
    suspend fun keep(
        selection: Flow<Result<ConnectionEntity>>,
        filters: MutableStateFlow<LogsContract.BottomSheetUiState>,
        search: MutableStateFlow<LogsContract.SearchUiState>,
        view: MutableStateFlow<LogsContract.UiState>
    ) {
        val first = selection.mapNotNull { it.getOrNull()?.id?.toString() }.first()
        if (isAbout(first)) {
            filters.update(::filtersOnto)
            search.value = search()
            view.update { it.copy(sorting = sorting()) }
        }
        // The selection is followed for as long as this runs, and the filters say which Pi-hole they belong to.
        combine(selection, filters, search, view) { _, chosen, searched, seen -> save(chosen, searched, seen) }
            .collect()
    }

    private fun save(
        filters: LogsContract.BottomSheetUiState,
        search: LogsContract.SearchUiState,
        view: LogsContract.UiState
    ) {
        state[PI_HOLE] = filters.piHole?.id?.toString()
        state[LIMIT] = filters.logsLimit
        state[STATUS] = filters.selectedLogEntryStatus.name
        state[ADVANCED_STATUS] = filters.selectedAdvancedStatus
        state[QUERY_TYPE] = filters.selectedQueryType
        state[CLIENT_IP] = filters.selectedClientIp
        state[CLIENT_NAME] = filters.selectedClientName
        state[FROM] = filters.filterFromTime
        state[UNTIL] = filters.filterToTime
        state[SEARCH] = search.searchQuery
        state[SORTING] = view.sorting.name
    }

    private fun isAbout(piHole: String): Boolean = state.get<String>(PI_HOLE) == piHole

    private fun filtersOnto(filters: LogsContract.BottomSheetUiState) = filters.copy(
        logsLimit = state[LIMIT] ?: filters.logsLimit,
        selectedLogEntryStatus = LogEntryStatus.entries.firstOrNull { it.name == state.get<String>(STATUS) }
            ?: filters.selectedLogEntryStatus,
        selectedAdvancedStatus = state[ADVANCED_STATUS] ?: filters.selectedAdvancedStatus,
        selectedQueryType = state[QUERY_TYPE] ?: filters.selectedQueryType,
        selectedClientIp = state[CLIENT_IP] ?: filters.selectedClientIp,
        selectedClientName = state[CLIENT_NAME] ?: filters.selectedClientName,
        filterFromTime = state[FROM],
        filterToTime = state[UNTIL]
    )

    /** A search that narrows the log is shown, or the missing entries would be a puzzle. */
    private fun search(): LogsContract.SearchUiState {
        val query = state.get<String>(SEARCH).orEmpty()
        return LogsContract.SearchUiState(searchQuery = query, showSearchView = query.isNotEmpty())
    }

    private fun sorting(): LogSorting =
        LogSorting.entries.firstOrNull { it.name == state.get<String>(SORTING) } ?: LogSorting.DATE_DESC

    private companion object {
        const val PI_HOLE = "logs.piHole"
        const val LIMIT = "logs.limit"
        const val STATUS = "logs.status"
        const val ADVANCED_STATUS = "logs.advancedStatus"
        const val QUERY_TYPE = "logs.queryType"
        const val CLIENT_IP = "logs.clientIp"
        const val CLIENT_NAME = "logs.clientName"
        const val FROM = "logs.from"
        const val UNTIL = "logs.until"
        const val SEARCH = "logs.search"
        const val SORTING = "logs.sorting"
    }
}
