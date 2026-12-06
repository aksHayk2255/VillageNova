package com.villagenova.app.ui.screens.seller

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.ui.components.CustomTextField
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.SecondaryButton
import com.villagenova.app.ui.screens.auth.AuthFeedbackBanner
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.LocalImageStorage
import com.villagenova.app.utils.isRemoteOrHostedImageRef
import com.villagenova.app.viewmodel.SellerProductFormViewModel
import kotlinx.coroutines.launch

/**
 * Unified Add New Listing & Edit Product screen with gallery image picking,
 * category/unit dropdowns, barter preferences, Draft/Publish actions, and validation.
 */
@Composable
fun SellerProductFormScreen(
    productId: String?,
    viewModel: SellerProductFormViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isEditing = productId != null

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                val persistedPaths = LocalImageStorage.persistPickedImages(context, uris)
                viewModel.addImages(persistedPaths)
            }
        }
    }

    LaunchedEffect(productId) {
        viewModel.initialize(productId)
    }

    LaunchedEffect(uiState.saveCompleted) {
        if (uiState.saveCompleted) {
            viewModel.consumeSaveCompleted()
            onNavigateBack()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CustomTopBar(
                title = if (isEditing) "Edit Product" else "Add New Listing",
                subtitle = if (isEditing) {
                    "Update your VillageNova listing"
                } else {
                    "Bring your products to the VillageNova marketplace."
                },
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            LoadingIndicator(
                message = "Loading product details...",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(VillageNovaTheme.dimens.screenHorizontalPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = VillageNovaTheme.dimens.maxReadableWidth),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(VillageNovaTheme.dimens.spaceLarge),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Product Information",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = VillageNovaTheme.colors.textPrimary
                        )

                        CustomTextField(
                            value = uiState.name,
                            onValueChange = viewModel::onNameChange,
                            label = "Product Name",
                            placeholder = "e.g., Wayanadan Black Pepper",
                            leadingIcon = Icons.Rounded.ShoppingBag,
                            errorText = uiState.nameError,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )

                        SellerDropdownField(
                            label = "Product Category",
                            selectedValue = uiState.category,
                            options = SellerCatalogOptions.keralaCategories,
                            onOptionSelected = viewModel::onCategoryChange,
                            errorText = uiState.categoryError
                        )

                        CustomTextField(
                            value = uiState.description,
                            onValueChange = viewModel::onDescriptionChange,
                            label = "Product Description",
                            placeholder = "Describe harvest method, quality, or craft details",
                            leadingIcon = Icons.Rounded.Description,
                            singleLine = false,
                            errorText = uiState.descriptionError,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )

                        // AI Product Description Helper
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = VillageNovaTheme.colors.softSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "AI Description Assistant",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "Add optional ingredients/materials or special traits. AI uses only your entered facts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )

                                CustomTextField(
                                    value = uiState.aiMaterialsOrIngredients,
                                    onValueChange = viewModel::onAiMaterialsChange,
                                    label = "Ingredients / Materials (Optional)",
                                    placeholder = "e.g., Unpolished heirloom ragi, hand-spun cotton"
                                )

                                CustomTextField(
                                    value = uiState.aiSpecialCharacteristics,
                                    onValueChange = viewModel::onAiCharacteristicsChange,
                                    label = "Special Characteristics (Optional)",
                                    placeholder = "e.g., Sun-dried, woven in 3 days, reusable jar"
                                )

                                OutlinedButton(
                                    onClick = viewModel::generateDescriptionWithAi,
                                    enabled = !uiState.isGeneratingDescription,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                ) {
                                    if (uiState.isGeneratingDescription) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text("Generating with Gemini AI...", color = MaterialTheme.colorScheme.primary)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text(
                                            text = if (uiState.generatedDescription != null) "Regenerate with AI" else "Generate with AI",
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                if (!uiState.aiDescriptionError.isNullOrBlank()) {
                                    Text(
                                        text = uiState.aiDescriptionError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                val generated = uiState.generatedDescription
                                if (generated != null) {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            VillageNovaTheme.colors.onAccentContainer.copy(alpha = 0.4f)
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "AI-GENERATED PREVIEW (APPROVE & EDIT BEFORE PUBLISHING)",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = VillageNovaTheme.colors.onAccentContainer
                                            )
                                            Text(
                                                text = generated.attractiveTitle,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = VillageNovaTheme.colors.textPrimary
                                            )
                                            if (generated.shortDescription.isNotBlank()) {
                                                Text(
                                                    text = generated.shortDescription,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (generated.detailedDescription.isNotBlank()) {
                                                Text(
                                                    text = generated.detailedDescription,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = VillageNovaTheme.colors.textPrimary
                                                )
                                            }
                                            if (generated.keyHighlights.isNotEmpty()) {
                                                Text(
                                                    text = generated.keyHighlights.joinToString("\n") { "• $it" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = VillageNovaTheme.colors.textSecondary
                                                )
                                            }
                                            if (generated.suggestedTags.isNotEmpty()) {
                                                Text(
                                                    text = "Suggested tags: ${generated.suggestedTags.joinToString(", ")}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VillageNovaTheme.colors.textSecondary
                                                )
                                            }
                                            if (generated.aiDisclaimer.isNotBlank()) {
                                                Text(
                                                    text = generated.aiDisclaimer,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VillageNovaTheme.colors.onAccentContainer
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = viewModel::applyGeneratedDescription,
                                                    modifier = Modifier.weight(1f),
                                                    shape = MaterialTheme.shapes.medium,
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                                ) {
                                                    Text("Apply & Edit", color = MaterialTheme.colorScheme.primary)
                                                }
                                                OutlinedButton(
                                                    onClick = viewModel::generateDescriptionWithAi,
                                                    enabled = !uiState.isGeneratingDescription,
                                                    modifier = Modifier.weight(1f),
                                                    shape = MaterialTheme.shapes.medium,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        VillageNovaTheme.colors.onAccentContainer.copy(alpha = 0.55f)
                                                    )
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = null,
                                                        tint = VillageNovaTheme.colors.onAccentContainer,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.size(4.dp))
                                                    Text("Regenerate", color = VillageNovaTheme.colors.onAccentContainer)
                                                }
                                            }
                                            TextButton(
                                                onClick = viewModel::dismissGeneratedDescription,
                                                modifier = Modifier.align(Alignment.End)
                                            ) {
                                                Text("Dismiss", color = VillageNovaTheme.colors.textSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CustomTextField(
                                value = uiState.priceInput,
                                onValueChange = viewModel::onPriceChange,
                                label = "Price in INR",
                                placeholder = "180",
                                leadingIcon = Icons.Rounded.CurrencyRupee,
                                errorText = uiState.priceError,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            CustomTextField(
                                value = uiState.quantityInput,
                                onValueChange = viewModel::onQuantityChange,
                                label = "Available Qty",
                                placeholder = "20",
                                leadingIcon = Icons.Rounded.Inventory2,
                                errorText = uiState.quantityError,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        SellerDropdownField(
                            label = "Unit",
                            selectedValue = uiState.unit,
                            options = SellerCatalogOptions.keralaUnits,
                            onOptionSelected = viewModel::onUnitChange,
                            errorText = uiState.unitError
                        )

                        CustomTextField(
                            value = uiState.location,
                            onValueChange = viewModel::onLocationChange,
                            label = "Seller Village / District",
                            placeholder = "e.g., Kalpetta, Wayanad",
                            leadingIcon = Icons.Rounded.LocationOn,
                            errorText = uiState.locationError,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                        )

                        Text(
                            text = "Quick-Select Kerala District",
                            style = MaterialTheme.typography.labelLarge,
                            color = VillageNovaTheme.colors.textPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SellerCatalogOptions.keralaDistricts, key = { it }) { district ->
                                val selected = uiState.location.contains(district, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val villagePart = uiState.location.substringBefore(",").trim()
                                        val updatedLocation = if (
                                            villagePart.isBlank() ||
                                            SellerCatalogOptions.keralaDistricts.any {
                                                it.equals(villagePart, ignoreCase = true)
                                            }
                                        ) {
                                            district
                                        } else {
                                            "$villagePart, $district"
                                        }
                                        viewModel.onLocationChange(updatedLocation)
                                    },
                                    label = { Text(district) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ForestGreen,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }
                        }
                    }
                }

                // Product Images Upload & Preview Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(VillageNovaTheme.dimens.spaceLarge),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Product Images",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = VillageNovaTheme.colors.textPrimary
                        )
                        Text(
                            text = "Select one or more local photos from your gallery, or add a sample preview.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VillageNovaTheme.colors.textSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Gallery", color = MaterialTheme.colorScheme.primary)
                            }

                            OutlinedButton(
                                onClick = viewModel::addSampleImageForCategory,
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(
                                    1.dp,
                                    VillageNovaTheme.colors.onAccentContainer.copy(alpha = 0.55f)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = VillageNovaTheme.colors.onAccentContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Sample", color = VillageNovaTheme.colors.onAccentContainer)
                            }
                        }

                        if (uiState.imagePaths.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                itemsIndexed(uiState.imagePaths, key = { index, path -> "${index}_$path" }) { _, path ->
                                    Box(modifier = Modifier.size(88.dp)) {
                                        SellerProductThumbnail(
                                            imagePath = path,
                                            productName = uiState.name,
                                            category = uiState.category,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(MaterialTheme.shapes.medium)
                                        )
                                        Surface(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(22.dp),
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                                        ) {
                                            IconButton(
                                                onClick = { viewModel.removeImage(path) },
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Remove image",
                                                    tint = PureWhite,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!uiState.imagesError.isNullOrBlank()) {
                            Text(
                                text = uiState.imagesError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        val localImagePath = uiState.imagePaths.firstOrNull {
                            !isRemoteOrHostedImageRef(it)
                        }
                        if (localImagePath != null) {
                            OutlinedButton(
                                onClick = { viewModel.analyzeImageWithAi(localImagePath) },
                                enabled = !uiState.isAssessingImage,
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                            ) {
                                if (uiState.isAssessingImage) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("Inspecting photo visually...", color = MaterialTheme.colorScheme.primary)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("Optional AI Photo Visual Check", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }

                        if (!uiState.aiImageError.isNullOrBlank()) {
                            Text(
                                text = uiState.aiImageError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        val assessment = uiState.imageAssessment
                        if (assessment != null) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = VillageNovaTheme.colors.softSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "AI VISUAL OBSERVATIONS",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        TextButton(onClick = viewModel::dismissImageAssessment) {
                                            Text("Close", color = VillageNovaTheme.colors.textSecondary)
                                        }
                                    }
                                    Text(
                                        text = assessment.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.textPrimary
                                    )
                                    if (assessment.visibleObservations.isNotEmpty()) {
                                        Text(
                                            text = "Visible observations:\n" +
                                                assessment.visibleObservations.joinToString("\n") { "• $it" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VillageNovaTheme.colors.textSecondary
                                        )
                                    }
                                    if (assessment.possibleConcerns.isNotEmpty()) {
                                        Text(
                                            text = "Possible visual concerns:\n" +
                                                assessment.possibleConcerns.joinToString("\n") { "• $it" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VillageNovaTheme.colors.onAccentContainer
                                        )
                                    }
                                    if (assessment.imageQualityFeedback.isNotEmpty()) {
                                        Text(
                                            text = "Image clarity & framing:\n" +
                                                assessment.imageQualityFeedback.joinToString("\n") { "• $it" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VillageNovaTheme.colors.textSecondary
                                        )
                                    }
                                    if (assessment.disclaimer.isNotBlank()) {
                                        Text(
                                            text = assessment.disclaimer,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VillageNovaTheme.colors.onAccentContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Barter Options Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(VillageNovaTheme.dimens.spaceLarge),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Available for Barter",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                                Text(
                                    text = "Allow rural community members to propose direct goods swaps.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                            }
                            Switch(
                                checked = uiState.barterAvailable,
                                onCheckedChange = viewModel::onBarterToggle,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PureWhite,
                                    checkedTrackColor = ForestGreen,
                                    uncheckedThumbColor = VillageNovaTheme.colors.textSecondary,
                                    uncheckedTrackColor = VillageNovaTheme.colors.softSurface
                                )
                            )
                        }

                        if (uiState.barterAvailable) {
                            Text(
                                text = "Preferred Exchange Categories",
                                style = MaterialTheme.typography.labelLarge,
                                color = VillageNovaTheme.colors.textPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(SellerCatalogOptions.keralaCategories, key = { it }) { cat ->
                                    val selected = cat in uiState.barterPreferredCategories
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.onTogglePreferredCategory(cat) },
                                        label = { Text(cat) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ForestGreen,
                                            selectedLabelColor = PureWhite
                                        )
                                    )
                                }
                            }

                            CustomTextField(
                                value = uiState.barterPreferredItems,
                                onValueChange = viewModel::onBarterPreferredItemsChange,
                                label = "Specific Products Interested In",
                                placeholder = "e.g., Matta rice, vegetables, Kerala spices",
                                singleLine = false
                            )

                            CustomTextField(
                                value = uiState.barterPreferences,
                                onValueChange = viewModel::onBarterPreferencesChange,
                                label = "Acceptable Exchange Details (Optional)",
                                placeholder = "e.g., Open to handmade crafts or equal value swaps",
                                singleLine = false
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Accept Partial Cash Adjustment",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = VillageNovaTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = "Allow traders to balance value differences with partial cash.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.textSecondary
                                    )
                                }
                                Switch(
                                    checked = uiState.barterPartialCashAllowed,
                                    onCheckedChange = viewModel::onPartialCashToggle,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = PureWhite,
                                        checkedTrackColor = ForestGreen,
                                        uncheckedThumbColor = VillageNovaTheme.colors.textSecondary,
                                        uncheckedTrackColor = VillageNovaTheme.colors.softSurface
                                    )
                                )
                            }
                        }
                    }
                }

                if (!uiState.generalError.isNullOrBlank()) {
                    AuthFeedbackBanner(
                        message = uiState.generalError.orEmpty(),
                        isError = true
                    )
                }

                // Form Actions
                if (isEditing) {
                    PrimaryButton(
                        text = "Save Changes",
                        isLoading = uiState.isSaving,
                        containerColor = ForestGreen,
                        contentColor = PureWhite,
                        onClick = { viewModel.saveProduct(uiState.currentStatus) }
                    )
                    if (uiState.currentStatus != ListingStatus.PUBLISHED) {
                        SecondaryButton(
                            text = "Save & Publish",
                            isLoading = uiState.isSaving,
                            onClick = { viewModel.saveProduct(ListingStatus.PUBLISHED) }
                        )
                    }
                } else {
                    PrimaryButton(
                        text = "Publish Listing",
                        isLoading = uiState.isSaving,
                        containerColor = ForestGreen,
                        contentColor = PureWhite,
                        onClick = { viewModel.saveProduct(ListingStatus.PUBLISHED) }
                    )
                    SecondaryButton(
                        text = "Save as Draft",
                        isLoading = uiState.isSaving,
                        onClick = { viewModel.saveProduct(ListingStatus.DRAFT) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SellerDropdownField(
    label: String,
    selectedValue: String,
    options: List<String>,
    onOptionSelected: (String) -> Unit,
    errorText: String? = null
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = selectedValue,
                onValueChange = {},
                readOnly = true,
                label = { Text(label) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                shape = MaterialTheme.shapes.medium,
                isError = !errorText.isNullOrBlank(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = VillageNovaTheme.colors.cardBorder
                ),
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onOptionSelected(option)
                            expanded = false
                        }
                    )
                }
            }
        }
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp)
            )
        }
    }
}
