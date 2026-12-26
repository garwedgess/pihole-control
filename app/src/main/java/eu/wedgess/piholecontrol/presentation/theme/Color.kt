package eu.wedgess.piholecontrol.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val primaryLight = Color(0xFF08677F)
val onPrimaryLight = Color(0xFFFFFFFF)
val primaryContainerLight = Color(0xFFB8EAFF)
val onPrimaryContainerLight = Color(0xFF001F28)
val secondaryLight = Color(0xFF066B5B)
val onSecondaryLight = Color(0xFFFFFFFF)
val secondaryContainerLight = Color(0xFFA0F2DE)
val onSecondaryContainerLight = Color(0xFF00201A)
val tertiaryLight = Color(0xFF565992)
val onTertiaryLight = Color(0xFFFFFFFF)
val tertiaryContainerLight = Color(0xFFE1E0FF)
val onTertiaryContainerLight = Color(0xFF12144B)
val errorLight = Color(0xFFBA1A1A)
val onErrorLight = Color(0xFFFFFFFF)
val errorContainerLight = Color(0xFFFFDAD6)
val onErrorContainerLight = Color(0xFF410002)
val backgroundLight = Color(0xFFF5FAFD)
val onBackgroundLight = Color(0xFF171C1F)
val surfaceLight = Color(0xFFF5FAFD)
val onSurfaceLight = Color(0xFF171C1F)
val surfaceVariantLight = Color(0xFFDCE4E8)
val onSurfaceVariantLight = Color(0xFF40484C)
val outlineLight = Color(0xFF70787C)
val outlineVariantLight = Color(0xFFBFC8CC)
val scrimLight = Color(0xFF000000)
val inverseSurfaceLight = Color(0xFF2C3134)
val inverseOnSurfaceLight = Color(0xFFEDF1F4)
val inversePrimaryLight = Color(0xFF88D1EC)
val surfaceDimLight = Color(0xFFD6DBDE)
val surfaceBrightLight = Color(0xFFF5FAFD)
val surfaceContainerLowestLight = Color(0xFFFFFFFF)
val surfaceContainerLowLight = Color(0xFFF0F4F7)
val surfaceContainerLight = Color(0xFFEAEEF2)
val surfaceContainerHighLight = Color(0xFFE4E9EC)
val surfaceContainerHighestLight = Color(0xFFDEE3E6)

val primaryDark = Color(0xFF88D1EC)
val onPrimaryDark = Color(0xFF003544)
val primaryContainerDark = Color(0xFF004D61)
val onPrimaryContainerDark = Color(0xFFB8EAFF)
val secondaryDark = Color(0xFF84D6C2)
val onSecondaryDark = Color(0xFF00382E)
val secondaryContainerDark = Color(0xFF005144)
val onSecondaryContainerDark = Color(0xFFA0F2DE)
val tertiaryDark = Color(0xFFBFC1FF)
val onTertiaryDark = Color(0xFF282A60)
val tertiaryContainerDark = Color(0xFF3F4178)
val onTertiaryContainerDark = Color(0xFFE1E0FF)
val errorDark = Color(0xFFFFB4AB)
val onErrorDark = Color(0xFF690005)
val errorContainerDark = Color(0xFF93000A)
val onErrorContainerDark = Color(0xFFFFDAD6)
val backgroundDark = Color(0xFF0F1416)
val onBackgroundDark = Color(0xFFDEE3E6)
val surfaceDark = Color(0xFF0F1416)
val onSurfaceDark = Color(0xFFDEE3E6)
val surfaceVariantDark = Color(0xFF40484C)
val onSurfaceVariantDark = Color(0xFFBFC8CC)
val outlineDark = Color(0xFF8A9296)
val outlineVariantDark = Color(0xFF40484C)
val scrimDark = Color(0xFF000000)
val inverseSurfaceDark = Color(0xFFDEE3E6)
val inverseOnSurfaceDark = Color(0xFF2C3134)
val inversePrimaryDark = Color(0xFF08677F)
val surfaceDimDark = Color(0xFF0F1416)
val surfaceBrightDark = Color(0xFF353A3D)
val surfaceContainerLowestDark = Color(0xFF0A0F11)
val surfaceContainerLowDark = Color(0xFF171C1F)
val surfaceContainerDark = Color(0xFF1B2023)
val surfaceContainerHighDark = Color(0xFF252B2D)
val surfaceContainerHighestDark = Color(0xFF303638)

val DarkTotalQueriesBackground = Color(0xFF005C32)
val DarkQueriesBlockedBackground = Color(0xFF007997)
val DarkPercentageBlockedBackground = Color(0xFFB1720C)
val DarkDomainsOnAdListBackground = Color(0xFF913225)

val LightTotalQueriesBackground = Color(0xFF00A65A)
val LightQueriesBlockedBackground = Color(0xFF00C0EF)
val LightPercentageBlockedBackground = Color(0xFFF39C12)
val LightDomainsOnAdListBackground = Color(0xFFDD4B39)

val ColorScheme.totalQueriesBackground: Color
    @Composable
    get() = if (isDark) DarkTotalQueriesBackground else LightTotalQueriesBackground

val ColorScheme.queriesBlockedBackground: Color
    @Composable
    get() = if (isDark) DarkQueriesBlockedBackground else LightQueriesBlockedBackground

val ColorScheme.percentageBlockedBackground: Color
    @Composable
    get() = if (isDark) DarkPercentageBlockedBackground else LightPercentageBlockedBackground

val ColorScheme.domainsOnAdListBackground: Color
    @Composable
    get() = if (isDark) DarkDomainsOnAdListBackground else LightDomainsOnAdListBackground

val ColorScheme.adBlockingEnabled: Color
    @Composable
    get() = if (isDark) DarkTotalQueriesBackground else LightTotalQueriesBackground

val ColorScheme.adBlockingDisabled: Color
    @Composable
    get() = if (isDark) DarkDomainsOnAdListBackground else LightDomainsOnAdListBackground
