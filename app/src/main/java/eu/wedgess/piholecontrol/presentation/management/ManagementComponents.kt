package eu.wedgess.piholecontrol.presentation.management

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import eu.wedgess.piholecontrol.presentation.compose.EmptyScreen
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.utils.UiText

/** Keeps the last row of a list clear of the add button, which floats over it. */
val ClearOfAddButton = PaddingValues(bottom = 88.dp)

/** A list without items. It scrolls all the same, so that it can be pulled to refresh. */
@Composable
fun EmptyList(@StringRes title: Int) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            EmptyScreen(
                modifier = Modifier.fillParentMaxSize(),
                ResultType.Empty.WithTitle(UiText.StringResource(title))
            )
        }
    }
}

/** A row that opens its item when tapped, with a switch of its own that turns the item on and off. */
@Composable
fun SwitchableRow(
    title: String,
    details: List<String>,
    switch: RowSwitch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !switch.isChanging, onClick = onClick)
            .padding(
                horizontal = PiHoleControlTheme.dimens.padding.screenContent,
                vertical = PiHoleControlTheme.dimens.padding.itemContent
            ),
        horizontalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContentXSmall)
        ) {
            Text(
                text = title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            )
            details.filter { it.isNotBlank() }.forEach {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(
                        alpha = PiHoleControlTheme.dimens.weight.secondaryTextAlpha
                    )
                )
            }
        }
        Switch(
            modifier = Modifier.semantics { contentDescription = switch.name },
            checked = switch.isOn,
            enabled = !switch.isChanging,
            onCheckedChange = switch.onSwitch
        )
    }
}

/** A form that is longer than an alert. Its content scrolls, so large text cannot put its buttons out of reach. */
@Composable
fun FormDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.extraLarge,
            content = content
        )
    }
}

@Composable
fun LabelledCheckbox(label: String, checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .minimumInteractiveComponentSize(),
        horizontalArrangement = Arrangement.spacedBy(PiHoleControlTheme.dimens.padding.itemContent),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Checkbox(checked = checked, enabled = enabled, onCheckedChange = null)
    }
}
