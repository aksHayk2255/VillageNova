package com.villagenova.app.ui.screens.barter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.ProductArtwork
import com.villagenova.app.ui.theme.DarkForestBackground
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkForestSurfaceVariant
import com.villagenova.app.ui.theme.DarkOutline
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.MintGreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.utils.LocalAppStrings
import com.villagenova.app.viewmodel.BarterHubViewModel
import com.villagenova.app.viewmodel.BarterSortMode

/**
 * Dedicated Barter Hub accessible from bottom navigation displaying live barter-eligible listings,
 * multi-dimensional filters, View Details, Request Exchange, and My Exchanges shortcut.
 */
@Composable
fun BarterScreen(
    viewModel: BarterHubViewModel,
    onOpenBarterProductDetails: (String) -> Unit,
    onRequestExchange: (String) -> Unit,
    onOpenMyRequests: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

    LaunchedEffect(Unit) {
        viewModel.onScreenEntered()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CustomTopBar(
                title = "Barter Hub",
                subtitle = "Exchange rural harvests & handmade crafts",
                actions = {
                    AssistChip(
                        onClick = onOpenMyRequests,
                        label = {
                            Text(
                                text = "My Requests",
                                color = DarkForestBackground,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = DarkForestBackground,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(containerColor = HarvestYellow),
                        border = null,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(VillageNovaTheme.dimens.screenHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BarterHubHeroBanner(onOpenMyRequests = onOpenMyRequests)
            }

            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "Search product name, type, or swap item...",
                            color = DarkTextSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MintGreen
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotBlank()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear search",
                                    tint = DarkTextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MintGreen,
                        unfocusedBorderColor = DarkOutline,
                        focusedContainerColor = DarkForestSurface,
                        unfocusedContainerColor = DarkForestSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Sort chips: Recently Added / Nearby / Popular
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BarterSortMode.entries, key = { it.name }) { mode ->
                        FilterChip(
                            selected = uiState.sortMode == mode,
                            onClick = { viewModel.selectSortMode(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ForestGreen,
                                selectedLabelColor = DarkTextPrimary
                            )
                        )
                    }
                }
            }

            // Category chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SellerCatalogOptions.keralaCategories, key = { it }) { category ->
                        FilterChip(
                            selected = uiState.selectedCategory == category,
                            onClick = { viewModel.selectCategory(category) },
                            label = { Text(strings.translateCategory(category)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HarvestYellow.copy(alpha = 0.25f),
                                selectedLabelColor = HarvestYellow
                            )
                        )
                    }
                }
            }

            // Location chips (if available)
            if (uiState.availableLocations.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.availableLocations, key = { it }) { location ->
                            FilterChip(
                                selected = uiState.selectedLocation == location,
                                onClick = { viewModel.selectLocation(location) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = { Text(location) }
                            )
                        }
                    }
                }
            }

            when {
                uiState.isLoading && uiState.products.isEmpty() -> {
                    item {
                        LoadingIndicator(
                            message = "Loading barter-eligible goods...",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp)
                        )
                    }
                }
                !uiState.errorMessage.isNullOrBlank() && uiState.products.isEmpty() -> {
                    item {
                        EmptyState(
                            title = "Unable to load barter hub",
                            description = uiState.errorMessage.orEmpty(),
                            icon = Icons.Rounded.SwapHoriz,
                            actionLabel = "Retry",
                            onActionClick = viewModel::refresh
                        )
                    }
                }
                uiState.products.isEmpty() -> {
                    item {
                        EmptyState(
                            title = "No barter items match",
                            description = "Try clearing filters or check back for new community exchange listings.",
                            icon = Icons.Rounded.SwapHoriz,
                            actionLabel = "Reset Filters",
                            onActionClick = viewModel::clearFilters
                        )
                    }
                }
                else -> {
                    items(uiState.products, key = { it.id }) { product ->
                        BarterListingCard(
                            product = product,
                            onViewDetails = { onOpenBarterProductDetails(product.id) },
                            onRequestExchange = { onRequestExchange(product.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BarterHubHeroBanner(onOpenMyRequests: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = DarkForestSurface),
        border = BorderStroke(1.dp, HarvestYellow.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = HarvestYellow.copy(alpha = 0.18f),
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = HarvestYellow,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Village Goods Exchange",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkTextPrimary
                )
                Text(
                    text = "Swap produce or crafts directly with local sellers, with optional counter-offers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary
                )
            }
            OutlinedButton(
                onClick = onOpenMyRequests,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MintGreen.copy(alpha = 0.6f))
            ) {
                Text("Requests", color = MintGreen)
            }
        }
    }
}

@Composable
private fun BarterListingCard(
    product: Product,
    onViewDetails: () -> Unit,
    onRequestExchange: () -> Unit
) {
    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProductArtwork(
                    product = product,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = product.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MintGreen
                    )
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${product.sellerName} • ${product.sellerLocation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${product.stock} ${product.unit} available",
                            style = MaterialTheme.typography.labelMedium,
                            color = HarvestYellow
                        )
                        Text(
                            text = "• Ref ${Formatters.formatCurrency(product.price)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkTextSecondary
                        )
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = DarkForestSurfaceVariant,
                border = BorderStroke(1.dp, DarkOutline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Exchange Preferences",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = HarvestYellow
                    )
                    val prefSummary = buildString {
                        if (!product.barterPreferredItems.isNullOrBlank()) {
                            append("Seeking: ").append(product.barterPreferredItems)
                        } else if (!product.barterPreference.isNullOrBlank()) {
                            append(product.barterPreference)
                        } else {
                            append("Open to local produce & handmade craft swaps")
                        }
                        if (product.barterPreferredCategories.isNotEmpty()) {
                            append(" (${product.barterPreferredCategories.joinToString(", ")})")
                        }
                    }
                    Text(
                        text = prefSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = if (product.barterPartialCashAllowed) {
                            "Partial cash adjustment: Accepted"
                        } else {
                            "Partial cash adjustment: Goods-only swap"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (product.barterPartialCashAllowed) MintGreen else DarkTextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onViewDetails,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MintGreen.copy(alpha = 0.65f))
                ) {
                    Text("View Details", color = MintGreen)
                }
                PrimaryButton(
                    text = "Request Exchange",
                    onClick = onRequestExchange,
                    containerColor = ForestGreen,
                    contentColor = DarkTextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
