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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.Product
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.SectionHeader
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.SellerViewModel

/**
 * Seller Dashboard screen displaying store KPIs, quick access to Inventory & Orders,
 * "+ Add New Listing", and full product management cards.
 */
@Composable
fun SellerDashboardScreen(
    viewModel: SellerViewModel,
    onAddListing: () -> Unit,
    onOpenProductDetails: (String) -> Unit,
    onEditProduct: (String) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenBarterRequests: () -> Unit = {},
    onOpenNotifications: () -> Unit = viewModel::onNotificationsClicked,
    onNavigateBack: (() -> Unit)? = null,
    onOpenProfile: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var productToDelete by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(Unit) {
        viewModel.onScreenEntered()
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    if (productToDelete != null) {
        val target = productToDelete!!
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = VillageNovaTheme.colors.textPrimary,
            textContentColor = VillageNovaTheme.colors.textSecondary,
            title = { Text("Delete Listing?") },
            text = {
                Text("Are you sure you want to remove \"${target.name}\" from your store? This action cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProduct(target.id)
                        productToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CustomTopBar(
                title = "Seller Dashboard",
                subtitle = "Your producer store overview",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = onOpenNotifications) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsNone,
                            contentDescription = "Notifications"
                        )
                    }
                    if (onOpenProfile != null) {
                        IconButton(onClick = onOpenProfile) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Profile"
                            )
                        }
                    }
                    if (onSignOut != null) {
                        IconButton(onClick = onSignOut) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading && uiState.products.isEmpty()) {
            LoadingIndicator(
                message = "Loading your seller store...",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(VillageNovaTheme.dimens.screenHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 2x2 Statistics Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            title = "Monthly Sales",
                            value = Formatters.formatCurrency(uiState.monthlySales),
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "Pending Orders",
                            value = uiState.pendingOrders.toString(),
                            accentColor = VillageNovaTheme.colors.onAccentContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            title = "Active Listings",
                            value = uiState.activeListingsCount.toString(),
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "Barter Leads",
                            value = uiState.barterLeadsCount.toString(),
                            accentColor = VillageNovaTheme.colors.onAccentContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Management Links: Inventory & Orders
            item {
                SectionHeader(
                    title = "AI Demand Insights",
                    subtitle = "Historical sales analysis and estimated demand"
                )
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val analytics = insights.analytics
                        when {
                            insights.isLoading -> Text(
                                text = "Loading verified order history...",
                                color = VillageNovaTheme.colors.textSecondary
                            )
                            insights.errorMessage != null -> Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(insights.errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                                TextButton(onClick = viewModel::loadInsights) { Text("Retry") }
                            }
                            analytics == null || analytics.totalProductsSold == 0 -> Text(
                                text = "No completed sales history is available yet. Forecasts will appear when orders provide enough data.",
                                color = VillageNovaTheme.colors.textSecondary
                            )
                            else -> {
                                val availableAnalytics = requireNotNull(analytics)
                                Text(
                                    text = "${availableAnalytics.totalProductsSold} products sold · ${Formatters.formatCurrency(availableAnalytics.totalRevenue)} verified revenue",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                                Text(
                                    text = "Popular categories: ${
                                        availableAnalytics.popularCategories.take(3).joinToString { it.first }
                                            .ifBlank { "No category sales yet" }
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                                availableAnalytics.forecasts.take(5).forEach { forecast ->
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = forecast.productName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Current stock: ${forecast.currentStock} ${forecast.unit}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VillageNovaTheme.colors.textPrimary
                                        )
                                        if (forecast.sufficientData) {
                                            Text(
                                                text = "Estimated demand: ${forecast.estimated7DayDemand} ${forecast.unit} / 7 days · ${forecast.estimated30DayDemand} ${forecast.unit} / 30 days · ${forecast.trend.lowercase()}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = VillageNovaTheme.colors.textSecondary
                                            )
                                            Text(
                                                text = forecast.recommendation,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = VillageNovaTheme.colors.onAccentContainer
                                            )
                                        } else {
                                            Text(
                                                text = "Not enough order history for a reliable estimate.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = VillageNovaTheme.colors.textSecondary
                                            )
                                        }
                                    }
                                }
                                if (availableAnalytics.forecasts.isEmpty()) {
                                    Text(
                                        text = "No product inventory is available to forecast.",
                                        color = VillageNovaTheme.colors.textSecondary
                                    )
                                }
                                if (insights.recommendations.isNotEmpty()) {
                                    Text(
                                        text = "AI suggestions (based on calculated metrics)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    insights.recommendations.forEach { recommendation ->
                                        Text("• $recommendation", color = VillageNovaTheme.colors.textPrimary)
                                    }
                                } else if (insights.aiErrorMessage != null) {
                                    Text(
                                        text = insights.aiErrorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.textSecondary
                                    )
                                }
                                Text(
                                    text = availableAnalytics.forecastDisclaimer,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                                Text(
                                    text = availableAnalytics.seasonalPatterns,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ManagementShortcutCard(
                        title = "Inventory",
                        subtitle = if (uiState.lowStockCount > 0) {
                            "${uiState.lowStockCount} alert(s)"
                        } else {
                            "All stocked"
                        },
                        icon = Icons.Rounded.Inventory,
                        highlightBadge = uiState.lowStockCount > 0,
                        onClick = onOpenInventory,
                        modifier = Modifier.weight(1f)
                    )
                    ManagementShortcutCard(
                        title = "Orders",
                        subtitle = "${uiState.pendingOrders} pending",
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        highlightBadge = uiState.pendingOrders > 0,
                        onClick = onOpenOrders,
                        modifier = Modifier.weight(1f)
                    )
                    ManagementShortcutCard(
                        title = "Barter",
                        subtitle = "${uiState.barterLeadsCount} open",
                        icon = Icons.Rounded.SwapHoriz,
                        highlightBadge = uiState.barterLeadsCount > 0,
                        onClick = onOpenBarterRequests,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Prominent Add New Listing button
            item {
                PrimaryButton(
                    text = "+ Add New Listing",
                    containerColor = ForestGreen,
                    contentColor = PureWhite,
                    onClick = onAddListing
                )
            }

            item {
                SectionHeader(
                    title = "Active Store Listings",
                    subtitle = "${uiState.products.size} total listings"
                )
            }

            if (uiState.products.isEmpty()) {
                item {
                    EmptyState(
                        title = "No listings yet",
                        description = "Add your first harvest, handloom item, or homemade product to start selling.",
                        icon = Icons.Rounded.Storefront,
                        actionLabel = "+ Add New Listing",
                        onActionClick = onAddListing
                    )
                }
            } else {
                items(uiState.products, key = { it.id }) { product ->
                    SellerListingCard(
                        product = product,
                        onClick = { onOpenProductDetails(product.id) },
                        onEdit = { onEditProduct(product.id) },
                        onDelete = { productToDelete = product },
                        onToggleAvailability = { viewModel.toggleAvailability(product.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = VillageNovaTheme.colors.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = accentColor
            )
        }
    }
}

@Composable
private fun ManagementShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlightBadge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (highlightBadge) VillageNovaTheme.colors.accentContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (highlightBadge) {
                VillageNovaTheme.colors.onAccentContainer.copy(alpha = 0.35f)
            } else {
                VillageNovaTheme.colors.cardBorder
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (highlightBadge) {
                    VillageNovaTheme.colors.onAccentContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = VillageNovaTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (highlightBadge) {
                        VillageNovaTheme.colors.onAccentContainer
                    } else {
                        VillageNovaTheme.colors.textSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SellerListingCard(
    product: Product,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleAvailability: () -> Unit
) {
    val statusColor = when (product.listingStatus) {
        ListingStatus.PUBLISHED -> MaterialTheme.colorScheme.primary
        ListingStatus.DRAFT -> VillageNovaTheme.colors.onAccentContainer
        ListingStatus.UNAVAILABLE -> VillageNovaTheme.colors.textSecondary
    }

    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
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
                SellerProductThumbnail(
                    imagePath = product.imagePaths.firstOrNull(),
                    productName = product.name,
                    category = product.category,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(MaterialTheme.shapes.medium)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = product.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = statusColor.copy(alpha = 0.12f),
                            border = BorderStroke(0.5.dp, statusColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = product.listingStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = VillageNovaTheme.colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${Formatters.formatCurrency(product.price)} / ${product.unit}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• Qty: ${product.stock}",
                            style = MaterialTheme.typography.bodySmall,
                            color = VillageNovaTheme.colors.textSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = product.sellerLocation,
                            style = MaterialTheme.typography.bodySmall,
                            color = VillageNovaTheme.colors.textSecondary
                        )
                        if (product.barterAvailable) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Barter eligible",
                                tint = VillageNovaTheme.colors.onAccentContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Barter",
                                style = MaterialTheme.typography.labelSmall,
                                color = VillageNovaTheme.colors.onAccentContainer
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = product.listingStatus == ListingStatus.PUBLISHED,
                        onCheckedChange = { onToggleAvailability() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = ForestGreen,
                            uncheckedThumbColor = VillageNovaTheme.colors.textSecondary,
                            uncheckedTrackColor = VillageNovaTheme.colors.softSurface
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (product.listingStatus == ListingStatus.PUBLISHED) {
                            "Available"
                        } else {
                            "Hidden"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = VillageNovaTheme.colors.textSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${product.name}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
