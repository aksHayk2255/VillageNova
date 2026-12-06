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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.BarterCoordinationMethod
import com.villagenova.app.data.model.BarterRequest
import com.villagenova.app.data.model.BarterRequestStatus
import com.villagenova.app.data.model.CashAdjustmentDirection
import com.villagenova.app.ui.components.CustomTextField
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.BarterRequestDetailsViewModel

@Composable
fun BarterRequestDetailsScreen(
    requestId: String,
    viewModel: BarterRequestDetailsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showAcceptConfirmDialog by remember { mutableStateOf(false) }
    var showAcceptCounterConfirmDialog by remember { mutableStateOf(false) }
    var showCounterOfferDialog by remember { mutableStateOf(false) }
    var showFlagDialog by remember { mutableStateOf(false) }

    LaunchedEffect(requestId) {
        viewModel.loadRequest(requestId)
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    if (showAcceptConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showAcceptConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = VillageNovaTheme.colors.textPrimary,
            textContentColor = VillageNovaTheme.colors.textSecondary,
            title = { Text("Confirm Exchange Acceptance") },
            text = { Text("Accepting commits to coordinating this barter swap. Inventory will update once both parties confirm delivery/receipt.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAcceptConfirmDialog = false
                        viewModel.acceptRequest()
                    }
                ) { Text("Accept Exchange", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showAcceptConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAcceptCounterConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showAcceptCounterConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = VillageNovaTheme.colors.textPrimary,
            textContentColor = VillageNovaTheme.colors.textSecondary,
            title = { Text("Confirm Counter-Offer Terms") },
            text = { Text("Do you explicitly agree to the proposed counter-offer quantities and cash adjustment?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAcceptCounterConfirmDialog = false
                        viewModel.respondToCounterOffer(accept = true)
                    }
                ) { Text("Confirm & Accept", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showAcceptCounterConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCounterOfferDialog && uiState.request != null) {
        CounterOfferDialog(
            request = uiState.request!!,
            onDismiss = { showCounterOfferDialog = false },
            onSend = { offQty, reqQty, cash, dir, msg, days ->
                showCounterOfferDialog = false
                viewModel.sendCounterOffer(offQty, reqQty, cash, dir, msg, days)
            }
        )
    }

    if (showFlagDialog) {
        FlagIssueDialog(
            onDismiss = { showFlagDialog = false },
            onSubmit = { reason ->
                showFlagDialog = false
                viewModel.flagIssue(reason)
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CustomTopBar(
                title = "Barter Request Details",
                subtitle = "Exchange terms & coordination",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                LoadingIndicator(
                    message = "Loading exchange details...",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            uiState.request == null -> {
                EmptyState(
                    title = "Request not found",
                    description = uiState.errorMessage ?: "Unable to load this barter request.",
                    icon = Icons.Rounded.SwapHoriz,
                    actionLabel = "Go Back",
                    onActionClick = onNavigateBack,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            else -> {
                val req = uiState.request!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(VillageNovaTheme.dimens.screenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Status & Participants Header
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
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
                                    text = "Exchange Summary",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                                BarterStatusBadge(status = req.status)
                            }
                            Text(
                                text = "Requester: ${req.requester.fullName} (${req.requester.village.ifBlank { "Community" }})",
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                            Text(
                                text = "Product Owner: ${req.receiver.fullName} (${req.receiver.village.ifBlank { "Community" }})",
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                            if (req.flaggedForReview) {
                                Text(
                                    text = "Flagged for Admin Review: ${req.flagReason}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // Both Products Comparison
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "REQUESTED PRODUCT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = VillageNovaTheme.colors.onAccentContainer
                            )
                            Text(
                                text = "${req.requestedQuantity} × ${req.requestedProduct?.name ?: "Product"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = VillageNovaTheme.colors.textPrimary
                            )
                            HorizontalDivider(color = VillageNovaTheme.colors.cardBorder)
                            Text(
                                text = "OFFERED IN EXCHANGE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${req.offeredQuantity} × ${req.offeredProduct?.name ?: "Item"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = VillageNovaTheme.colors.textPrimary
                            )
                            if (req.offeredProductDescription.isNotBlank()) {
                                Text(
                                    text = req.offeredProductDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                            }
                            if (req.message.isNotBlank()) {
                                Text(
                                    text = "Message: \"${req.message}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                            }
                            if (req.cashAdjustment.amount > 0 && req.cashAdjustment.direction != CashAdjustmentDirection.NONE) {
                                Text(
                                    text = "Cash Adjustment: ${Formatters.formatCurrency(req.cashAdjustment.amount)} • ${req.cashAdjustment.direction.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VillageNovaTheme.colors.onAccentContainer
                                )
                            }
                        }
                    }

                    // Active Counter-Offer Card
                    if (req.status == BarterRequestStatus.COUNTER_OFFERED && req.counterOffer != null) {
                        val co = req.counterOffer
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = Color(0xFFEAF3FD),
                            border = BorderStroke(1.dp, Color(0xFF1565C0).copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "ACTIVE COUNTER-OFFER",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF1565C0)
                                )
                                Text(
                                    text = "Owner proposes: ${co.requestedQuantity} × requested item for ${co.offeredQuantity} × offered item",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                                if (co.cashAdjustment.amount > 0) {
                                    Text(
                                        text = "Proposed cash: ${Formatters.formatCurrency(co.cashAdjustment.amount)} (${co.cashAdjustment.direction.label})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.onAccentContainer
                                    )
                                }
                                if (co.message.isNotBlank()) {
                                    Text(
                                        text = co.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Owner Actions (PENDING or COUNTER_OFFERED)
                    if (uiState.isReceiver && (req.status == BarterRequestStatus.PENDING || req.status == BarterRequestStatus.COUNTER_OFFERED)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (req.status == BarterRequestStatus.PENDING) {
                                PrimaryButton(
                                    text = "Accept Exchange",
                                    isLoading = uiState.isUpdating,
                                    containerColor = ForestGreen,
                                    contentColor = PureWhite,
                                    onClick = { showAcceptConfirmDialog = true }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showCounterOfferDialog = true },
                                    enabled = !uiState.isUpdating,
                                    modifier = Modifier.weight(1f),
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, Color(0xFF1565C0))
                                ) {
                                    Text("Counter-Offer", color = Color(0xFF1565C0))
                                }
                                OutlinedButton(
                                    onClick = { viewModel.rejectRequest() },
                                    enabled = !uiState.isUpdating,
                                    modifier = Modifier.weight(1f),
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Reject", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    // Requester Actions
                    if (uiState.isRequester && req.status == BarterRequestStatus.COUNTER_OFFERED) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PrimaryButton(
                                text = "Accept Counter",
                                isLoading = uiState.isUpdating,
                                containerColor = ForestGreen,
                                contentColor = PureWhite,
                                onClick = { showAcceptCounterConfirmDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { viewModel.respondToCounterOffer(accept = false) },
                                enabled = !uiState.isUpdating,
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                            ) {
                                Text("Decline", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    if (uiState.isRequester && (req.status == BarterRequestStatus.PENDING || req.status == BarterRequestStatus.COUNTER_OFFERED)) {
                        OutlinedButton(
                            onClick = { viewModel.cancelRequest() },
                            enabled = !uiState.isUpdating,
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, VillageNovaTheme.colors.onAccentContainer.copy(alpha = 0.6f))
                        ) {
                            Text("Cancel Pending Request", color = VillageNovaTheme.colors.onAccentContainer)
                        }
                    }

                    // Exchange Coordination & Dual Completion Confirmation (ACCEPTED)
                    if (req.status == BarterRequestStatus.ACCEPTED || req.status == BarterRequestStatus.COMPLETED) {
                        ExchangeCoordinationSection(
                            request = req,
                            isRequester = uiState.isRequester,
                            isReceiver = uiState.isReceiver,
                            isUpdating = uiState.isUpdating,
                            onSaveCoordination = viewModel::updateCoordination,
                            onConfirmCompletion = viewModel::confirmCompletion
                        )
                    }

                    // Offer History
                    if (req.offerHistory.isNotEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "OFFER & STATUS HISTORY",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                req.offerHistory.forEach { entry ->
                                    Text(
                                        text = "• ${entry.action}: ${entry.offeredQuantity} offered ↔ ${entry.requestedQuantity} requested${if (entry.message.isNotBlank()) " (${entry.message})" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Flag for Admin Review button
                    if (!req.flaggedForReview && req.status in setOf(
                            BarterRequestStatus.PENDING,
                            BarterRequestStatus.COUNTER_OFFERED,
                            BarterRequestStatus.ACCEPTED
                        )
                    ) {
                        OutlinedButton(
                            onClick = { showFlagDialog = true },
                            enabled = !uiState.isUpdating,
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = VillageNovaTheme.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.padding(4.dp))
                            Text("Report Problem / Flag for Review", color = VillageNovaTheme.colors.textSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun ExchangeCoordinationSection(
    request: BarterRequest,
    isRequester: Boolean,
    isReceiver: Boolean,
    isUpdating: Boolean,
    onSaveCoordination: (BarterCoordinationMethod, String, String) -> Unit,
    onConfirmCompletion: () -> Unit
) {
    var selectedMethod by remember(request.id, request.deliveryCoordination.method) {
        mutableStateOf(request.deliveryCoordination.method)
    }
    var pickupLocation by remember(request.id, request.deliveryCoordination.pickupLocation) {
        mutableStateOf(request.deliveryCoordination.pickupLocation)
    }
    var notes by remember(request.id, request.deliveryCoordination.notes) {
        mutableStateOf(request.deliveryCoordination.notes)
    }

    val currentUserConfirmed = (isRequester && request.requesterConfirmedCompletion) ||
        (isReceiver && request.receiverConfirmedCompletion)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = VillageNovaTheme.colors.softSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "EXCHANGE INSTRUCTIONS & COORDINATION",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "1. Agree on pickup or local meetup below.\n2. Inspect exchanged goods in person.\n3. Both parties confirm receipt to finalize & update stock.",
                style = MaterialTheme.typography.bodySmall,
                color = VillageNovaTheme.colors.textSecondary
            )

            Text(
                text = "Confirmations: Requester (${if (request.requesterConfirmedCompletion) "Confirmed" else "Pending"}) • Owner (${if (request.receiverConfirmedCompletion) "Confirmed" else "Pending"})",
                style = MaterialTheme.typography.labelMedium,
                color = VillageNovaTheme.colors.onAccentContainer
            )

            if (request.status == BarterRequestStatus.ACCEPTED) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        listOf(
                            BarterCoordinationMethod.PICKUP,
                            BarterCoordinationMethod.LOCAL_MEETUP,
                            BarterCoordinationMethod.DELIVERY
                        )
                    ) { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ForestGreen,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }

                CustomTextField(
                    value = pickupLocation,
                    onValueChange = { pickupLocation = it },
                    label = "Pickup / Meetup Location",
                    placeholder = "e.g., Sundarpur Village Haat"
                )
                CustomTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Time & Contact Notes",
                    placeholder = "e.g., Saturday 10 AM"
                )
                OutlinedButton(
                    onClick = { onSaveCoordination(selectedMethod, pickupLocation, notes) },
                    enabled = !isUpdating,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                ) {
                    Text("Save Pickup / Delivery Plan", color = MaterialTheme.colorScheme.primary)
                }

                PrimaryButton(
                    text = if (currentUserConfirmed) "Waiting for Other Party Confirmation" else "Confirm Receipt & Complete",
                    leadingIcon = Icons.Rounded.CheckCircle,
                    enabled = !currentUserConfirmed && !isUpdating,
                    isLoading = isUpdating,
                    containerColor = ForestGreen,
                    contentColor = PureWhite,
                    onClick = onConfirmCompletion
                )
            }
        }
    }
}

@Composable
private fun CounterOfferDialog(
    request: BarterRequest,
    onDismiss: () -> Unit,
    onSend: (Int, Int, Double, CashAdjustmentDirection, String, Int) -> Unit
) {
    var offeredQty by remember { mutableStateOf(request.offeredQuantity.toString()) }
    var requestedQty by remember { mutableStateOf(request.requestedQuantity.toString()) }
    var cashAmount by remember { mutableStateOf(request.cashAdjustment.amount.toInt().toString()) }
    var direction by remember { mutableStateOf(CashAdjustmentDirection.REQUESTER_PAYS) }
    var message by remember { mutableStateOf("") }
    var expiresDays by remember { mutableStateOf("5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = VillageNovaTheme.colors.textPrimary,
        textContentColor = VillageNovaTheme.colors.textSecondary,
        title = { Text("Send Counter-Offer") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CustomTextField(
                    value = offeredQty,
                    onValueChange = { offeredQty = it },
                    label = "Alternative Offered Qty",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                CustomTextField(
                    value = requestedQty,
                    onValueChange = { requestedQty = it },
                    label = "Requested Qty",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                CustomTextField(
                    value = cashAmount,
                    onValueChange = { cashAmount = it },
                    label = "Cash Adjustment (INR)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                CustomTextField(
                    value = expiresDays,
                    onValueChange = { expiresDays = it },
                    label = "Expires in (Days)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                CustomTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = "Message",
                    placeholder = "Explain proposed adjustment",
                    singleLine = false
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val off = offeredQty.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val req = requestedQty.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val cash = cashAmount.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val days = expiresDays.toIntOrNull()?.coerceIn(1, 30) ?: 5
                    onSend(
                        off,
                        req,
                        cash,
                        if (cash > 0.0) direction else CashAdjustmentDirection.NONE,
                        message,
                        days
                    )
                }
            ) {
                Text("Send Offer", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun FlagIssueDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = VillageNovaTheme.colors.textPrimary,
        textContentColor = VillageNovaTheme.colors.textSecondary,
        title = { Text("Flag Exchange for Admin Review") },
        text = {
            CustomTextField(
                value = reason,
                onValueChange = { reason = it },
                label = "Issue Description",
                placeholder = "Describe mismatch, no-show, or quality concern",
                singleLine = false
            )
        },
        confirmButton = {
            TextButton(
                enabled = reason.trim().length >= 5,
                onClick = { onSubmit(reason.trim()) }
            ) {
                Text("Submit Flag", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
