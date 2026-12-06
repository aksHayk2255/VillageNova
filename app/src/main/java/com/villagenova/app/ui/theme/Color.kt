package com.villagenova.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Core Brand Palette (Light)
val ForestGreen = Color(0xFF1F633D)
val LeafGreen = Color(0xFF4F8756)
val WarmCream = Color(0xFFF7F8F4)
val PureWhite = Color(0xFFFFFFFF)
val HarvestYellow = Color(0xFFE8B84A)
val DarkGreenText = Color(0xFF132A1E)
val SecondaryGrayText = Color(0xFF4A5D52)

// Supporting Light Tones
val SoftSageSurface = Color(0xFFEBF2EC)
val SubtleCreamVariant = Color(0xFFEDF0EA)
val OutlineSage = Color(0xFFD5DFD7)
val DeepForestContainer = Color(0xFFD8EDE0)
val SoftLeafContainer = Color(0xFFE3EFDB)
val SoftHarvestContainer = Color(0xFFFEF4DC)
val DarkAmberText = Color(0xFF6B4700)
val ErrorRedLight = Color(0xFFBA1A1A)
val OnErrorRedLight = Color(0xFFFFFFFF)

// Dark Theme Palette (Premium Dark-Green Interface)
val DarkForestBackground = Color(0xFF0D1B14)
val DarkForestSurface = Color(0xFF17291F)
val DarkForestSurfaceVariant = Color(0xFF20372A)
val MintGreen = Color(0xFF79C99A)
val DarkOnPrimaryGreen = Color(0xFF0A2416)
val DarkPrimaryContainer = ForestGreen
val DarkSecondaryLeaf = Color(0xFF93BD7D)
val DarkOnSecondaryLeaf = Color(0xFF19330E)
val DarkSecondaryContainer = Color(0xFF254130)
val DarkHarvestGold = HarvestYellow
val DarkHarvestContainer = Color(0xFF3E3011)
val DarkTextPrimary = Color(0xFFF2F5F0)
val DarkTextSecondary = Color(0xFFA4B5A8)
val DarkOutline = Color(0xFF2D4B3A)
val ErrorRedDark = Color(0xFFFFB4AB)
val OnErrorRedDark = Color(0xFF690005)

/**
 * Semantic VillageNova colors that supplement Material 3 [ColorScheme] for both light and dark modes.
 */
@Immutable
data class VillageNovaExtendedColors(
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val cardBorder: Color,
    val softSurface: Color,
    val secondaryCard: Color,
    val mintAccent: Color
)

val LightVillageNovaExtendedColors = VillageNovaExtendedColors(
    accent = HarvestYellow,
    onAccent = DarkAmberText,
    accentContainer = SoftHarvestContainer,
    onAccentContainer = DarkAmberText,
    textPrimary = DarkGreenText,
    textSecondary = SecondaryGrayText,
    cardBorder = OutlineSage,
    softSurface = SoftSageSurface,
    secondaryCard = SoftSageSurface,
    mintAccent = ForestGreen
)

val DarkVillageNovaExtendedColors = VillageNovaExtendedColors(
    accent = DarkHarvestGold,
    onAccent = Color(0xFF2B1F03),
    accentContainer = DarkHarvestContainer,
    onAccentContainer = DarkHarvestGold,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    cardBorder = DarkOutline,
    softSurface = DarkForestSurfaceVariant,
    secondaryCard = DarkForestSurfaceVariant,
    mintAccent = MintGreen
)
