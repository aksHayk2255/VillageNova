package com.villagenova.app.ui.screens.barter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.BarterProductDetailsViewModel

@Composable
fun BarterProductDetailsScreen(
    productId: String,
    viewModel: BarterProductDetailsViewModel,
    onRequestExchange: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(productId) {
        viewModel.loadProduct(productId)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CustomTopBar(
                title = "Barter Listing Details",
                subtitle = "Review owner preferences before proposing",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                LoadingIndicator(
                    message = "Loading barter listing...",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            uiState.product == null -> {
                EmptyState(
                    title = "Listing unavailable",
                    description = uiState.errorMessage ?: "This barter product could not be found.",
                    icon = Icons.Rounded.SwapHoriz,
                    actionLabel = "Go Back",
                    onActionClick = onNavigateBack,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            else -> {
                val product = uiState.product!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(VillageNovaTheme.dimens.screenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProductArtwork(
                        product = product,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(MaterialTheme.shapes.large)
                    )

                    Text(
                        text = product.category.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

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
                        Text(
                            text = "Reference Value: ${Formatters.formatCurrency(product.price)} / ${product.unit}",
                            style = MaterialTheme.typography.titleMedium,
                            color = VillageNovaTheme.colors.onAccentContainer
                        )
                        Text(
                            text = "${product.stock} ${product.unit} available",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = product.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = VillageNovaTheme.colors.textSecondary
                    )

                    // Owner Details Card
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
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = product.sellerName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = product.sellerLocation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Exchange Preferences Card
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = VillageNovaTheme.colors.accentContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, VillageNovaTheme.colors.accent.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Seller Exchange Preferences",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = VillageNovaTheme.colors.onAccentContainer
                            )
                            if (product.barterPreferredCategories.isNotEmpty()) {
                                Text(
                                    text = "Preferred categories: ${product.barterPreferredCategories.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                            }
                            if (!product.barterPreferredItems.isNullOrBlank()) {
                                Text(
                                    text = "Interested in receiving: ${product.barterPreferredItems}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                            }
                            if (!product.barterPreference.isNullOrBlank()) {
                                Text(
                                    text = "Notes: ${product.barterPreference}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                            }
                            Text(
                                text = if (product.barterPartialCashAllowed) {
                                    "Partial cash adjustment: Acceptable"
                                } else {
                                    "Partial cash adjustment: Goods-only swap preferred"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (product.barterPartialCashAllowed) MaterialTheme.colorScheme.primary else VillageNovaTheme.colors.textSecondary
                            )
                        }
                    }

                    PrimaryButton(
                        text = "Request Exchange",
                        leadingIcon = Icons.Rounded.SwapHoriz,
                        enabled = product.barterAvailable && product.inStock,
                        containerColor = ForestGreen,
                        contentColor = PureWhite,
                        onClick = { onRequestExchange(product.id) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}
