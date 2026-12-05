package com.villagenova.app.ui.screens.home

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.ui.components.CategoryCard
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.ProductCard
import com.villagenova.app.ui.components.SecondaryButton
import com.villagenova.app.ui.components.SectionHeader
import com.villagenova.app.ui.components.VillageNovaLogo
import com.villagenova.app.ui.components.VoiceInputButton
import com.villagenova.app.ui.theme.DarkForestBackground
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkGreenText
import com.villagenova.app.ui.theme.DarkOutline
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.MintGreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Constants
import com.villagenova.app.utils.LocalAppStrings
import com.villagenova.app.utils.LocalVoiceInputEnabled
import com.villagenova.app.viewmodel.HomeViewModel

/**
 * Customer Home Screen showcasing location header, Mint Green welcome banner,
 * scrollable categories, horizontal Community Picks, and Nearby Products.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSearch: () -> Unit,
    onOpenBarter: () -> Unit,
    onProductClick: (String) -> Unit,
    onOpenSellerDashboard: () -> Unit,
    onOpenNotifications: () -> Unit = viewModel::onNotificationsClicked,
    onOpenAiAssistant: () -> Unit = {},
    onVoiceSearch: (String) -> Unit = {},
    showSellerShortcut: Boolean = false,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceInputEnabled = LocalVoiceInputEnabled.current
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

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
            HomeTopBar(
                location = uiState.currentLocation,
                onOpenSearch = onOpenSearch,
                onNotificationsClick = onOpenNotifications,
                onOpenSellerDashboard = onOpenSellerDashboard,
                onVoiceSearch = onVoiceSearch,
                voiceInputEnabled = voiceInputEnabled,
                showSellerShortcut = showSellerShortcut
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(VillageNovaTheme.dimens.screenHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                MintPromotionalBanner(
                    onBrowseGoods = onOpenSearch,
                    onOpenBarter = onOpenBarter
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                VillageNovaAiEntryCard(onClick = onOpenAiAssistant)
            }

            if (uiState.recommendationSections.isNotEmpty()) {
                uiState.recommendationSections.forEach { section ->
                    item(key = "rec_hdr_${section.key}", span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader(
                            title = section.title,
                            subtitle = section.subtitle,
                            actionLabel = "Refresh",
                            onActionClick = viewModel::refreshRecommendations
                        )
                    }
                    item(key = "rec_row_${section.key}", span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(section.products, key = { "${section.key}_${it.id}" }) { product ->
                                ProductCard(
                                    product = product,
                                    onClick = { onProductClick(product.id) },
                                    onAddToCart = { viewModel.addToCart(product) },
                                    modifier = Modifier.width(204.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionHeader(
                    title = strings.villageCategories,
                    subtitle = "Kerala farm produce, spices, snacks, and handloom.",
                    actionLabel = if (uiState.selectedCategoryId != null) "Clear" else null,
                    onActionClick = { viewModel.selectCategory(null) }
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.categories, key = { it.id }) { category ->
                        val translatedCategory = category.copy(
                            name = strings.translateCategory(category.name)
                        )
                        CategoryCard(
                            category = translatedCategory,
                            isSelected = uiState.selectedCategoryId == category.id,
                            onClick = { viewModel.selectCategory(category.id) }
                        )
                    }
                }
            }

            if (uiState.nadanProducts.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(
                        title = "Nadan Products",
                        subtitle = "Fresh harvests and rural kitchen staples.",
                        actionLabel = strings.viewAll,
                        onActionClick = onOpenSearch
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.nadanProducts, key = { "nadan_${it.id}" }) { product ->
                            ProductCard(
                                product = product,
                                onClick = { onProductClick(product.id) },
                                onAddToCart = { viewModel.addToCart(product) },
                                modifier = Modifier.width(204.dp)
                            )
                        }
                    }
                }
            }

            if (uiState.fromYourDistrict.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(
                        title = "From Your District",
                        subtitle = "Local sellers across ${uiState.currentLocation}.",
                        actionLabel = strings.viewAll,
                        onActionClick = onOpenSearch
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.fromYourDistrict, key = { "dist_${it.id}" }) { product ->
                            ProductCard(
                                product = product,
                                onClick = { onProductClick(product.id) },
                                onAddToCart = { viewModel.addToCart(product) },
                                modifier = Modifier.width(204.dp)
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionHeader(
                    title = "Kerala Farmers' Picks",
                    subtitle = "Directly from local village producers.",
                    actionLabel = strings.viewAll,
                    onActionClick = onOpenSearch
                )
            }

            if (uiState.isLoading && uiState.communityPicks.isEmpty() && uiState.nearbyProducts.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LoadingIndicator(message = "Fetching live marketplace products...")
                }
            } else if (!uiState.errorMessage.isNullOrBlank() &&
                uiState.communityPicks.isEmpty() &&
                uiState.nearbyProducts.isEmpty()
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EmptyState(
                            title = "Marketplace unavailable",
                            description = uiState.errorMessage.orEmpty(),
                            actionLabel = "Retry",
                            onActionClick = viewModel::refreshCatalog
                        )
                        SecondaryButton(
                            text = "Load Offline Sample Catalog",
                            onClick = viewModel::loadOfflineSampleCatalog,
                            fullWidth = false
                        )
                    }
                }
            } else {
                if (uiState.communityPicks.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            title = "No community picks in this category",
                            description = "Clear the active category filter to explore featured village harvests.",
                            actionLabel = if (uiState.selectedCategoryId != null) "Show All" else null,
                            onActionClick = { viewModel.selectCategory(null) }
                        )
                    }
                } else {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.communityPicks, key = { it.id }) { product ->
                                ProductCard(
                                    product = product,
                                    onClick = { onProductClick(product.id) },
                                    onAddToCart = { viewModel.addToCart(product) },
                                    modifier = Modifier.width(204.dp)
                                )
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(
                        title = "Popular Near You",
                        subtitle = "From rural sellers near ${uiState.currentLocation}",
                        actionLabel = "Search",
                        onActionClick = onOpenSearch
                    )
                }

                if (uiState.nearbyProducts.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            title = "No nearby listings in this category",
                            description = "Try clearing the category filter to browse all local sellers.",
                            actionLabel = if (uiState.selectedCategoryId != null) "Show All Products" else null,
                            onActionClick = { viewModel.selectCategory(null) }
                        )
                    }
                } else {
                    items(uiState.nearbyProducts, key = { "nearby_${it.id}" }) { product ->
                        ProductCard(
                            product = product,
                            showDistance = true,
                            onClick = { onProductClick(product.id) },
                            onAddToCart = { viewModel.addToCart(product) }
                        )
                    }
                }

                if (uiState.tasteOfKerala.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader(
                            title = "Taste of Kerala",
                            subtitle = "Spices, coconut oils, snacks, and homemade pickles.",
                            actionLabel = strings.viewAll,
                            onActionClick = onOpenSearch
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uiState.tasteOfKerala, key = { "taste_${it.id}" }) { product ->
                                ProductCard(
                                    product = product,
                                    onClick = { onProductClick(product.id) },
                                    onAddToCart = { viewModel.addToCart(product) },
                                    modifier = Modifier.width(204.dp)
                                )
                            }
                        }
                    }
                }

                if (uiState.handmadeInKerala.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader(
                            title = "Handmade in Kerala",
                            subtitle = "Kasavu handloom, coir mats, and bamboo crafts.",
                            actionLabel = strings.viewAll,
                            onActionClick = onOpenSearch
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uiState.handmadeInKerala, key = { "craft_${it.id}" }) { product ->
                                ProductCard(
                                    product = product,
                                    onClick = { onProductClick(product.id) },
                                    onAddToCart = { viewModel.addToCart(product) },
                                    modifier = Modifier.width(204.dp)
                                )
                            }
                        }
                    }
                }

                if (uiState.exchangeCorner.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader(
                            title = "Exchange Corner",
                            subtitle = "Swap coconuts, matta rice, honey, spices, and crafts.",
                            actionLabel = strings.navBarter,
                            onActionClick = onOpenBarter
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uiState.exchangeCorner, key = { "barter_${it.id}" }) { product ->
                                ProductCard(
                                    product = product,
                                    onClick = { onProductClick(product.id) },
                                    onAddToCart = { viewModel.addToCart(product) },
                                    modifier = Modifier.width(204.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    location: String,
    onOpenSearch: () -> Unit,
    onNotificationsClick: () -> Unit,
    onOpenSellerDashboard: () -> Unit,
    onVoiceSearch: (String) -> Unit,
    voiceInputEnabled: Boolean,
    showSellerShortcut: Boolean
) {
    Column {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = VillageNovaTheme.colors.textPrimary,
                actionIconContentColor = VillageNovaTheme.colors.mintAccent
            ),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VillageNovaLogo(size = 36.dp)
                    Column {
                        Text(
                            text = Constants.APP_NAME,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = VillageNovaTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = VillageNovaTheme.colors.mintAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = location,
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            actions = {
                VoiceInputButton(
                    onRecognized = onVoiceSearch,
                        enabled = voiceInputEnabled,
                    modifier = Modifier.padding(end = 2.dp)
                )
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search marketplace"
                    )
                }
                IconButton(onClick = onNotificationsClick) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = "Notifications"
                    )
                }
                if (showSellerShortcut) {
                    IconButton(onClick = onOpenSellerDashboard) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = "Seller Dashboard"
                        )
                    }
                }
            }
        )
        HorizontalDivider(
            thickness = 0.5.dp,
            color = DarkOutline.copy(alpha = 0.65f)
        )
    }
}

@Composable
private fun VillageNovaAiEntryCard(
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = DarkForestSurface),
        border = BorderStroke(1.dp, MintGreen.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = ForestGreen,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MintGreen,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "VillageNova Assistant",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkTextPrimary
                )
                Text(
                    text = "Ask AI to find produce, compare prices or discover barter goods",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AssistChip(
                onClick = onClick,
                label = {
                    Text(
                        text = "Ask AI",
                        color = DarkForestBackground,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = AssistChipDefaults.assistChipColors(containerColor = MintGreen),
                border = null
            )
        }
    }
}

@Composable
private fun MintPromotionalBanner(
    onBrowseGoods: () -> Unit,
    onOpenBarter: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MintGreen),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(VillageNovaTheme.dimens.spaceLarge)
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = ForestGreen
            ) {
                Text(
                    text = "RURAL MARKETPLACE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = VillageNovaTheme.colors.accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "From Kerala's Villages to Your Doorstep",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = DarkForestBackground
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Discover authentic products from local farmers, artisans and rural entrepreneurs.",
                style = MaterialTheme.typography.bodyMedium,
                color = DarkGreenText
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBrowseGoods,
                    shape = MaterialTheme.shapes.medium,
                    color = ForestGreen,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = DarkTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Browse Goods",
                            style = MaterialTheme.typography.labelLarge,
                            color = DarkTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onOpenBarter,
                    shape = MaterialTheme.shapes.medium,
                    color = DarkForestBackground.copy(alpha = 0.10f),
                    border = BorderStroke(1.25.dp, ForestGreen),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = DarkForestBackground,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Barter Hub",
                            style = MaterialTheme.typography.labelLarge,
                            color = DarkForestBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
