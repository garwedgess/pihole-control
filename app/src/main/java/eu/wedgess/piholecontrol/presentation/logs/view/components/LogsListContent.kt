package eu.wedgess.piholecontrol.presentation.logs.view.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DnsQueryType
import eu.wedgess.piholecontrol.domain.model.PiHoleLogsEntity
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.logs.LogsContract
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryInfo
import eu.wedgess.piholecontrol.presentation.logs.model.LogsDialogType
import eu.wedgess.piholecontrol.presentation.logs.view.components.dialogs.LogsDialogs
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogsListContent(
    logsList: List<LogEntryInfo>,
    unreadableEntries: Int,
    liveLoggingEnabled: Boolean,
    dialogType: LogsDialogType,
    onEvent: (LogsContract.Event) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyListState()
    ) {
        stickyHeader {
            LogsListStickyHeader(
                listSize = logsList.size,
                liveLoggingEnabled = liveLoggingEnabled,
                onLiveLoggingChange = { onEvent(LogsContract.Event.OnLiveLoggingChanged(it)) }
            )
        }
        if (unreadableEntries > 0) {
            item(key = "unreadable") {
                Text(
                    modifier = Modifier.padding(
                        horizontal = PiHoleControlTheme.dimens.padding.screenContent,
                        vertical = PiHoleControlTheme.dimens.padding.itemContentSmall
                    ),
                    text = pluralStringResource(
                        R.plurals.logs_unreadable_entries,
                        unreadableEntries,
                        unreadableEntries
                    ),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        items(logsList, key = { it.id }) { log ->
            LogListItem(log, onItemClick = { onEvent(LogsContract.Event.OnLogSelected(log)) })
        }
    }
    LogsDialogs(dialogType, onEvent)
}

@ThemePreview
@Composable
private fun LogsListContentPreview() {
    PiHoleControlTheme {
        Surface {
            LogsListContent(
                logsList = PiHoleLogsEntity.LogEntryStatusEntity.entries.map {
                    LogEntryInfo(
                        connection = ConnectionEntity.default,
                        timestamp = System.currentTimeMillis().div(1000L),
                        client = "My Android",
                        domain = "www.google.com.ccckjkjakjkldasjklasjkjlj",
                        time = "10:12:01",
                        replyTime = 1.2,
                        queryType = DnsQueryType("AAAA"),
                        id = 1,
                        reportedStatus = it.key,
                        dnssec = "UNKNOWN",
                        replyType = "DOMAIN",
                        listId = null,
                        edeCode = -1,
                        edeText = null,
                        cname = null
                    )
                },
                unreadableEntries = 1,
                liveLoggingEnabled = false,
                dialogType = LogsDialogType.None,
                onEvent = {}
            )
        }
    }
}
