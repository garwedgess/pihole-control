package eu.wedgess.piholecontrol.presentation.settings.view.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Token
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@Composable
fun ConnectionInfoContent(
    connection: ConnectionEntity,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSetActiveClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(
            PiHoleControlTheme.dimens.padding.itemContentSmall
        )
    ) {
        ConnectionInfoRow(
            icon = Icons.Default.Bolt,
            title = stringResource(R.string.connections_info_status),
            value = stringResource(
                if (connection.isActive) R.string.connection_status_active else R.string.connection_status_not_active
            )
        )
        ConnectionInfoRow(
            icon = Icons.Default.Token,
            title = stringResource(R.string.connections_info_password),
            value = connection.describe(isSet = connection.password.isNotBlank())
        )
        ConnectionInfoRow(
            icon = Icons.Default.Lock,
            title = stringResource(R.string.connections_info_auth_credentials),
            value = connection.describe(isSet = connection.hasAuthCredentials)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                PiHoleControlTheme.dimens.padding.itemContent,
                Alignment.End
            )
        ) {
            OutlinedButton(onClick = { onEditClick() }) {
                Text(text = stringResource(R.string.all_btn_edit))
            }
            OutlinedButton(onClick = { onDeleteClick() }) {
                Text(text = stringResource(R.string.all_btn_delete))
            }
            AnimatedVisibility(visible = !connection.isActive) {
                OutlinedButton(onClick = { onSetActiveClick() }) {
                    Text(text = stringResource(R.string.connection_btn_set_active))
                }
            }
        }
    }
}

@Composable
private fun ConnectionInfoRow(
    icon: ImageVector,
    title: String,
    value: String,
    valueTextColor: Color = MaterialTheme.colorScheme.onBackground
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent)
    ) {
        Icon(imageVector = icon, contentDescription = title)
        Column(verticalArrangement = Arrangement.Center) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = valueTextColor.copy(
                    alpha = PiHoleControlTheme.dimens.weight.secondaryTextAlpha
                )
            )
        }
    }
}

@ThemePreview
@Composable
private fun ConnectionInfoContentPreview() {
    PiHoleControlTheme {
        Surface {
            ConnectionInfoContent(
                connection = ConnectionEntity.default,
                onEditClick = {},
                onDeleteClick = {},
                onSetActiveClick = {}
            )
        }
    }
}

private fun ConnectionEntity.describe(isSet: Boolean) = when {
    credentialProblem != null -> "Cannot be used"
    isSet -> "Set"
    else -> "Not Set"
}
