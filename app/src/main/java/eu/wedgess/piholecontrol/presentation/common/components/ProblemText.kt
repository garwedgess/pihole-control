package eu.wedgess.piholecontrol.presentation.common.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

/** Says what is wrong inside a form. Screen readers read it out when it appears. */
@Composable
fun ProblemText(text: String) {
    Text(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        text = text,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium
    )
}
