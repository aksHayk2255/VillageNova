package com.villagenova.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = PureWhite,
    primaryContainer = DeepForestContainer,
    onPrimaryContainer = DarkGreenText,
    secondary = LeafGreen,
    onSecondary = PureWhite,
    secondaryContainer = SoftLeafContainer,
    onSecondaryContainer = DarkGreenText,
    tertiary = HarvestYellow,
    onTertiary = DarkGreenText,
    tertiaryContainer = SoftHarvestContainer,
    onTertiaryContainer = DarkGreenText,
    background = WarmCream,
    onBackground = DarkGreenText,
    surface = PureWhite,
    onSurface = DarkGreenText,
    surfaceVariant = SubtleCreamVariant,
    onSurfaceVariant = SecondaryGrayText,
    outline = OutlineSage,
    outlineVariant = OutlineSage.copy(alpha = 0.6f),
    error = ErrorRedLight,
    onError = OnErrorRedLight
)

private val DarkColorScheme = darkColorScheme(
    primary = MintGreen,
    onPrimary = DarkOnPrimaryGreen,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkTextPrimary,
    secondary = DarkSecondaryLeaf,
    onSecondary = DarkOnSecondaryLeaf,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = DarkHarvestGold,
    onTertiary = DarkOnPrimaryGreen,
    tertiaryContainer = DarkHarvestContainer,
    onTertiaryContainer = DarkHarvestGold,
    background = DarkForestBackground,
    onBackground = DarkTextPrimary,
    surface = DarkForestSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkForestSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutline.copy(alpha = 0.6f),
    error = ErrorRedDark,
    onError = OnErrorRedDark
)

private val LocalVillageNovaColors = staticCompositionLocalOf { LightVillageNovaExtendedColors }
private val LocalVillageNovaDimens = staticCompositionLocalOf { VillageNovaDimens() }

/**
 * Convenience accessor for VillageNova design system tokens.
 */
object VillageNovaTheme {
    val colors: VillageNovaExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalVillageNovaColors.current

    val dimens: VillageNovaDimens
        @Composable
        @ReadOnlyComposable
        get() = LocalVillageNovaDimens.current
}

/**
 * Root Material 3 theme for VillageNova supporting both light and dark modes.
 */
@Composable
fun VillageNovaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        DarkVillageNovaExtendedColors
    } else {
        LightVillageNovaExtendedColors
    }

    CompositionLocalProvider(
        LocalVillageNovaColors provides extendedColors,
        LocalVillageNovaDimens provides VillageNovaDimens()
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VillageNovaTypography,
            shapes = VillageNovaShapes,
            content = content
        )
    }
}
