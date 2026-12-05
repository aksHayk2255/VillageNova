package com.villagenova.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Consistent spacing and sizing tokens for responsive VillageNova layouts.
 */
@Immutable
data class VillageNovaDimens(
    val spaceXSmall: Dp = 4.dp,
    val spaceSmall: Dp = 8.dp,
    val spaceMedium: Dp = 12.dp,
    val spaceLarge: Dp = 16.dp,
    val spaceXLarge: Dp = 24.dp,
    val spaceXXLarge: Dp = 32.dp,
    val buttonHeight: Dp = 52.dp,
    val cardElevation: Dp = 2.dp,
    val screenHorizontalPadding: Dp = 16.dp,
    val maxReadableWidth: Dp = 640.dp
)
