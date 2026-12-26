package eu.wedgess.piholecontrol.presentation.settings.model

import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.AppThemeEntity
import eu.wedgess.piholecontrol.utils.UiText

enum class AppThemePres(val label: UiText) {
    System(UiText.StringResource(R.string.settings_theme_system)),
    Light(UiText.StringResource(R.string.settings_theme_light)),
    Dark(UiText.StringResource(R.string.settings_theme_dark))
}

fun AppThemePres.mapToEntity(): AppThemeEntity = when (this) {
    AppThemePres.System -> AppThemeEntity.SYSTEM
    AppThemePres.Dark -> AppThemeEntity.DARK
    AppThemePres.Light -> AppThemeEntity.LIGHT
}

fun AppThemeEntity.mapToAppThemePres(): AppThemePres = when (this) {
    AppThemeEntity.SYSTEM -> AppThemePres.System
    AppThemeEntity.DARK -> AppThemePres.Dark
    AppThemeEntity.LIGHT -> AppThemePres.Light
}
