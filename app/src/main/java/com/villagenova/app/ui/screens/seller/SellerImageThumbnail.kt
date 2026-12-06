package com.villagenova.app.ui.screens.seller

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.villagenova.app.data.model.CategoryIconKey
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.ui.components.ProductArtwork
import com.villagenova.app.utils.resolveProductImageUrl

/**
 * Renders either a remote Cloudinary URL via Coil, a local picked image file,
 * or a crisp vector [ProductArtwork] placeholder.
 */
@Composable
fun SellerProductThumbnail(
    imagePath: String?,
    productName: String,
    category: String,
    modifier: Modifier = Modifier
) {
    val resolvedRemoteUrl = remember(imagePath) { resolveProductImageUrl(imagePath) }

    val iconKey = remember(imagePath, category) {
        if (imagePath?.startsWith("sample://") == true) {
            val raw = imagePath.removePrefix("sample://")
            CategoryIconKey.entries.firstOrNull { it.name == raw }
                ?: SellerCatalogOptions.categoryToIconKey(category)
        } else {
            SellerCatalogOptions.categoryToIconKey(category)
        }
    }
    val placeholderProduct = remember(productName, category, iconKey) {
        Product(
            id = "preview",
            name = productName.ifBlank { category },
            description = "",
            price = 0.0,
            unit = "",
            categoryId = "",
            category = category,
            categoryIconKey = iconKey,
            sellerName = "",
            sellerLocation = ""
        )
    }

    if (resolvedRemoteUrl != null) {
        SubcomposeAsyncImage(
            model = resolvedRemoteUrl,
            contentDescription = productName,
            contentScale = ContentScale.Crop,
            modifier = modifier,
            loading = {
                ProductArtwork(
                    product = placeholderProduct,
                    iconContainerSize = 44.dp,
                    modifier = Modifier.fillMaxSize()
                )
            },
            error = {
                ProductArtwork(
                    product = placeholderProduct,
                    iconContainerSize = 44.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
        return
    }

    val bitmap by produceState<ImageBitmap?>(initialValue = null, imagePath) {
        value = if (!imagePath.isNullOrBlank() &&
            !imagePath.startsWith("sample://") &&
            !imagePath.startsWith("/images/")
        ) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(imagePath, bounds)
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                    var sample = 1
                    while (maxDim / sample > 512) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(imagePath, opts)?.asImageBitmap()
                }.getOrNull()
            }
        } else {
            null
        }
    }

    val loadedBitmap = bitmap
    if (loadedBitmap != null) {
        Image(
            bitmap = loadedBitmap,
            contentDescription = productName,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier) {
            ProductArtwork(
                product = placeholderProduct,
                iconContainerSize = 44.dp,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
