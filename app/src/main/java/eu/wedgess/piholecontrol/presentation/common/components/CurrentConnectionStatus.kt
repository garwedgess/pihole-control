package eu.wedgess.piholecontrol.presentation.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.BlockingStatus
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator
import eu.wedgess.piholecontrol.presentation.app.model.BlockingIndicator.Reason
import eu.wedgess.piholecontrol.presentation.app.model.toBlockingIndicator
import eu.wedgess.piholecontrol.presentation.app.view.components.description
import eu.wedgess.piholecontrol.presentation.app.view.components.shortText
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.compose.rememberOverTime
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.presentation.theme.adBlockingDisabled
import eu.wedgess.piholecontrol.presentation.theme.adBlockingEnabled

@Composable
fun CurrentConnectionStatus(
    modifier: Modifier,
    currentConnection: ConnectionEntity,
    blocking: Refreshed<BlockingStatus>,
    connections: List<ConnectionEntity>,
    onConnectionClick: (ConnectionEntity) -> Unit,
    onStatusClick: () -> Unit
) {
    val indicator = rememberOverTime(blocking) { blocking.toBlockingIndicator() }
    var showConnectionsDropdown by remember {
        mutableStateOf(false)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BlockingShield(indicator, onClick = onStatusClick)

        Box {
            Column(
                modifier = Modifier.clickable { showConnectionsDropdown = true }
            ) {
                Text(
                    text = currentConnection.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 18.sp
                    )
                )
                Text(
                    // The address is of use while everything is well. It is always in the list of Pi-holes.
                    text = if (indicator.isPlainlyOn) currentConnection.host else indicator.shortText(),
                    color = MaterialTheme.colorScheme.onBackground.copy(
                        alpha = PiHoleControlTheme.dimens.weight.secondaryTextAlpha
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Normal
                    )
                )
            }
            DropdownMenu(
                expanded = showConnectionsDropdown,
                onDismissRequest = { showConnectionsDropdown = false }
            ) {
                connections.forEach { connection ->
                    DropdownMenuItem(
                        text = {
                            ListItem(
                                colors = ListItemDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                ),
                                leadingContent = {
                                    RadioButton(
                                        selected = connection.id == currentConnection.id,
                                        onClick = null
                                    )
                                },
                                headlineContent = { Text(connection.name) },
                                supportingContent = { Text(connection.host) }
                            )
                        },
                        onClick = {
                            onConnectionClick(connection)
                            showConnectionsDropdown = false
                        }
                    )
                }
            }
        }
    }
}

private val BlockingIndicator.isPlainlyOn get() = this == BlockingIndicator.Confirmed(isBlocking = true)

/** Each state has its own shape, so none is told by colour alone. */
@Composable
private fun BlockingShield(indicator: BlockingIndicator, onClick: () -> Unit) {
    val description = indicator.description()
    val clickLabel = stringResource(R.string.blocking_change_action)
    IconButton(
        modifier = Modifier.semantics {
            contentDescription = description
            onClick(label = clickLabel, action = null)
        },
        onClick = onClick
    ) {
        Icon(
            modifier = Modifier.size(32.dp),
            imageVector = indicator.icon,
            tint = indicator.tint(),
            contentDescription = null
        )
        if (indicator is BlockingIndicator.Unconfirmed && indicator.reason == Reason.Checking) {
            CircularProgressIndicator(modifier = Modifier.size(40.dp), strokeWidth = 2.dp)
        }
    }
}

/** Green and red are only for what the Pi-hole said a moment ago. */
@Composable
internal fun BlockingIndicator.tint(): Color =
    when ((this as? BlockingIndicator.Confirmed)?.isBlocking) {
        true -> MaterialTheme.colorScheme.adBlockingEnabled
        false -> MaterialTheme.colorScheme.adBlockingDisabled
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }

internal val BlockingIndicator.icon: ImageVector
    get() = when (this) {
        is BlockingIndicator.Confirmed -> if (isBlocking) Icons.Default.GppGood else Icons.Default.GppBad
        is BlockingIndicator.Unconfirmed -> when (reason) {
            Reason.Checking -> Icons.Outlined.Shield
            Reason.SignInNeeded, Reason.CertificateNeeded -> Icons.Default.AdminPanelSettings
            else -> Icons.Default.GppMaybe
        }
    }

@ThemePreview
@Composable
private fun CurrentConnectionStatusPreview() {
    PiHoleControlTheme {
        CurrentConnectionStatus(
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
            currentConnection = ConnectionEntity.default,
            connections = listOf(ConnectionEntity.default),
            blocking = Refreshed(),
            onConnectionClick = {},
            onStatusClick = {}
        )
    }
}
