package com.villagenova.app.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.villagenova.app.data.model.AdminManagedBarter
import com.villagenova.app.data.model.AdminManagedProduct
import com.villagenova.app.data.model.AdminManagedUser
import com.villagenova.app.data.model.AdminUserDetail
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.SecondaryButton
import com.villagenova.app.ui.screens.seller.SellerProductThumbnail
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkForestSurfaceVariant
import com.villagenova.app.ui.theme.DarkOutline
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.MintGreen
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.AdminDashboardUiState
import com.villagenova.app.viewmodel.AdminDashboardViewModel

@Composable
fun AdminUsersSection(
    state: AdminDashboardUiState,
    viewModel: AdminDashboardViewModel
) {
    var pendingStatusChange by remember { mutableStateOf<Pair<AdminManagedUser, Boolean>?>(null) }

    pendingStatusChange?.let { (targetUser, activate) ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingStatusChange = null },
            containerColor = DarkForestSurface,
            title = { Text(if (activate) "Activate Account?" else "Suspend Account?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (activate) {
                            "Reactivate ${targetUser.fullName}? They will regain access to VillageNova."
                        } else {
                            "Suspending ${targetUser.fullName} preserves all user & transaction history but blocks login."
                        },
                        color = DarkTextSecondary
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(400) },
                        label = { Text(if (activate) "Optional note" else "Reason for suspension (required)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = activate || reason.trim().length >= 3,
                    onClick = {
                        pendingStatusChange = null
                        viewModel.toggleUserActiveStatus(targetUser.id, activate, reason)
                    }
                ) {
                    Text(
                        if (activate) "Activate" else "Confirm Suspend",
                        color = if (activate) MintGreen else MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStatusChange = null }) { Text("Cancel") }
            }
        )
    }

    state.selectedUserDetail?.let { detail ->
        UserDetailDialog(detail = detail, onDismiss = viewModel::closeUserDetail)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.userSearch,
                onValueChange = viewModel::onUserSearchChange,
                label = { Text("Search users by name, email or mobile") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(null to "All Roles", "CUSTOMER" to "Customers", "SELLER" to "Sellers", "ADMIN" to "Admins"), key = { it.second }) { (r, label) ->
                    AdminFilterChip(selected = state.userRoleFilter == r, onClick = { viewModel.onUserRoleFilter(r) }, label = label)
                }
                items(listOf("ACTIVE" to "Active", "SUSPENDED" to "Suspended", "REPORTED" to "Flagged"), key = { it.first }) { (s, label) ->
                    AdminFilterChip(selected = state.userStatusFilter == s, onClick = { viewModel.onUserStatusFilter(s) }, label = label)
                }
            }
        }
        if (state.userDistricts.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.userDistricts, key = { it }) { d ->
                        AdminFilterChip(selected = state.userDistrictFilter == d, onClick = { viewModel.onUserDistrictFilter(d) }, label = d)
                    }
                }
            }
        }

        when {
            state.isLoading && state.users.isEmpty() -> item { LoadingIndicator(message = "Loading users...") }
            state.users.isEmpty() -> item {
                EmptyState(title = "No users matched", description = "Adjust search or filters.", actionLabel = "Refresh", onActionClick = viewModel::loadUsers)
            }
            else -> items(state.users, key = { it.id }) { user ->
                val isSelf = user.id == state.adminUserId
                ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(user.fullName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkTextPrimary)
                            StatusBadge(
                                text = if (user.isActive) "ACTIVE" else "SUSPENDED",
                                color = if (user.isActive) MintGreen else MaterialTheme.colorScheme.error
                            )
                        }
                        Text("${user.role.displayName} • ${user.district.ifBlank { "Kerala" }} (${user.village})", style = MaterialTheme.typography.bodySmall, color = HarvestYellow)
                        Text(listOf(user.email, user.mobileNumber).filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                        if (user.openRiskFlagsCount > 0) {
                            Text("Open risk flags: ${user.openRiskFlagsCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (user.createdAt.isNotBlank()) {
                            Text("Registered: ${user.createdAt.take(10)}", style = MaterialTheme.typography.labelSmall, color = DarkTextSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.openUserDetail(user.id) }, modifier = Modifier.weight(1f)) {
                                Text("Profile & History")
                            }
                            if (!isSelf && user.role != UserRole.ADMIN) {
                                OutlinedButton(
                                    onClick = { pendingStatusChange = user to !user.isActive },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = if (user.isActive) MaterialTheme.colorScheme.error else MintGreen
                                    )
                                ) {
                                    Text(if (user.isActive) "Suspend" else "Activate")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserDetailDialog(detail: AdminUserDetail, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkForestSurface,
        title = { Text(detail.user.fullName) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Role: ${detail.user.role.displayName}", color = HarvestYellow)
                Text("District: ${detail.user.district} • Village: ${detail.user.village}", color = DarkTextSecondary)
                Text("Listings: ${detail.sellerListings.size} • Customer Orders: ${detail.customerOrders.size}", color = MintGreen)
                if (detail.user.suspensionReason.isNotBlank()) {
                    Text("Suspension reason: ${detail.user.suspensionReason}", color = MaterialTheme.colorScheme.error)
                }
                detail.sellerListings.take(5).forEach { p ->
                    Text("• Listing: ${p.name} (${Formatters.formatCurrency(p.price)})", style = MaterialTheme.typography.bodySmall, color = DarkTextPrimary)
                }
                detail.customerOrders.take(5).forEach { o ->
                    Text("• Order ${o.orderNumber}: ${o.orderStatus.label} (${Formatters.formatCurrency(o.totalAmount)})", style = MaterialTheme.typography.bodySmall, color = DarkTextPrimary)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = MintGreen) } }
    )
}

@Composable
fun AdminProductsSection(
    state: AdminDashboardUiState,
    viewModel: AdminDashboardViewModel
) {
    var moderationDialog by remember { mutableStateOf<Pair<AdminManagedProduct, String>?>(null) }

    moderationDialog?.let { (product, action) ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { moderationDialog = null },
            containerColor = DarkForestSurface,
            title = { Text("${action.lowercase().replaceFirstChar { it.uppercase() }} \"${product.name}\"?") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(400) },
                    label = { Text("Reason (min 5 characters)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = reason.trim().length >= 5,
                    onClick = {
                        moderationDialog = null
                        if (action == "REJECT") viewModel.rejectProduct(product.id, reason)
                        else viewModel.removeProduct(product.id, reason)
                    }
                ) { Text("Confirm", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { moderationDialog = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.productSearch,
                onValueChange = viewModel::onProductSearchChange,
                label = { Text("Search products, sellers, or districts") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = state.productDistrictFilter,
                onValueChange = viewModel::onProductDistrictFilterChange,
                label = { Text("Filter by seller district") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(null to "All", "PENDING" to "Pending", "APPROVED" to "Approved", "REJECTED" to "Rejected", "REMOVED" to "Removed"), key = { it.second }) { (s, label) ->
                    AdminFilterChip(selected = state.productModerationFilter == s, onClick = { viewModel.onProductModerationFilter(s) }, label = label)
                }
                item {
                    AdminFilterChip(selected = state.productReportedOnly, onClick = viewModel::onToggleReportedProductsOnly, label = "Reported Only")
                }
            }
        }
        item {
            val cats = state.productCategories.ifEmpty { SellerCatalogOptions.keralaCategories }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cats, key = { it }) { c ->
                    AdminFilterChip(selected = state.productCategoryFilter == c, onClick = { viewModel.onProductCategoryFilter(c) }, label = c)
                }
            }
        }

        when {
            state.isLoading && state.products.isEmpty() -> item { LoadingIndicator(message = "Loading products...") }
            state.products.isEmpty() -> item {
                EmptyState(title = "No products matched", description = "Adjust category, status or search filters.")
            }
            else -> items(state.products, key = { it.id }) { prod ->
                ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            SellerProductThumbnail(
                                imagePath = prod.images.firstOrNull(),
                                productName = prod.name,
                                category = prod.category,
                                modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.small)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(prod.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = DarkTextPrimary, modifier = Modifier.weight(1f))
                                    StatusBadge(
                                        text = prod.moderationStatus,
                                        color = when (prod.moderationStatus) {
                                            "APPROVED" -> MintGreen
                                            "PENDING" -> HarvestYellow
                                            else -> MaterialTheme.colorScheme.error
                                        }
                                    )
                                }
                                Text("${prod.category} • ${Formatters.formatCurrency(prod.price)} / ${prod.unit} • Stock: ${prod.stock}", style = MaterialTheme.typography.bodySmall, color = HarvestYellow)
                                Text("Seller: ${prod.sellerName} (${prod.sellerDistrict})", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                            }
                        }
                        if (prod.reportCount > 0) {
                            Text("User reports (${prod.reportCount}): ${prod.reports.joinToString { it.reason }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (prod.moderationReason.isNotBlank()) {
                            Text("Moderation note: ${prod.moderationReason}", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                        }
                        if (prod.moderationHistory.isNotEmpty()) {
                            Text("History: ${prod.moderationHistory.last().action} by ${prod.moderationHistory.last().actorName}", style = MaterialTheme.typography.labelSmall, color = MintGreen)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (prod.moderationStatus != "APPROVED") {
                                PrimaryButton(text = "Approve", onClick = { viewModel.approveProduct(prod.id) }, modifier = Modifier.weight(1f))
                            }
                            if (prod.moderationStatus != "REJECTED") {
                                OutlinedButton(onClick = { moderationDialog = prod to "REJECT" }, modifier = Modifier.weight(1f)) {
                                    Text("Reject", color = HarvestYellow)
                                }
                            }
                            if (prod.moderationStatus != "REMOVED") {
                                OutlinedButton(onClick = { moderationDialog = prod to "REMOVE" }, modifier = Modifier.weight(1f)) {
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminOrdersSection(
    state: AdminDashboardUiState,
    viewModel: AdminDashboardViewModel
) {
    state.selectedOrder?.let { ord ->
        AlertDialog(
            onDismissRequest = { viewModel.selectOrder(null) },
            containerColor = DarkForestSurface,
            title = { Text(ord.orderNumber) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Customer: ${ord.customerName} • Seller: ${ord.sellerName}", color = DarkTextPrimary)
                    Text("Status: ${ord.orderStatus.label} • Payment: ${ord.paymentMethod.label} (${ord.paymentStatus.label})", color = HarvestYellow)
                    if (ord.paymentMethod.name == "ONLINE") {
                        Text("DEMO / SIMULATED PAYMENT — No money transferred", style = MaterialTheme.typography.labelSmall, color = MintGreen)
                    }
                    Text("Address: ${ord.shippingAddress.houseName}, ${ord.shippingAddress.village}, ${ord.shippingAddress.district} - ${ord.shippingAddress.pinCode}", color = DarkTextSecondary)
                    HorizontalDivider(color = DarkOutline)
                    ord.items.forEach { item ->
                        Text("${item.quantity} × ${item.productName} = ${Formatters.formatCurrency(item.totalPrice)}", color = DarkTextPrimary)
                    }
                    HorizontalDivider(color = DarkOutline)
                    ord.statusHistory.forEach { step ->
                        Text("• ${step.status.label}: ${step.note}", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.selectOrder(null) }) { Text("Close", color = MintGreen) } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.orderSearch,
                onValueChange = viewModel::onOrderSearchChange,
                label = { Text("Search orders by number, customer, seller or product") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(null to "All Orders", "PENDING" to "Pending", "PROCESSING" to "Processing", "SHIPPED" to "Shipped", "DELIVERED" to "Delivered", "CANCELLED" to "Cancelled")) { (s, label) ->
                    AdminFilterChip(selected = state.orderStatusFilter == s, onClick = { viewModel.onOrderStatusFilter(s) }, label = label)
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(null to "All Payments", "FAILED" to "Failed Demo", "SUCCESS" to "Paid/Success", "COD_PENDING" to "COD Pending")) { (p, label) ->
                    AdminFilterChip(selected = state.orderPaymentStatusFilter == p, onClick = { viewModel.onOrderPaymentStatusFilter(p) }, label = label)
                }
                items(listOf("COD" to "COD Only", "ONLINE" to "Online (Demo)")) { (m, label) ->
                    AdminFilterChip(selected = state.orderPaymentMethodFilter == m, onClick = { viewModel.onOrderPaymentMethodFilter(m) }, label = label)
                }
            }
        }
        when {
            state.isLoading && state.orders.isEmpty() -> item { LoadingIndicator(message = "Loading orders...") }
            state.orders.isEmpty() -> item { EmptyState(title = "No orders matched", description = "Try clearing order filters.") }
            else -> items(state.orders, key = { it.id }) { order ->
                ElevatedCard(
                    onClick = { viewModel.selectOrder(order) },
                    colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(order.orderNumber, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MintGreen)
                            StatusBadge(text = order.orderStatus.label, color = HarvestYellow)
                        }
                        Text("${order.summaryTitle} • ${Formatters.formatCurrency(order.totalAmount)}", color = DarkTextPrimary)
                        Text("Customer: ${order.customerName} → Seller: ${order.sellerName}", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                        Text("${order.paymentMethod.label} (${if (order.paymentMethod.name == "ONLINE") "DEMO" else "COD"}) • ${order.paymentStatus.label}", style = MaterialTheme.typography.labelSmall, color = MintGreen)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminBarterSection(
    state: AdminDashboardUiState,
    viewModel: AdminDashboardViewModel
) {
    var noteTarget by remember { mutableStateOf<AdminManagedBarter?>(null) }
    var resolveTarget by remember { mutableStateOf<AdminManagedBarter?>(null) }

    noteTarget?.let { req ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { noteTarget = null },
            containerColor = DarkForestSurface,
            title = { Text("Add Investigation Note") },
            text = {
                OutlinedTextField(value = note, onValueChange = { note = it.take(1000) }, label = { Text("Administrative note") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(enabled = note.trim().length >= 3, onClick = { noteTarget = null; viewModel.addBarterNote(req.id, note) }) {
                    Text("Save Note", color = MintGreen)
                }
            },
            dismissButton = { TextButton(onClick = { noteTarget = null }) { Text("Cancel") } }
        )
    }

    resolveTarget?.let { req ->
        var resolution by remember { mutableStateOf("") }
        var clearFlag by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { resolveTarget = null },
            containerColor = DarkForestSurface,
            title = { Text("Resolve Barter Dispute") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Resolving records your decision without forcing completion or altering inventory.", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                    OutlinedTextField(value = resolution, onValueChange = { resolution = it.take(1000) }, label = { Text("Resolution details (min 5 chars)") }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clearFlag, onCheckedChange = { clearFlag = it })
                        Text("Clear review flag after resolving", color = DarkTextPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = resolution.trim().length >= 5, onClick = { resolveTarget = null; viewModel.resolveBarterDispute(req.id, resolution, clearFlag) }) {
                    Text("Resolve Dispute", color = MintGreen)
                }
            },
            dismissButton = { TextButton(onClick = { resolveTarget = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.barterSearch,
                onValueChange = viewModel::onBarterSearchChange,
                label = { Text("Search barter ID, users or products") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(null to "All", "PENDING" to "Pending", "ACCEPTED" to "Accepted", "COMPLETED" to "Completed", "REJECTED" to "Rejected")) { (s, label) ->
                    AdminFilterChip(selected = state.barterStatusFilter == s, onClick = { viewModel.onBarterStatusFilter(s) }, label = label)
                }
                item {
                    AdminFilterChip(selected = state.barterDisputedOnly, onClick = viewModel::onToggleBarterDisputedOnly, label = "Disputed Only")
                }
            }
        }
        when {
            state.isLoading && state.barterRequests.isEmpty() -> item { LoadingIndicator(message = "Loading barter requests...") }
            state.barterRequests.isEmpty() -> item { EmptyState(title = "No barter requests found", description = "Try clearing filters.") }
            else -> items(state.barterRequests, key = { it.id }) { req ->
                ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("ID: ${req.id.takeLast(8)}", style = MaterialTheme.typography.labelLarge, color = MintGreen)
                            StatusBadge(text = req.status, color = if (req.flaggedForReview) MaterialTheme.colorScheme.error else HarvestYellow)
                        }
                        Text("${req.requesterName} offers ${req.offeredQuantity} × ${req.offeredProductName}", color = DarkTextPrimary)
                        Text("For ${req.receiverName}'s ${req.requestedQuantity} × ${req.requestedProductName}", color = DarkTextSecondary)
                        if (req.cashAdjustmentAmount > 0) {
                            Text("Cash adjustment: ${Formatters.formatCurrency(req.cashAdjustmentAmount)} (${req.cashAdjustmentDirection})", style = MaterialTheme.typography.bodySmall, color = HarvestYellow)
                        }
                        if (req.flaggedForReview) {
                            Text("Dispute (${req.disputeStatus}): ${req.flagReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (req.disputeResolution.isNotBlank()) {
                            Text("Resolution: ${req.disputeResolution}", style = MaterialTheme.typography.bodySmall, color = MintGreen)
                        }
                        req.adminNotes.forEach { n ->
                            Text("Note (${n.adminName}): ${n.note}", style = MaterialTheme.typography.labelSmall, color = DarkTextSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { noteTarget = req }, modifier = Modifier.weight(1f)) { Text("Add Note") }
                            if (req.flaggedForReview && req.disputeStatus != "RESOLVED") {
                                PrimaryButton(text = "Resolve Dispute", onClick = { resolveTarget = req }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminRisksSection(
    state: AdminDashboardUiState,
    viewModel: AdminDashboardViewModel
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(null to "All Levels", "LOW" to "LOW", "MEDIUM" to "MEDIUM", "HIGH" to "HIGH")) { (r, label) ->
                    AdminFilterChip(selected = state.riskLevelFilter == r, onClick = { viewModel.onRiskLevelFilter(r) }, label = label)
                }
                items(listOf("OPEN" to "Open", "ESCALATED" to "Escalated", "REVIEWED" to "Reviewed", "DISMISSED" to "Dismissed")) { (s, label) ->
                    AdminFilterChip(selected = state.riskStatusFilter == s, onClick = { viewModel.onRiskStatusFilter(s) }, label = label)
                }
            }
        }
        when {
            state.isLoading && state.riskFlags.isEmpty() -> item { LoadingIndicator(message = "Loading risk indicators...") }
            state.riskFlags.isEmpty() -> item { EmptyState(title = "No matching risk flags", description = "Automated risk indicators appear here for human review.") }
            else -> items(state.riskFlags, key = { it.id }) { flag ->
                var note by remember(flag.id) { mutableStateOf("") }
                ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${flag.risk} (${flag.score}/100) • ${flag.type.replace('_', ' ')}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = if (flag.risk == "HIGH") MaterialTheme.colorScheme.error else HarvestYellow, modifier = Modifier.weight(1f))
                            StatusBadge(text = flag.status, color = MintGreen)
                        }
                        Text(flag.reason, color = DarkTextPrimary)
                        if (flag.userName.isNotBlank()) Text("User: ${flag.userName}", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                        if (flag.productName.isNotBlank()) Text("Product: ${flag.productName}", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                        if (flag.orderNumber.isNotBlank()) Text("Order: ${flag.orderNumber}", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                        flag.auditNotes.forEach { n ->
                            Text("Audit: $n", style = MaterialTheme.typography.labelSmall, color = DarkTextSecondary)
                        }
                        OutlinedTextField(value = note, onValueChange = { note = it.take(500) }, label = { Text("Investigation note") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PrimaryButton(text = "Review", onClick = { viewModel.reviewRiskFlag(flag.id, note) }, modifier = Modifier.weight(1f))
                            SecondaryButton(text = "Escalate", onClick = { viewModel.escalateRiskFlag(flag.id, note) }, modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { viewModel.dismissRiskFlag(flag.id, note) }, modifier = Modifier.weight(1f)) { Text("Dismiss") }
                        }
                        Text("Note: Risk flags are potential concerns, not proof of fraud. Review before suspending accounts.", style = MaterialTheme.typography.labelSmall, color = MintGreen)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminNotificationsSection(
    state: AdminDashboardUiState,
    viewModel: AdminDashboardViewModel
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.unreadNotificationsCount > 0) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = viewModel::markAllNotificationsRead) {
                        Text("Mark all read", color = MintGreen)
                    }
                }
            }
        }
        if (state.notifications.isEmpty()) {
            item {
                EmptyState(title = "No admin alerts yet", description = "Seller registrations, pending listings, reports, and disputes appear here.")
            }
        } else {
            items(state.notifications, key = { it.id }) { notif ->
                ElevatedCard(
                    onClick = { viewModel.onNotificationClicked(notif) },
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = if (notif.isRead) DarkForestSurface else DarkForestSurfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(notif.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = DarkTextPrimary)
                            if (!notif.isRead) StatusBadge(text = "NEW", color = HarvestYellow)
                        }
                        Text(notif.message, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                        Text("Tap to open ${notif.type.replace('_', ' ').lowercase()}", style = MaterialTheme.typography.labelSmall, color = MintGreen)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminFilterChip(selected: Boolean, onClick: () -> Unit, label: String) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = ForestGreen,
            selectedLabelColor = DarkTextPrimary
        )
    )
}

@Composable
private fun StatusBadge(text: String, color: Color) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.65f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
