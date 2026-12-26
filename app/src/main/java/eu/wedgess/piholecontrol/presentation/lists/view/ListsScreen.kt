package eu.wedgess.piholecontrol.presentation.lists.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.AdlistDownload
import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.presentation.compose.Compose
import eu.wedgess.piholecontrol.presentation.compose.ErrorScreen
import eu.wedgess.piholecontrol.presentation.compose.LoadingScreen
import eu.wedgess.piholecontrol.presentation.lists.ListsContract
import eu.wedgess.piholecontrol.presentation.management.ClearOfAddButton
import eu.wedgess.piholecontrol.presentation.management.EmptyList
import eu.wedgess.piholecontrol.presentation.management.ItemKey
import eu.wedgess.piholecontrol.presentation.management.Listing
import eu.wedgess.piholecontrol.presentation.management.RowSwitch
import eu.wedgess.piholecontrol.presentation.management.SwitchableRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListsScreen(uiState: ListsContract.UiState, onEvent: (ListsContract.Event) -> Unit) {
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { onEvent(ListsContract.Event.OnAddClick) }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(uiState.tab.addTitle))
            }
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            PrimaryTabRow(selectedTabIndex = uiState.tab.ordinal) {
                AdlistType.entries.forEach { type ->
                    Tab(
                        selected = type == uiState.tab,
                        onClick = { onEvent(ListsContract.Event.OnTabSelected(type)) },
                        text = { Text(stringResource(type.tabTitle)) },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            PullToRefreshBox(
                modifier = Modifier.fillMaxSize(),
                isRefreshing = uiState.isRefreshing,
                onRefresh = { onEvent(ListsContract.Event.OnRefresh) }
            ) {
                uiState.lists.Compose(
                    onLoading = { LoadingScreen(modifier = Modifier.fillMaxSize(), it) },
                    onError = { ErrorScreen(modifier = Modifier.fillMaxSize(), it) },
                    onLoaded = { ListsOfTab(it, uiState, onEvent) }
                )
            }
        }
    }

    ListsDialogs(uiState.dialog, onEvent)
}

@Composable
private fun ListsOfTab(
    listing: Listing<AdlistEntity>,
    uiState: ListsContract.UiState,
    onEvent: (ListsContract.Event) -> Unit
) {
    val lists = listing.items.filter { it.type == uiState.tab }
    if (lists.isEmpty()) {
        EmptyList(uiState.tab.emptyTitle)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ClearOfAddButton) {
        items(lists, key = { it.id }) { list ->
            SwitchableRow(
                title = list.address,
                details = listOf(list.comment, list.downloadText()),
                switch = RowSwitch(
                    isOn = list.enabled,
                    isChanging = ItemKey(listing.connection.id, list.id) in uiState.changing,
                    name = stringResource(R.string.lists_cd_switch, list.address),
                    onSwitch = { onEvent(ListsContract.Event.OnSwitch(list, it)) }
                ),
                onClick = { onEvent(ListsContract.Event.OnListClick(list)) }
            )
        }
    }
}

@Composable
internal fun AdlistEntity.downloadText(): String = when (download) {
    AdlistDownload.NOT_YET -> stringResource(R.string.lists_download_not_yet)
    AdlistDownload.DOWNLOADED, AdlistDownload.UNCHANGED -> stringResource(R.string.lists_download_done, domains)
    AdlistDownload.FAILED_USING_COPY -> stringResource(R.string.lists_download_failed_using_copy, domains)
    AdlistDownload.FAILED -> stringResource(R.string.lists_download_failed)
}

private val AdlistType.tabTitle: Int
    get() = if (this == AdlistType.BLOCK) R.string.lists_tab_block else R.string.lists_tab_allow

private val AdlistType.emptyTitle: Int
    get() = if (this == AdlistType.BLOCK) R.string.lists_empty_block else R.string.lists_empty_allow

internal val AdlistType.addTitle: Int
    get() = if (this == AdlistType.BLOCK) R.string.lists_add_block_title else R.string.lists_add_allow_title
