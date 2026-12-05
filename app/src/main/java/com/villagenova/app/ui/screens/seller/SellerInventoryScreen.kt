package com.villagenova.app.ui.screens.seller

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.StockStatus
import com.villagenova.app.data.model.computeStockStatus
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkOutline
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.MintGreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.SellerInventoryViewModel

/**
 * Seller Inventory Management screen with configurable low-stock threshold,
 * stock status indicators (In Stock, Low Stock, Out of Stock), and inline quantity updates.
 */
@Composable
fun SellerInventoryScreen(
    viewModel: SellerInventoryViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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
                title = "Inventory Management",
                subtitle = "Monitor stock & low-stock alerts",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = VillageNovaTheme.dimens.screenHorizontalPadding)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Configurable low-stock threshold card
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = DarkForestSurface,
                border = BorderStroke(1.dp, DarkOutline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Low-Stock Threshold",
                            style = MaterialTheme.typography.titleSmall,
                            color = DarkTextPrimary
                        )
                        Text(
                            text = "Alert when quantity is ≤ ${uiState.lowStockThreshold}",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkTextSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.updateThreshold(uiState.lowStockThreshold - 1) },
                            enabled = uiState.lowStockThreshold > 1
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease threshold")
                        }
                        Text(
                            text = uiState.lowStockThreshold.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = HarvestYellow
                        )
                        IconButton(
                            onClick = { viewModel.updateThreshold(uiState.lowStockThreshold + 1) }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase threshold")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StockStatus.entries, key = { it.name }) { status ->
                    FilterChip(
                        selected = uiState.selectedFilter == status,
                        onClick = { viewModel.selectFilter(status) },
                        label = { Text(status.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (uiState.products.isEmpty()) {
                EmptyState(
                    title = "No products in this stock view",
                    description = "Clear the filter or add listings from your Seller Dashboard.",
                    icon = Icons.Rounded.Inventory,
                    actionLabel = if (uiState.selectedFilter != null) "Show All" else null,
                    onActionClick = { viewModel.selectFilter(null) }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.products, key = { it.id }) { product ->
                        InventoryRowCard(
                            product = product,
                            lowStockThreshold = uiState.lowStockThreshold,
                            onAdjustStock = { nextQty ->
                                viewModel.adjustStock(product.id, nextQty)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryRowCard(
    product: Product,
    lowStockThreshold: Int,
    onAdjustStock: (Int) -> Unit
) {
    val stockStatus = computeStockStatus(product.stock, lowStockThreshold)
    val badgeColor = when (stockStatus) {
        StockStatus.IN_STOCK -> MintGreen
        StockStatus.LOW_STOCK -> HarvestYellow
        StockStatus.OUT_OF_STOCK -> MaterialTheme.colorScheme.error
    }

    ElevatedCard(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = DarkTextPrimary
                )
                Text(
                    text = "${Formatters.formatCurrency(product.price)} / ${product.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary
                )
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(0.5.dp, badgeColor.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = stockStatus.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onAdjustStock(product.stock - 1) },
                    enabled = product.stock > 0
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease stock",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = product.stock.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkTextPrimary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(
                    onClick = { onAdjustStock(product.stock + 1) }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase stock",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
