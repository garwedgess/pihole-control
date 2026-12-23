package eu.wedgess.piholecontrol.data.extensions

import eu.wedgess.piholecontrol.data.model.UserPreferences
import eu.wedgess.piholecontrol.data.model.UserPreferences.Theme
import eu.wedgess.piholecontrol.domain.model.RefreshInterval

fun UserPreferences.Builder.defaultValues(): UserPreferences.Builder =
    this.setThemeValue(Theme.DARK_VALUE)
        .setDefaultLogEntries(100)
        .setUseDynamicColors(false)
        .setRefreshTime(RefreshInterval.DEFAULT_MILLIS)
        .setChangeStatusOnAllConnection(false)
