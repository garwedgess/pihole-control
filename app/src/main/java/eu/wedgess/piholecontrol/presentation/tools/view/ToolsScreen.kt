package eu.wedgess.piholecontrol.presentation.tools.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.settings.view.components.PreferenceCategory
import eu.wedgess.piholecontrol.presentation.settings.view.components.RegularPreference

@Composable
fun ToolsScreen(
    onGroupsClick: () -> Unit,
    onListsClick: () -> Unit,
    onLocalDnsClick: () -> Unit,
    onDiagnosisClick: () -> Unit
) {
    // Scrolls, so that large text or a phone held sideways cannot put a row out of reach.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        PreferenceCategory(title = stringResource(R.string.tools_category_blocking))
        RegularPreference(
            title = stringResource(R.string.tools_groups_title),
            icon = Icons.Outlined.Group,
            subtitle = stringResource(R.string.tools_groups_subtitle),
            onClick = onGroupsClick
        )
        RegularPreference(
            title = stringResource(R.string.tools_lists_title),
            icon = Icons.Outlined.FilterList,
            subtitle = stringResource(R.string.tools_lists_subtitle),
            onClick = onListsClick
        )
        PreferenceCategory(title = stringResource(R.string.tools_category_network))
        RegularPreference(
            title = stringResource(R.string.tools_local_dns_title),
            icon = Icons.Outlined.Dns,
            subtitle = stringResource(R.string.tools_local_dns_subtitle),
            onClick = onLocalDnsClick
        )
        PreferenceCategory(title = stringResource(R.string.tools_category_pihole))
        RegularPreference(
            title = stringResource(R.string.tools_diagnosis_title),
            icon = Icons.Outlined.ReportProblem,
            subtitle = stringResource(R.string.tools_diagnosis_subtitle),
            onClick = onDiagnosisClick
        )
    }
}
