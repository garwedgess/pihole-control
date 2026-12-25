package eu.wedgess.piholecontrol.presentation.app.view.components.dialog.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity

/** Names the Pi-holes that the change will be made on. */
@Composable
fun BlockingTargetsText(targets: List<ConnectionEntity>) {
    Text(
        text = stringResource(R.string.status_change_applies_to, targets.joinToString { it.name }),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
}
