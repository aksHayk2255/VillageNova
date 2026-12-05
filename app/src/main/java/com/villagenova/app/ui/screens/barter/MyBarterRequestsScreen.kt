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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.BarterRequest
import com.villagenova.app.data.model.BarterRequestStatus
import com.villagenova.app.data.model.CashAdjustmentDirection
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkOutline
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.MintGreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.MyBarterRequestsViewModel

@Composable
fun MyBarterRequestsScreen(
    viewModel: MyBarterRequestsViewModel,
    onOpenRequestDetails: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onScreenEntered()
    }

    val activeList = if (uiState.selectedTab == 0) uiState.sentRequests else uiState.receivedRequests

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CustomTopBar(
                title = "My Barter Requests",
                subtitle = "Manage sent proposals & incoming offers",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(
                selectedTabIndex = uiState.selectedTab,
                containerColor = DarkForestSurface,
                contentColor = MintGreen
            ) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text("Sent (${uiState.sentRequests.size})") }
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("Received (${uiState.receivedRequests.size})") }
                )
            }

            LazyRow(
                contentPadding = PaddingValues(
                    horizontal = VillageNovaTheme.dimens.screenHorizontalPadding,
                    vertical = 8.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedStatusFilter == null,
                        onClick = { viewModel.selectStatusFilter(null) },
                        label = { Text("All") }
                    )
                }
                items(BarterRequestStatus.entries) { status ->
                    FilterChip(
                        selected = uiState.selectedStatusFilter == status,
                        onClick = { viewModel.selectStatusFilter(status) },
                        label = { Text(status.label) }
                    )
                }
            }

            when {
                uiState.isLoading -> {
                    LoadingIndicator(
                        message = "Loading barter requests...",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !uiState.errorMessage.isNullOrBlank() && activeList.isEmpty() -> {
                    EmptyState(
                        title = "Unable to load requests",
                        description = uiState.errorMessage.orEmpty(),
                        icon = Icons.Rounded.SwapHoriz,
                        actionLabel = "Retry",
                        onActionClick = viewModel::refresh,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                activeList.isEmpty() -> {
                    EmptyState(
                        title = if (uiState.selectedTab == 0) "No sent requests" else "No incoming requests",
                        description = if (uiState.selectedTab == 0) {
                            "Explore the Barter Hub to propose your first goods exchange."
                        } else {
                            "Incoming barter offers for your products will appear here."
                        },
                        icon = Icons.Rounded.SwapHoriz,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(VillageNovaTheme.dimens.screenHorizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(activeList, key = { it.id }) { req ->
                            BarterRequestSummaryCard(
                                request = req,
                                isReceivedTab = uiState.selectedTab == 1,
                                onClick = { onOpenRequestDetails(req.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarterRequestSummaryCard(
    request: BarterRequest,
    isReceivedTab: Boolean,
    onClick: () -> Unit
) {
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
                    text = if (isReceivedTab) {
                        "From: ${request.requester.fullName}"
                    } else {
                        "To: ${request.receiver.fullName}"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DarkTextPrimary
                )
                BarterStatusBadge(status = request.status)
            }

            Text(
                text = "Requested: ${request.requestedQuantity} × ${request.requestedProduct?.name ?: "Product"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MintGreen
            )
            Text(
                text = "Offered: ${request.offeredQuantity} × ${request.offeredProduct?.name ?: "Offered Item"}",
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextSecondary
            )

            if (request.cashAdjustment.amount > 0 && request.cashAdjustment.direction != CashAdjustmentDirection.NONE) {
                Text(
                    text = "Cash proposal: ${Formatters.formatCurrency(request.cashAdjustment.amount)} (${request.cashAdjustment.direction.label})",
                    style = MaterialTheme.typography.labelMedium,
                    color = HarvestYellow
                )
            }

            if (request.flaggedForReview) {
                Text(
                    text = "Flagged for Admin Review",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
