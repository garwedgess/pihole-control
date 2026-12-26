package eu.wedgess.piholecontrol.presentation.logs

import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LogEntryStatus
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryInfo
import eu.wedgess.piholecontrol.presentation.logs.model.LogSorting
import eu.wedgess.piholecontrol.presentation.logs.model.LogsDialogType
import eu.wedgess.piholecontrol.presentation.logs.model.PickerType
import eu.wedgess.piholecontrol.utils.UiText
import org.threeten.bp.LocalDate
import org.threeten.bp.LocalDateTime

interface LogsContract {

    data class BottomSheetUiState(
        /** The Pi-hole the client filters were chosen on. */
        val piHole: ConnectionEntity? = null,
        val showFilterBottomSheet: Boolean,
        val logsLimit: Int,
        val selectedLogEntryStatus: LogEntryStatus,
        val filterFromTime: Long?,
        val filterToTime: Long?,
        val availableClientIps: List<String>,
        val selectedClientIp: String,
        val availableClientNames: List<String>,
        val selectedClientName: String,
        val availableQueryTypes: List<String>,
        val selectedQueryType: String,
        val availableStatuses: List<String>,
        val selectedAdvancedStatus: String,
        val showBasicFiltering: Boolean,
        val showAdvancedFiltering: Boolean
    ) {
        /** Whether any filter is narrowing the log. The number of entries asked for is not one. */
        val hasFilters: Boolean
            get() = selectedLogEntryStatus != LogEntryStatus.ALL ||
                listOf(selectedClientIp, selectedClientName, selectedQueryType, selectedAdvancedStatus)
                    .any { it != "ALL" } ||
                filterFromTime != null ||
                filterToTime != null

        /** The clients of one Pi-hole mean nothing on another, and filtering by one would hide everything there. */
        fun withoutClients(): BottomSheetUiState {
            val initial = initial()
            return copy(
                availableClientNames = initial.availableClientNames,
                selectedClientName = initial.selectedClientName,
                availableClientIps = initial.availableClientIps,
                selectedClientIp = initial.selectedClientIp
            )
        }

        companion object {
            internal val availableLogLimits = listOf(100, 500, 1000, 2500)
            fun initial() = BottomSheetUiState(
                showFilterBottomSheet = false,
                logsLimit = availableLogLimits.first(),
                selectedLogEntryStatus = LogEntryStatus.ALL,
                filterFromTime = null,
                filterToTime = null,
                availableClientIps = emptyList(),
                availableClientNames = emptyList(),
                availableQueryTypes = emptyList(),
                availableStatuses = emptyList(),
                selectedClientIp = "ALL",
                selectedClientName = "ALL",
                selectedQueryType = "ALL",
                selectedAdvancedStatus = "ALL",
                showBasicFiltering = true,
                showAdvancedFiltering = false
            )
        }
    }

    data class SearchUiState(
        val searchQuery: String,
        val showSearchView: Boolean
    ) {
        companion object {
            fun initial() = SearchUiState(
                searchQuery = "",
                showSearchView = false
            )
        }
    }

    data class UiState(
        val logs: List<LogEntryInfo>,
        /** Entries that the Pi-hole sent but the app could not read, so the list is not complete. */
        val unreadableEntries: Int,
        val sorting: LogSorting,
        val liveLogging: Boolean,
        val dialogType: LogsDialogType
    ) {

        companion object {

            fun initial() = UiState(
                logs = emptyList(),
                unreadableEntries = 0,
                sorting = LogSorting.DATE_DESC,
                dialogType = LogsDialogType.None,
                liveLogging = false
            )
        }
    }

    sealed interface Effect {
        sealed class Snackbar(val message: UiText) : Effect {
            data class DomainAddedToAllowList(val piHole: String) :
                Snackbar(UiText.StringResourceWithArgs(R.string.logs_domain_added_to_allow_list, piHole))

            data class AddDomainToAllowListFailed(val log: LogEntryInfo, val reason: UiText) : Snackbar(
                UiText.StringResourceWithArgs(R.string.logs_adding_to_allow_list_failed, log.connection.name, reason)
            )

            data class DomainAddedToBlockList(val piHole: String) :
                Snackbar(UiText.StringResourceWithArgs(R.string.logs_domain_added_to_deny_list, piHole))

            data class AddDomainToDenyListFailed(val log: LogEntryInfo, val reason: UiText) : Snackbar(
                UiText.StringResourceWithArgs(R.string.logs_adding_to_deny_list_failed, log.connection.name, reason)
            )
        }
    }

    sealed interface Event {
        data object OnShowSearchView : Event
        data object OnDismissDialog : Event
        data object OnFromTimeCleared : Event
        data object OnToTimeCleared : Event
        data object OnClearFiltersClick : Event
        data class OnLogLimitChanged(val limit: Int) : Event
        data class OnStatusChanged(val status: LogEntryStatus) : Event
        data class OnDateConfirmed(val type: PickerType, val date: LocalDate) : Event
        data class OnTimeConfirmed(val type: PickerType, val time: LocalDateTime) : Event
        data class OnShowDatePicker(val type: PickerType) : Event
        data class OnSortTypeSelected(val sorting: LogSorting) : Event
        data class OnLogSelected(val log: LogEntryInfo) : Event
        data class AddToAllowList(val log: LogEntryInfo) : Event
        data class AddToBlockList(val log: LogEntryInfo) : Event
        data class OnClearSearchQuery(val query: String) : Event
        data class OnSearchExpandedChanged(val expanded: Boolean) : Event
        data class OnSearchQueryChanged(val query: String) : Event
        data class OnLiveLoggingChanged(val isLive: Boolean) : Event
        data class OnToggleFiltersBottomSheet(val show: Boolean) : Event
        data class OnToggleBasicFilteringOptions(val show: Boolean) : Event
        data class OnToggleAdvancedFilteringOptions(val show: Boolean) : Event
        data class OnClientIpFilterChanged(val ip: String) : Event
        data class OnClientNameFilterChanged(val name: String) : Event
        data class OnQueryTypeFilterChanged(val type: String) : Event
        data class OnAdvancedStatusFilterChanged(val advancedStatus: String) : Event
    }
}
