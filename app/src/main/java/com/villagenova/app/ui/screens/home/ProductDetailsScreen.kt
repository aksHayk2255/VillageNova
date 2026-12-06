package com.villagenova.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.ProductArtwork
import com.villagenova.app.ui.components.SecondaryButton
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.utils.LocalAppStrings
import com.villagenova.app.viewmodel.ProductDetailsViewModel
import java.util.Locale

/**
 * Detailed product view displaying visual header, price, ratings, stock,
 * seller details, quantity selector, Add to Cart, Buy Now, and Request Barter.
 */
@Composable
fun ProductDetailsScreen(
    productId: String,
    viewModel: ProductDetailsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToCart: () -> Unit,
    onRequestBarter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(productId) {
        viewModel.loadProduct(productId)
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CustomTopBar(
                title = "Product Details",
                subtitle = uiState.product?.category,
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            LoadingIndicator(
                message = "Loading product details...",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        val product = uiState.product
        if (product == null) {
            EmptyState(
                title = "Product unavailable",
                description = uiState.errorMessage ?: "This rural product listing may have been removed.",
                actionLabel = "Go Back",
                onActionClick = onNavigateBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(VillageNovaTheme.dimens.screenHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(2.dp))

            // Large Product Artwork Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                ProductArtwork(
                    product = product,
                    iconContainerSize = 84.dp,
                    modifier = Modifier.fillMaxSize()
                )

                if (!product.badge.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        shape = MaterialTheme.shapes.small,
                        color = VillageNovaTheme.colors.accentContainer
                    ) {
                        Text(
                            text = product.badge,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = VillageNovaTheme.colors.onAccentContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (product.barterAvailable) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Barter Available",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Title, Price, Rating & Stock
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = VillageNovaTheme.colors.textPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = Formatters.formatCurrency(product.price),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "/ ${product.unit}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VillageNovaTheme.colors.textSecondary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = VillageNovaTheme.colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${Formatters.formatRating(product.rating)} (${product.reviewCount} reviews)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VillageNovaTheme.colors.textPrimary
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = VillageNovaTheme.colors.softSurface,
                    border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (product.inStock) {
                                "${product.stock} units available in stock"
                            } else {
                                "Currently out of stock"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = VillageNovaTheme.colors.textPrimary
                        )
                    }
                }
            }

            // Seller Information Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.sellerName,
                            style = MaterialTheme.typography.titleMedium,
                            color = VillageNovaTheme.colors.textPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            val districtSuffix = if (product.sellerDistrict.isNotBlank() &&
                                !product.sellerDistrict.equals(product.sellerLocation, ignoreCase = true)
                            ) {
                                ", ${product.sellerDistrict}"
                            } else {
                                ""
                            }
                            Text(
                                text = "${product.sellerLocation}$districtSuffix • ${strings.translateCategory(product.category)} • ${String.format(Locale.US, "%.1f km away", product.distanceKm)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Description
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.originalDescriptionHeader,
                    style = MaterialTheme.typography.titleMedium,
                    color = VillageNovaTheme.colors.textPrimary
                )
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VillageNovaTheme.colors.textSecondary
                )
                SecondaryButton(
                    text = if (uiState.isTranslating) {
                        strings.translatingLabel
                    } else if (uiState.translatedDescription != null) {
                        strings.hideTranslation
                    } else {
                        strings.translateDescription
                    },
                    onClick = {
                        if (uiState.translatedDescription != null) {
                            viewModel.hideTranslation()
                        } else {
                            viewModel.translateDescription()
                        }
                    },
                    enabled = !uiState.isTranslating
                )
                if (!uiState.translatedDescription.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.aiTranslationHeader,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = uiState.translatedDescription.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VillageNovaTheme.colors.textPrimary
                        )
                        Text(
                            text = uiState.translationDisclaimer ?: strings.aiTranslationDisclaimer,
                            style = MaterialTheme.typography.labelSmall,
                            color = VillageNovaTheme.colors.textSecondary
                        )
                    }
                }
            }

            // Quantity Selector
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quantity",
                        style = MaterialTheme.typography.titleSmall,
                        color = VillageNovaTheme.colors.textPrimary
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = viewModel::decrementQuantity,
                            enabled = uiState.quantity > 1
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease quantity"
                            )
                        }
                        Text(
                            text = uiState.quantity.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = viewModel::incrementQuantity,
                            enabled = uiState.quantity < product.stock
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase quantity"
                            )
                        }
                    }
                }
            }

            // Primary & Secondary CTAs
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = "Add to Cart • ${Formatters.formatCurrency(product.price * uiState.quantity)}",
                    leadingIcon = Icons.Rounded.AddShoppingCart,
                    enabled = product.inStock,
                    containerColor = ForestGreen,
                    contentColor = PureWhite,
                    onClick = viewModel::addToCart
                )

                PrimaryButton(
                    text = "Buy Now",
                    leadingIcon = Icons.Rounded.Bolt,
                    enabled = product.inStock,
                    containerColor = HarvestYellow,
                    contentColor = VillageNovaTheme.colors.onAccent,
                    onClick = {
                        if (viewModel.buyNow()) {
                            onNavigateToCart()
                        }
                    }
                )

                if (product.barterAvailable) {
                    SecondaryButton(
                        text = product.barterPreference?.let { "Request Barter ($it)" } ?: "Request Barter",
                        leadingIcon = Icons.Rounded.SwapHoriz,
                        onClick = onRequestBarter
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
