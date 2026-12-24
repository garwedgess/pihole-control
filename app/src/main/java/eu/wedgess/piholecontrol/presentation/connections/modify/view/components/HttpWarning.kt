package eu.wedgess.piholecontrol.presentation.connections.modify.view.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.isLocalNetworkAddress
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

/** Says what HTTP means. It stays for as long as HTTP is chosen. */
@Composable
fun HttpWarning(host: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)) {
        Icon(Icons.Default.LockOpen, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Column {
            Text(stringResource(R.string.connection_warning_http), style = MaterialTheme.typography.bodySmall)
            if (host.isNotBlank() && !isLocalNetworkAddress(host)) {
                Text(
                    stringResource(R.string.connection_warning_http_beyond_local),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
