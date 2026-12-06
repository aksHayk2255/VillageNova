package com.villagenova.app.ui.screens.seller

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.SecondaryButton
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.SellerProductDetailsViewModel
import java.text.DateFormat
import java.util.Date

/**
 * Seller-specific Product Details screen with image gallery, listing status,
 * stock info, created date, Edit, Availability update, and confirmed Delete.
 */
@Composable
fun SellerProductDetailsScreen(
    productId: String,
    viewModel: SellerProductDetailsViewModel,
    onNavigateBack: () -> Unit,
    onEditProduct: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(productId) {
        viewModel.loadProduct(productId)
    }

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) {
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    if (showDeleteConfirm && uiState.product != null) {
        val target = uiState.product!!
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = VillageNovaTheme.colors.textPrimary,
            textContentColor = VillageNovaTheme.colors.textSecondary,
            title = { Text("Delete Product?") },
            text = {
                Text("Deleting \"${target.name}\" will permanently remove it from your store listings.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteProduct()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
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
                title = "Listing Details",
                subtitle = uiState.product?.category,
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            LoadingIndicator(
                message = "Loading listing details...",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        val product = uiState.product
        if (product == null) {
            EmptyState(
                title = "Listing unavailable",
                description = "This product could not be found or belongs to another seller.",
                actionLabel = "Back to Dashboard",
                onActionClick = onNavigateBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        val createdText = remember(product.createdAt) {
            if (product.createdAt > 0L) {
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(product.createdAt))
            } else {
                "Today"
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(VillageNovaTheme.dimens.screenHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (product.imagePaths.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(product.imagePaths, key = { index, path -> "${index}_$path" }) { _, path ->
                        SellerProductThumbnail(
                            imagePath = path,
                            productName = product.name,
                            category = product.category,
                            modifier = Modifier
                                .size(width = 220.dp, height = 180.dp)
                                .clip(MaterialTheme.shapes.large)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(MaterialTheme.shapes.large)
                ) {
                    SellerProductThumbnail(
                        imagePath = product.imagePaths.firstOrNull(),
                        productName = product.name,
                        category = product.category,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = product.category,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = VillageNovaTheme.colors.accentContainer
                        ) {
                            Text(
                                text = product.listingStatus.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = VillageNovaTheme.colors.onAccentContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = VillageNovaTheme.colors.textPrimary
                    )

                    Text(
                        text = "${Formatters.formatCurrency(product.price)} / ${product.unit}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = product.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = VillageNovaTheme.colors.textSecondary
                    )

                    DetailMetaRow(
                        icon = Icons.Rounded.Inventory2,
                        label = "Stock Quantity: ${product.stock} ${product.unit}(s)"
                    )
                    DetailMetaRow(
                        icon = Icons.Rounded.LocationOn,
                        label = "Location: ${product.sellerLocation}"
                    )
                    DetailMetaRow(
                        icon = Icons.Rounded.SwapHoriz,
                        label = if (product.barterAvailable) {
                            "Barter Enabled${product.barterPreference?.let { " • Looking for: $it" } ?: ""}"
                        } else {
                            "Barter Disabled"
                        }
                    )
                    DetailMetaRow(
                        icon = Icons.Rounded.CalendarToday,
                        label = "Created on $createdText"
                    )
                }
            }

            PrimaryButton(
                text = "Edit Product",
                leadingIcon = Icons.Rounded.Edit,
                containerColor = ForestGreen,
                contentColor = PureWhite,
                onClick = { onEditProduct(product.id) }
            )

            SecondaryButton(
                text = if (product.listingStatus == ListingStatus.PUBLISHED) {
                    "Mark as Unavailable"
                } else {
                    "Publish Listing"
                },
                onClick = viewModel::toggleAvailability
            )

            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Delete Product")
            }
        }
    }
}

@Composable
private fun DetailMetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = VillageNovaTheme.colors.textPrimary
        )
    }
}
