package com.villagenova.app.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.villagenova.app.data.model.AdminChartPoint
import com.villagenova.app.data.model.AdminDateRange
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.SectionHeader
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
fun AdminOverviewSection(
    state: AdminDashboardUiState,
    viewModel: AdminDashboardViewModel
) {
    if (state.isLoading && state.overview.totalUsers == 0 && state.overview.totalProducts == 0) {
        LoadingIndicator(message = "Loading marketplace overview...", modifier = Modifier.fillMaxSize())
        return
    }
    if (!state.errorMessage.isNullOrBlank() && state.overview.totalUsers == 0) {
        EmptyState(
            title = "Dashboard unavailable",
            description = state.errorMessage,
            actionLabel = "Retry",
            onActionClick = viewModel::refreshOverview,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    val ov = state.overview
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AdminDateRangeRow(
                selected = state.selectedRange,
                onSelect = viewModel::selectDateRange
            )
        }

        item {
            SectionHeader(title = "User Statistics", subtitle = "Registered community accounts")
            StatGrid(
                items = listOf(
                    StatItem("Total Users", ov.totalUsers.toString(), MintGreen),
                    StatItem("Customers", ov.totalCustomers.toString(), DarkTextPrimary),
                    StatItem("Sellers", ov.totalSellers.toString(), HarvestYellow),
                    StatItem("Active", ov.activeUsers.toString(), MintGreen),
                    StatItem("Suspended", ov.suspendedUsers.toString(), MaterialTheme.colorScheme.error),
                    StatItem("Recent Reg.", ov.recentlyRegisteredUsers.toString(), HarvestYellow)
                )
            )
        }

        item {
            SectionHeader(title = "Product Statistics", subtitle = "Catalog & moderation status")
            StatGrid(
                items = listOf(
                    StatItem("Total Listed", ov.totalProducts.toString(), MintGreen),
                    StatItem("Active", ov.activeProducts.toString(), MintGreen),
                    StatItem("Pending", ov.pendingProducts.toString(), HarvestYellow),
                    StatItem("Rejected", ov.rejectedProducts.toString(), MaterialTheme.colorScheme.error),
                    StatItem("Out of Stock", ov.outOfStockProducts.toString(), HarvestYellow),
                    StatItem("Reported", ov.reportedProducts.toString(), MaterialTheme.colorScheme.error)
                )
            )
        }

        item {
            SectionHeader(
                title = "Order Statistics",
                subtitle = "Gross value ${Formatters.formatCurrency(ov.totalOrderValue)}"
            )
            StatGrid(
                items = listOf(
                    StatItem("Total Orders", ov.totalOrders.toString(), MintGreen),
                    StatItem("Pending", ov.pendingOrders.toString(), HarvestYellow),
                    StatItem("Processing", ov.processingOrders.toString(), MintGreen),
                    StatItem("Shipped", ov.shippedOrders.toString(), MintGreen),
                    StatItem("Delivered", ov.deliveredOrders.toString(), MintGreen),
                    StatItem("Cancelled", ov.cancelledOrders.toString(), MaterialTheme.colorScheme.error)
                )
            )
        }

        item {
            SectionHeader(title = "Barter Statistics", subtitle = "Community exchange overview")
            StatGrid(
                items = listOf(
                    StatItem("Total Requests", ov.totalBarterRequests.toString(), MintGreen),
                    StatItem("Pending", ov.pendingBarterRequests.toString(), HarvestYellow),
                    StatItem("Accepted", ov.acceptedBarterRequests.toString(), MintGreen),
                    StatItem("Completed", ov.completedBarterExchanges.toString(), MintGreen),
                    StatItem("Rejected", ov.rejectedBarterRequests.toString(), DarkTextSecondary),
                    StatItem("Disputed", ov.disputedBarterExchanges.toString(), MaterialTheme.colorScheme.error)
                )
            )
        }

        item {
            SectionHeader(
                title = "Payment Statistics",
                subtitle = ov.demoPaymentLabel
            )
            StatGrid(
                items = listOf(
                    StatItem("Simulated Tx (DEMO)", ov.totalSimulatedTransactions.toString(), HarvestYellow),
                    StatItem("Demo Success", ov.successfulDemoPayments.toString(), MintGreen),
                    StatItem("Demo Failed", ov.failedDemoPayments.toString(), MaterialTheme.colorScheme.error),
                    StatItem("COD Orders", ov.codOrders.toString(), MintGreen),
                    StatItem("COD Pending", ov.pendingCodPayments.toString(), HarvestYellow),
                    StatItem("Open Risk Flags", ov.openRiskFlags.toString(), MaterialTheme.colorScheme.error)
                )
            )
        }

        item {
            AdminChartCard(
                title = "User Registration Activity",
                points = ov.userRegistrationsChart,
                barColor = MintGreen
            )
        }
        item {
            AdminChartCard(
                title = "Order Activity",
                points = ov.orderActivityChart,
                barColor = HarvestYellow
            )
        }
        item {
            AdminChartCard(
                title = "Product Category Distribution",
                points = ov.categoryDistributionChart,
                barColor = MintGreen
            )
        }
        item {
            AdminChartCard(
                title = "Monthly Marketplace Activity (Orders + Users + Barter)",
                points = ov.monthlyActivityChart.map {
                    AdminChartPoint(it.month, it.users + it.orders + it.barters + it.products)
                },
                barColor = HarvestYellow
            )
        }
        item {
            AdminChartCard(
                title = "Barter Activity Overview",
                points = ov.barterOverviewChart,
                barColor = MintGreen
            )
        }
    }
}

@Composable
fun AdminAnalyticsSection(
    state: AdminDashboardUiState,
    viewModel: AdminDashboardViewModel
) {
    val report = state.analytics
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AdminDateRangeRow(
                selected = state.selectedRange,
                onSelect = viewModel::selectDateRange
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = DarkForestSurface,
                border = BorderStroke(1.dp, DarkOutline)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "CSV Reports Export (Sanitized DB Records)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MintGreen
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("analytics", "users", "products", "orders", "barter")) { type ->
                            OutlinedButton(
                                onClick = { viewModel.exportCsv(type) },
                                enabled = !state.isMutating,
                                border = BorderStroke(1.dp, MintGreen.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MintGreen)
                            ) {
                                Text("Export ${type.replaceFirstChar { it.uppercase() }} CSV")
                            }
                        }
                    }
                }
            }
        }

        item {
            AdminChartCard(
                title = "District-Wise User Distribution",
                points = report.districtUsers.map { AdminChartPoint(it.district, it.count) },
                barColor = MintGreen
            )
        }

        item {
            AdminChartCard(
                title = "District-Wise Seller Distribution",
                points = report.districtSellers.map { AdminChartPoint(it.district, it.count) },
                barColor = HarvestYellow
            )
        }

        item {
            AdminChartCard(
                title = "Monthly Registration Statistics",
                points = report.monthlyRegistrations.map { AdminChartPoint(it.month, it.users) },
                barColor = MintGreen
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = DarkForestSurface,
                border = BorderStroke(1.dp, DarkOutline)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Popular Categories & Best-Selling Products",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkTextPrimary
                    )
                    Text(
                        text = "Orders in range: ${report.totalOrderTrendCount} • Barters in range: ${report.totalBarterTrendCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = HarvestYellow
                    )
                    HorizontalDivider(color = DarkOutline)
                    report.popularCategories.take(8).forEach { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cat.category, color = DarkTextPrimary, modifier = Modifier.weight(1f))
                            Text(
                                "${cat.listedCount} listed • ${cat.unitsSold} sold",
                                color = MintGreen,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (report.bestSellingProducts.isNotEmpty()) {
                        HorizontalDivider(color = DarkOutline)
                        report.bestSellingProducts.take(6).forEach { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(p.productName, color = DarkTextPrimary, modifier = Modifier.weight(1f))
                                Text(
                                    "${p.unitsSold} sold • ${Formatters.formatCurrency(p.revenue)}",
                                    color = HarvestYellow,
                                    style = MaterialTheme.typography.bodySmall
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
private fun AdminDateRangeRow(
    selected: AdminDateRange,
    onSelect: (AdminDateRange) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(AdminDateRange.entries) { range ->
            FilterChip(
                selected = selected == range,
                onClick = { onSelect(range) },
                label = { Text(range.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ForestGreen,
                    selectedLabelColor = DarkTextPrimary
                )
            )
        }
    }
}

private data class StatItem(val title: String, val value: String, val color: Color)

@Composable
private fun StatGrid(items: List<StatItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { stat ->
                    ElevatedCard(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stat.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stat.value,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = stat.color
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AdminChartCard(
    title: String,
    points: List<AdminChartPoint>,
    barColor: Color
) {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = DarkForestSurface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = DarkTextPrimary
            )
            if (points.isEmpty() || points.all { it.count == 0 }) {
                Text(
                    text = "No activity recorded for this range.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary
                )
            } else {
                val maxCount = (points.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    val count = points.size
                    val slotWidth = size.width / count.toFloat()
                    val barWidth = (slotWidth * 0.6f).coerceAtLeast(8f)
                    points.forEachIndexed { idx, pt ->
                        val ratio = pt.count.toFloat() / maxCount.toFloat()
                        val barHeight = (size.height - 8f) * ratio
                        val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                        drawRect(
                            color = barColor,
                            topLeft = Offset(x, size.height - barHeight),
                            size = Size(barWidth, barHeight.coerceAtLeast(3f))
                        )
                    }
                }
                points.take(8).forEach { pt ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkTextSecondary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = DarkForestSurfaceVariant,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = pt.count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = barColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
