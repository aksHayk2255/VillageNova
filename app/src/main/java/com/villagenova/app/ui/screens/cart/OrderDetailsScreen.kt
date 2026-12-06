package com.villagenova.app.ui.screens.cart

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.screens.seller.SellerProductThumbnail
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.OrderDetailsViewModel
import java.text.DateFormat
import java.util.Date

private val TRACKING_PROGRESSION = listOf(
    OrderStatus.PENDING,
    OrderStatus.CONFIRMED,
    OrderStatus.PROCESSING,
    OrderStatus.SHIPPED,
    OrderStatus.DELIVERED
)

/**
 * Customer Order Details screen showing items, seller, delivery address, payment summary,
 * visual tracking timeline, and backend-validated cancellation.
 */
@Composable
fun OrderDetailsScreen(
    orderId: String,
    viewModel: OrderDetailsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCancelConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(orderId) {
        viewModel.loadOrder(orderId)
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    if (showCancelConfirm && uiState.order != null) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = VillageNovaTheme.colors.textPrimary,
            textContentColor = VillageNovaTheme.colors.textSecondary,
            title = { Text("Cancel Order?") },
            text = {
                Text("Cancel order ${uiState.order?.orderNumber}? Reserved stock will be returned to the seller.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelConfirm = false
                        viewModel.cancelOrder()
                    }
                ) {
                    Text("Cancel Order", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) {
                    Text("Keep Order", color = MaterialTheme.colorScheme.primary)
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
                title = uiState.order?.orderNumber ?: "Order Details",
                subtitle = uiState.order?.orderStatus?.label,
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                LoadingIndicator(
                    message = "Loading order details...",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            uiState.order == null -> {
                EmptyState(
                    title = "Order unavailable",
                    description = uiState.errorMessage ?: "Could not load this order.",
                    actionLabel = "Retry",
                    onActionClick = { viewModel.loadOrder(orderId) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            else -> {
                val order = uiState.order!!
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

                    // Visual Tracking Timeline
                    OrderTrackingTimelineCard(order = order)

                    // Ordered Products
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = VillageNovaTheme.colors.onAccentContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Seller: ${order.sellerName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                            }

                            order.items.firstOrNull()?.sellerLocation
                                ?.takeIf(String::isNotBlank)
                                ?.let { pickupLocation ->
                                    Text(
                                        text = "Pickup location: $pickupLocation",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.textSecondary
                                    )
                                    OpenMapButton("View Pickup Location", pickupLocation)
                                }

                            order.items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SellerProductThumbnail(
                                        imagePath = item.productImage,
                                        productName = item.productName,
                                        category = "Other",
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(MaterialTheme.shapes.small)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.productName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = VillageNovaTheme.colors.textPrimary
                                        )
                                        Text(
                                            text = "${item.quantity} × ${Formatters.formatCurrency(item.unitPrice)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VillageNovaTheme.colors.textSecondary
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatCurrency(item.totalPrice),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // Delivery Address & Payment Card
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Delivery Address",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                            }
                            Text(
                                text = "${order.shippingAddress.fullName} (${order.shippingAddress.mobileNumber})\n" +
                                    "${order.shippingAddress.houseName}, ${order.shippingAddress.village}, " +
                                    "${order.shippingAddress.district} - ${order.shippingAddress.pinCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                            val latitude = order.shippingAddress.latitude
                            val longitude = order.shippingAddress.longitude
                            if (latitude != null && longitude != null) {
                                OpenMapButton(
                                    "View Delivery Location",
                                    "$latitude,$longitude"
                                )
                            }

                            HorizontalDivider(color = VillageNovaTheme.colors.cardBorder)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Payment,
                                    contentDescription = null,
                                    tint = VillageNovaTheme.colors.onAccentContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${order.paymentMethod.label} • ${order.paymentStatus.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                            }

                            HorizontalDivider(color = VillageNovaTheme.colors.cardBorder)

                            OrderTotalLine("Subtotal", Formatters.formatCurrency(order.subtotal))
                            OrderTotalLine(
                                "Delivery Charge",
                                if (order.deliveryCharge == 0.0) {
                                    "Free"
                                } else {
                                    Formatters.formatCurrency(order.deliveryCharge)
                                }
                            )
                            OrderTotalLine(
                                "Total Amount",
                                Formatters.formatCurrency(order.totalAmount),
                                highlight = true
                            )
                        }
                    }

                    if (order.isCancellableByCustomer) {
                        OutlinedButton(
                            onClick = { showCancelConfirm = true },
                            enabled = !uiState.isCancelling,
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (uiState.isCancelling) "Cancelling..." else "Cancel Order")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun OpenMapButton(label: String, query: String) {
    val context = LocalContext.current
    Button(
        onClick = {
            val encodedQuery = Uri.encode(query)
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/maps/search/?api=1&query=$encodedQuery")
                )
            )
        }
    ) {
        Text(label)
    }
}

@Composable
private fun OrderTrackingTimelineCard(order: Order) {
    val isTerminatedNegative =
        order.orderStatus == OrderStatus.CANCELLED || order.orderStatus == OrderStatus.REJECTED

    val currentIndex = TRACKING_PROGRESSION.indexOf(order.orderStatus)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Order Timeline",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = VillageNovaTheme.colors.textPrimary
            )

            if (isTerminatedNegative) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "This order is ${order.orderStatus.label}. Any reserved stock has been restored.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                TRACKING_PROGRESSION.forEachIndexed { idx, stepStatus ->
                    val completed = currentIndex >= idx
                    val historyEntry = order.statusHistory.lastOrNull { it.status == stepStatus }
                    val timeLabel = historyEntry?.timestamp?.takeIf { it > 0L }?.let {
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(it))
                    }

                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                modifier = Modifier.size(24.dp),
                                shape = CircleShape,
                                color = if (completed) ForestGreen else VillageNovaTheme.colors.softSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (completed) ForestGreen else VillageNovaTheme.colors.cardBorder
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (completed) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = PureWhite,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            if (idx < TRACKING_PROGRESSION.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(22.dp)
                                        .background(
                                            if (currentIndex > idx) ForestGreen else VillageNovaTheme.colors.cardBorder
                                        )
                                )
                            }
                        }

                        Column {
                            Text(
                                text = stepStatus.label,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (completed) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (completed) {
                                    VillageNovaTheme.colors.textPrimary
                                } else {
                                    VillageNovaTheme.colors.textSecondary
                                }
                            )
                            if (timeLabel != null) {
                                Text(
                                    text = timeLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderTotalLine(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall,
            color = if (highlight) VillageNovaTheme.colors.textPrimary else VillageNovaTheme.colors.textSecondary
        )
        Text(
            text = value,
            style = if (highlight) {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
            },
            color = if (highlight) {
                VillageNovaTheme.colors.onAccentContainer
            } else {
                VillageNovaTheme.colors.textPrimary
            }
        )
    }
}
