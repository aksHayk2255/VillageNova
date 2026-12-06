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
import com.villagenova.app.ui.theme.DeepForestContainer
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.LeafGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.SoftSageSurface
import com.villagenova.app.utils.resolveProductImageUrl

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
    val remoteUrl = resolveProductImageUrl(product.imageUrl ?: product.imagePaths.firstOrNull())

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
        CategoryIconKey.GRAINS, CategoryIconKey.HONEY, CategoryIconKey.BANANA, CategoryIconKey.SNACKS -> Color(0xFF9E6B00)
        CategoryIconKey.VEGETABLES, CategoryIconKey.SPICES, CategoryIconKey.BAMBOO,
        CategoryIconKey.COCONUT, CategoryIconKey.FRUITS -> ForestGreen
        CategoryIconKey.HANDLOOM, CategoryIconKey.HANDICRAFTS, CategoryIconKey.POTTERY -> Color(0xFF9B4E23)
        CategoryIconKey.DAIRY, CategoryIconKey.HOMEMADE -> Color(0xFF2D6B4A)
        CategoryIconKey.SEAFOOD -> Color(0xFF176678)
    }

    Box(
        modifier = modifier.background(
            brush = Brush.linearGradient(
                colors = listOf(
                    SoftSageSurface,
                    DeepForestContainer
                )
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                color = accentTint.copy(alpha = 0.12f),
                radius = w * 0.34f,
                center = Offset(w * 0.84f, h * 0.22f)
            )
            drawCircle(
                color = LeafGreen.copy(alpha = 0.12f),
                radius = w * 0.28f,
                center = Offset(w * 0.15f, h * 0.85f)
            )

            val wave = Path().apply {
                moveTo(0f, h * 0.80f)
                quadraticTo(w * 0.38f, h * 0.66f, w, h * 0.82f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path = wave, color = ForestGreen.copy(alpha = 0.08f))
        }

        Surface(
            modifier = Modifier.size(iconContainerSize),
            shape = CircleShape,
            color = PureWhite.copy(alpha = 0.92f),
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
