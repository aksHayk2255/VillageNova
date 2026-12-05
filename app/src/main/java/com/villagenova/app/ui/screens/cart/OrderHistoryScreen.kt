package com.villagenova.app.ui.screens.cart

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.MintGreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.OrderHistoryViewModel
import java.text.DateFormat
import java.util.Date

private val CustomerOrderFilters = listOf(
    OrderStatus.PENDING,
    OrderStatus.CONFIRMED,
    OrderStatus.PROCESSING,
    OrderStatus.SHIPPED,
    OrderStatus.DELIVERED,
    OrderStatus.CANCELLED
)

/**
 * Customer Order History screen with status filters and drill-down into Order Details.
 */
@Composable
fun OrderHistoryScreen(
    viewModel: OrderHistoryViewModel,
    onOrderClick: (String) -> Unit,
    onOpenPaymentHistory: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onScreenEntered()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CustomTopBar(
                title = "Order History",
                subtitle = "Track your village purchases",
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
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = onOpenPaymentHistory) {
                Text("View Payment History", color = MintGreen)
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.selectedFilter == null,
                        onClick = { viewModel.selectFilter(null) },
                        label = { Text("All") }
                    )
                }
                items(CustomerOrderFilters, key = { it.name }) { status ->
                    FilterChip(
                        selected = uiState.selectedFilter == status,
                        onClick = { viewModel.selectFilter(status) },
                        label = { Text(status.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when {
                uiState.isLoading -> {
                    LoadingIndicator(
                        message = "Loading your orders...",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !uiState.errorMessage.isNullOrBlank() -> {
                    EmptyState(
                        title = "Unable to load orders",
                        description = uiState.errorMessage.orEmpty(),
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        actionLabel = "Retry",
                        onActionClick = { viewModel.loadOrders() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                uiState.orders.isEmpty() -> {
                    EmptyState(
                        title = "No orders found",
                        description = if (uiState.selectedFilter != null) {
                            "No orders with ${uiState.selectedFilter?.label} status."
                        } else {
                            "Your placed village orders will appear here."
                        },
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        actionLabel = if (uiState.selectedFilter != null) "Show All" else null,
                        onActionClick = { viewModel.selectFilter(null) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.orders, key = { it.id }) { order ->
                            CustomerOrderCard(
                                order = order,
                                onClick = { onOrderClick(order.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerOrderCard(
    order: Order,
    onClick: () -> Unit
) {
    val statusColor = when (order.orderStatus) {
        OrderStatus.PENDING -> HarvestYellow
        OrderStatus.CONFIRMED, OrderStatus.PROCESSING, OrderStatus.SHIPPED, OrderStatus.DELIVERED -> MintGreen
        OrderStatus.CANCELLED, OrderStatus.REJECTED -> MaterialTheme.colorScheme.error
    }

    val formattedDate = remember(order.createdAt) {
        if (order.createdAt > 0L) {
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(order.createdAt))
        } else {
            "Just now"
        }
    }

    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = order.orderNumber,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MintGreen
                )
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(0.5.dp, statusColor.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = order.orderStatus.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = order.summaryTitle,
                style = MaterialTheme.typography.titleMedium,
                color = DarkTextPrimary
            )

            Text(
                text = "Seller: ${order.sellerName} • Ordered $formattedDate",
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.formatCurrency(order.totalAmount),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = HarvestYellow
                )
                Text(
                    text = "View Details →",
                    style = MaterialTheme.typography.labelMedium,
                    color = MintGreen
                )
            }
        }
    }
}
