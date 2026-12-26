package eu.wedgess.piholecontrol.presentation.groups.view

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.compose.Compose
import eu.wedgess.piholecontrol.presentation.compose.ErrorScreen
import eu.wedgess.piholecontrol.presentation.compose.LoadingScreen
import eu.wedgess.piholecontrol.presentation.groups.GroupsContract
import eu.wedgess.piholecontrol.presentation.management.ClearOfAddButton
import eu.wedgess.piholecontrol.presentation.management.EmptyList
import eu.wedgess.piholecontrol.presentation.management.ItemKey
import eu.wedgess.piholecontrol.presentation.management.RowSwitch
import eu.wedgess.piholecontrol.presentation.management.SwitchableRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupsScreen(uiState: GroupsContract.UiState, onEvent: (GroupsContract.Event) -> Unit) {
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { onEvent(GroupsContract.Event.OnAddClick) }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.groups_add_title))
            }
        }
    ) { padding ->
        PullToRefreshBox(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onEvent(GroupsContract.Event.OnRefresh) }
        ) {
            uiState.groups.Compose(
                onLoading = { LoadingScreen(modifier = Modifier.fillMaxSize(), it) },
                onError = { ErrorScreen(modifier = Modifier.fillMaxSize(), it) },
                onLoaded = { listing ->
                    if (listing.items.isEmpty()) {
                        EmptyList(R.string.groups_empty_title)
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = ClearOfAddButton) {
                            items(listing.items, key = { it.id }) { group ->
                                SwitchableRow(
                                    title = group.name,
                                    details = listOfNotNull(group.comment),
                                    switch = RowSwitch(
                                        isOn = group.enabled,
                                        isChanging = ItemKey(listing.connection.id, group.id) in uiState.changing,
                                        name = stringResource(R.string.groups_cd_switch, group.name),
                                        onSwitch = { onEvent(GroupsContract.Event.OnSwitch(group, it)) }
                                    ),
                                    onClick = { onEvent(GroupsContract.Event.OnGroupClick(group)) }
                                )
                            }
                        }
                    }
                }
            )
        }
    }

    GroupsDialogs(uiState.dialog, onEvent)
}
