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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.PaymentStatus
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.MintGreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.SellerOrdersViewModel
import java.text.DateFormat
import java.util.Date

/**
 * Seller Incoming Orders screen allowing sellers to Accept, Reject, Process, Ship,
 * and Deliver orders backed by backend state transitions.
 */
@Composable
fun SellerOrdersScreen(
    viewModel: SellerOrdersViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.onScreenEntered()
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
                title = "Incoming Orders",
                subtitle = "Manage customer fulfillment",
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

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.selectedStatus == null,
                        onClick = { viewModel.selectStatusFilter(null) },
                        label = { Text("All") }
                    )
                }
                items(OrderStatus.entries, key = { it.name }) { status ->
                    FilterChip(
                        selected = uiState.selectedStatus == status,
                        onClick = { viewModel.selectStatusFilter(status) },
                        label = { Text(status.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when {
                uiState.isLoading -> {
                    LoadingIndicator(
                        message = "Loading incoming orders...",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !uiState.errorMessage.isNullOrBlank() -> {
                    EmptyState(
                        title = "Unable to load incoming orders",
                        description = uiState.errorMessage.orEmpty(),
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        actionLabel = "Retry",
                        onActionClick = { viewModel.loadOrders() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                uiState.orders.isEmpty() -> {
                    EmptyState(
                        title = "No incoming orders",
                        description = if (uiState.selectedStatus != null) {
                            "No orders in ${uiState.selectedStatus?.label} status."
                        } else {
                            "Customer orders for your listings will appear here."
                        },
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        actionLabel = if (uiState.selectedStatus != null) "Show All Orders" else null,
                        onActionClick = { viewModel.selectStatusFilter(null) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.orders, key = { it.id }) { order ->
                            IncomingSellerOrderCard(
                                order = order,
                                onUpdateStatus = { nextStatus ->
                                    viewModel.updateOrderStatus(order.id, nextStatus)
                                },
                                onCollectCod = { viewModel.markCodCollected(order.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingSellerOrderCard(
    order: Order,
    onUpdateStatus: (OrderStatus) -> Unit,
    onCollectCod: () -> Unit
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
                text = "Customer: ${order.customerName} (${order.shippingAddress.village}) • Qty: ${order.items.sumOf { it.quantity }}",
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextSecondary
            )
            Text(
                text = "${order.paymentMethod.label} • ${order.paymentStatus.label}",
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
                    text = "Ordered $formattedDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary
                )
            }

            if (order.paymentStatus == PaymentStatus.COD_PENDING) {
                OutlinedButton(
                    onClick = onCollectCod,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Mark COD as Collected")
                }
            }

            // Explicit Seller Transition Actions
            when (order.orderStatus) {
                OrderStatus.PENDING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onUpdateStatus(OrderStatus.CONFIRMED) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestGreen,
                                contentColor = DarkTextPrimary
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Accept Order")
                        }
                        OutlinedButton(
                            onClick = { onUpdateStatus(OrderStatus.REJECTED) },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reject Order")
                        }
                    }
                }
                OrderStatus.CONFIRMED -> {
                    Button(
                        onClick = { onUpdateStatus(OrderStatus.PROCESSING) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestGreen,
                            contentColor = DarkTextPrimary
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mark as Processing")
                    }
                }
                OrderStatus.PROCESSING -> {
                    Button(
                        onClick = { onUpdateStatus(OrderStatus.SHIPPED) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestGreen,
                            contentColor = DarkTextPrimary
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mark as Shipped")
                    }
                }
                OrderStatus.SHIPPED -> {
                    Button(
                        onClick = { onUpdateStatus(OrderStatus.DELIVERED) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestGreen,
                            contentColor = DarkTextPrimary
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mark as Delivered")
                    }
                }
                else -> Unit
            }
        }
    }
}
