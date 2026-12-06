package com.villagenova.app.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.repository.ProductSortOption
import com.villagenova.app.ui.components.CustomTextField
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.ProductCard
import com.villagenova.app.ui.components.SectionHeader
import com.villagenova.app.ui.components.VoiceInputButton
import com.villagenova.app.utils.LocalAppStrings
import com.villagenova.app.utils.LocalVoiceInputEnabled
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.UiState
import com.villagenova.app.viewmodel.SearchViewModel

private val PriceCaps = listOf(200.0 to "Under ₹200", 350.0 to "Under ₹350", 600.0 to "Under ₹600")

/**
 * Dedicated Product Search screen with suggestions, category/price/location filters, and sorting.
 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onProductClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = LocalAppStrings.current
    val voiceInputEnabled = LocalVoiceInputEnabled.current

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
                title = "Search Marketplace",
                subtitle = "Filter by Kerala category, district, price & barter"
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = VillageNovaTheme.dimens.screenHorizontalPadding)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            CustomTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChange,
                label = strings.searchTitle,
                placeholder = strings.searchPlaceholder,
                leadingIcon = Icons.Rounded.Search,
                trailingContent = {
                    Row {
                        if (uiState.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                        VoiceInputButton(
                            onRecognized = viewModel::onQueryChange,
                            enabled = voiceInputEnabled,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
            )

            // Search suggestions row
            if (uiState.suggestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.suggestions, key = { it }) { suggestion ->
                        SuggestionChip(
                            onClick = { viewModel.onSuggestionSelected(suggestion) },
                            label = {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = VillageNovaTheme.colors.secondaryCard,
                                labelColor = VillageNovaTheme.colors.mintAccent
                            )
                        )
                    }
                }
            }

            // Category filters
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.categories, key = { it.id }) { category ->
                    val selected = uiState.selectedCategoryId == category.id
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.onCategorySelected(category.id) },
                        label = { Text(text = strings.translateCategory(category.name)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            // Price, District/Location, Availability, Barter & Sort row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "filter_in_stock") {
                    FilterChip(
                        selected = uiState.inStockOnly,
                        onClick = viewModel::onInStockOnlyToggled,
                        label = { Text(text = "In Stock") }
                    )
                }
                item(key = "filter_barter") {
                    FilterChip(
                        selected = uiState.barterOnly,
                        onClick = viewModel::onBarterOnlyToggled,
                        label = { Text(text = "Barter Available") }
                    )
                }
                items(PriceCaps, key = { it.second }) { (cap, label) ->
                    FilterChip(
                        selected = uiState.maxPriceFilter == cap,
                        onClick = { viewModel.onMaxPriceSelected(cap) },
                        label = { Text(text = label) }
                    )
                }
                items(uiState.availableLocations, key = { it }) { location ->
                    FilterChip(
                        selected = uiState.selectedLocation == location,
                        onClick = { viewModel.onLocationSelected(location) },
                        label = { Text(text = location) }
                    )
                }
                items(ProductSortOption.entries, key = { it.name }) { sort ->
                    FilterChip(
                        selected = uiState.sortOption == sort,
                        onClick = { viewModel.onSortSelected(sort) },
                        label = { Text(text = sort.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VillageNovaTheme.colors.accentContainer,
                            selectedLabelColor = VillageNovaTheme.colors.onAccentContainer
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (val results = uiState.resultsState) {
                is UiState.Loading -> LoadingIndicator()
                is UiState.Empty -> EmptyState(
                    title = "No matching goods",
                    description = results.message,
                    icon = Icons.Rounded.SearchOff,
                    actionLabel = "Reset Filters",
                    onActionClick = viewModel::clearFilters
                )
                is UiState.Error -> EmptyState(
                    title = "Unable to search",
                    description = results.message,
                    actionLabel = "Retry",
                    onActionClick = viewModel::clearFilters
                )
                is UiState.Success -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 160.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            SectionHeader(
                                title = "Results (${results.data.size})",
                                subtitle = "Sorted by ${uiState.sortOption.label}",
                                actionLabel = if (uiState.hasActiveFilters) "Reset" else null,
                                onActionClick = viewModel::clearFilters
                            )
                        }
                        items(results.data, key = { it.id }) { product ->
                            ProductCard(
                                product = product,
                                showDistance = true,
                                onClick = { onProductClick(product.id) },
                                onAddToCart = { viewModel.addToCart(product) }
                            )
                        }
                    }
                }
            }
        }
    }
}
