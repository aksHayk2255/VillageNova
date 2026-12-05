package com.villagenova.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector
import com.villagenova.app.data.model.CategoryIconKey

/**
 * Shared mapper turning [CategoryIconKey] into Material vector icons for cards and badges.
 */
fun CategoryIconKey.toVectorIcon(): ImageVector = when (this) {
    CategoryIconKey.GRAINS -> Icons.Rounded.Grass
    CategoryIconKey.VEGETABLES -> Icons.Rounded.Eco
    CategoryIconKey.HANDLOOM -> Icons.Rounded.Checkroom
    CategoryIconKey.HANDICRAFTS -> Icons.Rounded.Handyman
    CategoryIconKey.DAIRY -> Icons.Rounded.LocalDrink
    CategoryIconKey.HOMEMADE -> Icons.Rounded.Kitchen
    CategoryIconKey.POTTERY -> Icons.Rounded.AutoAwesome
    CategoryIconKey.SPICES -> Icons.Rounded.Spa
    CategoryIconKey.BAMBOO -> Icons.Rounded.Forest
    CategoryIconKey.HONEY -> Icons.Rounded.WaterDrop
    CategoryIconKey.COCONUT -> Icons.Rounded.Park
    CategoryIconKey.BANANA -> Icons.Rounded.Restaurant
    CategoryIconKey.FRUITS -> Icons.Rounded.Spa
    CategoryIconKey.SEAFOOD -> Icons.Rounded.SetMeal
    CategoryIconKey.SNACKS -> Icons.Rounded.BakeryDining
}
