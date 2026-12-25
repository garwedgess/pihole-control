package eu.wedgess.piholecontrol.presentation.filters.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.GroupEntity

@Composable
fun GroupEntity.displayName(): String =
    if (enabled) name else stringResource(R.string.filters_group_name_off, name)
