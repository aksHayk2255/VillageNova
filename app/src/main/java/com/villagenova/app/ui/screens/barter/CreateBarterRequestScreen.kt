package com.villagenova.app.ui.screens.barter

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.CashAdjustmentDirection
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.ui.components.CustomTextField
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.screens.auth.AuthFeedbackBanner
import com.villagenova.app.ui.screens.seller.SellerProductThumbnail
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.LocalAppStrings
import com.villagenova.app.utils.LocalImageStorage
import com.villagenova.app.viewmodel.CreateBarterRequestViewModel
import kotlinx.coroutines.launch

@Composable
fun CreateBarterRequestScreen(
    requestedProductId: String,
    viewModel: CreateBarterRequestViewModel,
    onRequestCreated: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showAddItemDialog by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                val persisted = LocalImageStorage.persistPickedImages(context, uris)
                viewModel.addImages(persisted)
            }
        }
    }

    LaunchedEffect(requestedProductId) {
        viewModel.initialize(requestedProductId)
    }

    LaunchedEffect(uiState.createdRequest) {
        val created = uiState.createdRequest ?: return@LaunchedEffect
        viewModel.consumeCreatedRequest()
        onRequestCreated(created.id)
    }

    if (showAddItemDialog) {
        AddOfferedItemDialog(
            isSaving = uiState.isAddingOwnedItem,
            onDismiss = { showAddItemDialog = false },
            onSave = { name, desc, cat, price, qty, unit ->
                viewModel.addMyBarterItem(name, desc, cat, price, qty, unit)
                showAddItemDialog = false
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CustomTopBar(
                title = "Propose Exchange",
                subtitle = "Offer one of your products in barter",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                LoadingIndicator(
                    message = "Preparing barter form...",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            uiState.requestedProduct == null -> {
                EmptyState(
                    title = "Product unavailable",
                    description = uiState.errorMessage ?: "Unable to load target product.",
                    icon = Icons.Rounded.SwapHoriz,
                    actionLabel = "Go Back",
                    onActionClick = onNavigateBack,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            else -> {
                val requested = uiState.requestedProduct!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(VillageNovaTheme.dimens.screenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Target Requested Product Card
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
                            Text(
                                text = "YOU ARE REQUESTING",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = VillageNovaTheme.colors.onAccentContainer
                            )
                            Text(
                                text = requested.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = VillageNovaTheme.colors.textPrimary
                            )
                            Text(
                                text = "Owner: ${requested.sellerName} • ${requested.stock} ${requested.unit} available",
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                            QuantityStepperRow(
                                label = "Requested Quantity (${requested.unit})",
                                value = uiState.requestedQuantity,
                                onDecrement = viewModel::decrementRequestedQty,
                                onIncrement = viewModel::incrementRequestedQty
                            )
                        }
                    }

                    // Select Offered Product Card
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SELECT ITEM TO OFFER",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(onClick = { showAddItemDialog = true }) {
                                    Text("+ Add My Item", color = MaterialTheme.colorScheme.primary)
                                }
                            }

                            if (uiState.myOwnedProducts.isEmpty()) {
                                Text(
                                    text = "You have no published items to offer yet. Tap \"+ Add My Item\" above to add an item you own.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                            } else {
                                uiState.myOwnedProducts.forEach { owned ->
                                    val selected = owned.id == uiState.selectedOfferedProductId
                                    Surface(
                                        onClick = { viewModel.selectOfferedProduct(owned.id) },
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else VillageNovaTheme.colors.softSurface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else VillageNovaTheme.colors.cardBorder
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            RadioButton(
                                                selected = selected,
                                                onClick = { viewModel.selectOfferedProduct(owned.id) }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = owned.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = VillageNovaTheme.colors.textPrimary
                                                )
                                                Text(
                                                    text = "${owned.stock} ${owned.unit} available • ${owned.category}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = VillageNovaTheme.colors.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }

                                QuantityStepperRow(
                                    label = "Quantity Offered",
                                    value = uiState.offeredQuantity,
                                    onDecrement = viewModel::decrementOfferedQty,
                                    onIncrement = viewModel::incrementOfferedQty
                                )
                            }

                            CustomTextField(
                                value = uiState.offeredDescription,
                                onValueChange = viewModel::onOfferedDescriptionChange,
                                label = "Description of Offered Item",
                                placeholder = "Condition, harvest date, pack details...",
                                singleLine = false
                            )

                            CustomTextField(
                                value = uiState.message,
                                onValueChange = viewModel::onMessageChange,
                                label = "Message to Owner (Optional)",
                                placeholder = "Suggest exchange terms or meetup convenience",
                                singleLine = false
                            )

                            OutlinedButton(
                                onClick = {
                                    imagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Attach Optional Photos of Offered Item", color = MaterialTheme.colorScheme.primary)
                            }

                            if (uiState.localImagePaths.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    itemsIndexed(uiState.localImagePaths, key = { index, path -> "${index}_$path" }) { _, path ->
                                        SellerProductThumbnail(
                                            imagePath = path,
                                            productName = "Offered item",
                                            category = SellerCatalogOptions.categories.first(),
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(MaterialTheme.shapes.medium)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Cash Adjustment Card (Proposal Only - No Payment Processed)
                    if (requested.barterPartialCashAllowed) {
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
                                    text = "OPTIONAL CASH ADJUSTMENT PROPOSAL",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = VillageNovaTheme.colors.onAccentContainer
                                )
                                CustomTextField(
                                    value = uiState.cashAdjustmentInput,
                                    onValueChange = viewModel::onCashAdjustmentChange,
                                    label = "Proposed Cash Difference (INR)",
                                    placeholder = "0",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                )
                                if ((uiState.cashAdjustmentInput.toDoubleOrNull() ?: 0.0) > 0.0) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(
                                            CashAdjustmentDirection.REQUESTER_PAYS,
                                            CashAdjustmentDirection.RECEIVER_PAYS
                                        ).forEach { dir ->
                                            FilterChip(
                                                selected = uiState.cashDirection == dir,
                                                onClick = { viewModel.onCashDirectionChange(dir) },
                                                label = { Text(dir.label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = ForestGreen,
                                                    selectedLabelColor = PureWhite
                                                )
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "Note: Cash adjustments are proposed terms settled directly during exchange.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                            }
                        }
                    }

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        AuthFeedbackBanner(message = uiState.errorMessage.orEmpty(), isError = true)
                    }

                    PrimaryButton(
                        text = "Submit Exchange Request",
                        leadingIcon = Icons.Rounded.SwapHoriz,
                        isLoading = uiState.isSubmitting,
                        containerColor = ForestGreen,
                        contentColor = PureWhite,
                        onClick = viewModel::submitRequest
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun QuantityStepperRow(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = VillageNovaTheme.colors.textPrimary
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrement) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            IconButton(onClick = onIncrement) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase")
            }
        }
    }
}

@Composable
private fun AddOfferedItemDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SellerCatalogOptions.keralaCategories.first()) }
    var price by remember { mutableStateOf("100") }
    var quantity by remember { mutableStateOf("5") }
    var selectedUnit by remember { mutableStateOf(SellerCatalogOptions.keralaUnits.first()) }
    val strings = LocalAppStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = VillageNovaTheme.colors.textPrimary,
        textContentColor = VillageNovaTheme.colors.textSecondary,
        title = { Text("Add Item to Offer in Barter") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CustomTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Item Name",
                    placeholder = "e.g., Palakkadan Matta Rice"
                )
                CustomTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description",
                    placeholder = "Harvest quality and pack details",
                    singleLine = false
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SellerCatalogOptions.keralaCategories, key = { it }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(strings.translateCategory(cat)) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = "Qty",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    CustomTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = "Est. Value",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SellerCatalogOptions.keralaUnits, key = { it }) { unit ->
                        FilterChip(
                            selected = selectedUnit == unit,
                            onClick = { selectedUnit = unit },
                            label = { Text(unit) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = { onSave(name, description, selectedCategory, price, quantity, selectedUnit) }
            ) {
                Text("Add Item", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = VillageNovaTheme.colors.textSecondary)
            }
        }
    )
}
