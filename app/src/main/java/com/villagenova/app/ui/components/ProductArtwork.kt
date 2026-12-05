package com.villagenova.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.villagenova.app.data.model.CategoryIconKey
import com.villagenova.app.data.model.Product
import com.villagenova.app.ui.theme.DarkForestSurfaceVariant
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.LeafGreen
import com.villagenova.app.ui.theme.MintGreen

/**
 * Displays a product's Cloudinary image URL via Coil when available, falling back
 * seamlessly to a crisp local rural vector visual when offline or using sample items.
 */
@Composable
fun ProductArtwork(
    product: Product,
    modifier: Modifier = Modifier,
    iconContainerSize: Dp = 56.dp
) {
    val remoteUrl = (product.imageUrl ?: product.imagePaths.firstOrNull())
        ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }

    if (remoteUrl != null) {
        SubcomposeAsyncImage(
            model = remoteUrl,
            contentDescription = product.name,
            contentScale = ContentScale.Crop,
            modifier = modifier,
            loading = {
                FallbackProductVectorArtwork(
                    product = product,
                    modifier = Modifier.fillMaxSize(),
                    iconContainerSize = iconContainerSize
                )
            },
            error = {
                FallbackProductVectorArtwork(
                    product = product,
                    modifier = Modifier.fillMaxSize(),
                    iconContainerSize = iconContainerSize
                )
            }
        )
    } else {
        FallbackProductVectorArtwork(
            product = product,
            modifier = modifier,
            iconContainerSize = iconContainerSize
        )
    }
}

@Composable
private fun FallbackProductVectorArtwork(
    product: Product,
    modifier: Modifier = Modifier,
    iconContainerSize: Dp = 56.dp
) {
    val accentTint = when (product.categoryIconKey) {
        CategoryIconKey.GRAINS, CategoryIconKey.HONEY, CategoryIconKey.BANANA, CategoryIconKey.SNACKS -> HarvestYellow
        CategoryIconKey.VEGETABLES, CategoryIconKey.SPICES, CategoryIconKey.BAMBOO,
        CategoryIconKey.COCONUT, CategoryIconKey.FRUITS -> MintGreen
        CategoryIconKey.HANDLOOM, CategoryIconKey.HANDICRAFTS, CategoryIconKey.POTTERY -> Color(0xFFE29B6B)
        CategoryIconKey.DAIRY, CategoryIconKey.HOMEMADE -> Color(0xFFAED9A8)
        CategoryIconKey.SEAFOOD -> Color(0xFF81C7D4)
    }

    Box(
        modifier = modifier.background(
            brush = Brush.linearGradient(
                colors = listOf(
                    DarkForestSurfaceVariant,
                    ForestGreen.copy(alpha = 0.72f)
                )
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                color = accentTint.copy(alpha = 0.16f),
                radius = w * 0.34f,
                center = Offset(w * 0.82f, h * 0.22f)
            )
            drawCircle(
                color = LeafGreen.copy(alpha = 0.14f),
                radius = w * 0.28f,
                center = Offset(w * 0.15f, h * 0.85f)
            )

            val wave = Path().apply {
                moveTo(0f, h * 0.78f)
                quadraticTo(w * 0.38f, h * 0.62f, w, h * 0.80f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path = wave, color = Color.Black.copy(alpha = 0.14f))
        }

        Surface(
            modifier = Modifier.size(iconContainerSize),
            shape = CircleShape,
            color = accentTint.copy(alpha = 0.20f),
            shadowElevation = 2.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = product.categoryIconKey.toVectorIcon(),
                    contentDescription = product.name,
                    tint = accentTint,
                    modifier = Modifier.size(iconContainerSize * 0.52f)
                )
            }
        }
    }
}
