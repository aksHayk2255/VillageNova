package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.local.CustomerActivityTracker
import com.villagenova.app.data.model.Category
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.repository.CartRepository
import com.villagenova.app.data.repository.MarketplaceRepository
import com.villagenova.app.data.repository.ProductSortOption
import com.villagenova.app.utils.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for Product Search including suggestions, multi-dimensional filters, and sorting.
 */
data class SearchUiState(
    val query: String = "",
    val suggestions: List<String> = emptyList(),
    val categories: List<Category> = emptyList(),
    val availableLocations: List<String> = emptyList(),
    val selectedCategoryId: String? = null,
    val maxPriceFilter: Double? = null,
    val selectedLocation: String? = null,
    val barterOnly: Boolean = false,
    val inStockOnly: Boolean = false,
    val sortOption: ProductSortOption = ProductSortOption.POPULARITY,
    val resultsState: UiState<List<Product>> = UiState.Loading,
    val feedbackMessage: String? = null
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() ||
            selectedCategoryId != null ||
            maxPriceFilter != null ||
            selectedLocation != null ||
            barterOnly ||
            inStockOnly ||
            sortOption != ProductSortOption.POPULARITY
}

/**
 * Manages product search queries, suggestions, category/price/location filters, and sorting.
 */
class SearchViewModel(
    private val marketplaceRepository: MarketplaceRepository,
    private val cartRepository: CartRepository,
    private val customerActivityTracker: CustomerActivityTracker? = null
) : ViewModel() {

    private var searchJob: Job? = null

    private val _uiState = MutableStateFlow(
        SearchUiState(
            suggestions = marketplaceRepository.getSearchSuggestions(),
            categories = marketplaceRepository.getCategories(),
            availableLocations = marketplaceRepository.getAvailableLocations(),
            resultsState = if (marketplaceRepository.isRemoteBacked) {
                UiState.Loading
            } else {
                UiState.Success(
                    marketplaceRepository.searchProducts(
                        query = "",
                        sortBy = ProductSortOption.POPULARITY
                    )
                )
            }
        )
    )
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        if (marketplaceRepository.isRemoteBacked) {
            refreshResults()
        }
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        refreshResults(debounceMs = 250L)
    }

    fun onSuggestionSelected(suggestion: String) {
        customerActivityTracker?.recordSearchQuery(suggestion)
        _uiState.update { it.copy(query = suggestion) }
        refreshResults()
    }

    fun onCategorySelected(categoryId: String?) {
        val next = if (_uiState.value.selectedCategoryId == categoryId) null else categoryId
        _uiState.update { it.copy(selectedCategoryId = next) }
        refreshResults()
    }

    fun onMaxPriceSelected(maxPrice: Double?) {
        val next = if (_uiState.value.maxPriceFilter == maxPrice) null else maxPrice
        _uiState.update { it.copy(maxPriceFilter = next) }
        refreshResults()
    }

    fun onLocationSelected(location: String?) {
        val next = if (_uiState.value.selectedLocation == location) null else location
        _uiState.update { it.copy(selectedLocation = next) }
        refreshResults()
    }

    fun onBarterOnlyToggled() {
        _uiState.update { it.copy(barterOnly = !it.barterOnly) }
        refreshResults()
    }

    fun onInStockOnlyToggled() {
        _uiState.update { it.copy(inStockOnly = !it.inStockOnly) }
        refreshResults()
    }

    fun onSortSelected(sortOption: ProductSortOption) {
        _uiState.update { it.copy(sortOption = sortOption) }
        refreshResults()
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                query = "",
                selectedCategoryId = null,
                maxPriceFilter = null,
                selectedLocation = null,
                barterOnly = false,
                inStockOnly = false,
                sortOption = ProductSortOption.POPULARITY
            )
        }
        refreshResults()
    }

    fun addToCart(product: Product) {
        cartRepository.addProduct(product).fold(
            onSuccess = {
                _uiState.update { it.copy(feedbackMessage = "Added ${product.name} to cart") }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(feedbackMessage = err.message ?: "Unable to add item to cart")
                }
            }
        )
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun refreshResults(debounceMs: Long = 0L) {
        val state = _uiState.value
        if (!marketplaceRepository.isRemoteBacked) {
            if (state.query.trim().length >= 3) {
                customerActivityTracker?.recordSearchQuery(state.query)
            }
            val rawResults = marketplaceRepository.searchProducts(
                query = state.query,
                categoryId = state.selectedCategoryId,
                maxPrice = state.maxPriceFilter,
                location = state.selectedLocation,
                sortBy = state.sortOption
            )
            val results = rawResults.filter { product ->
                (!state.inStockOnly || product.inStock) &&
                    (!state.barterOnly || product.barterAvailable)
            }
            _uiState.update {
                it.copy(
                    resultsState = if (results.isEmpty()) {
                        UiState.Empty("No village goods matched your search or filters.")
                    } else {
                        UiState.Success(results)
                    }
                )
            }
            return
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                kotlinx.coroutines.delay(debounceMs)
            }
            val latestState = _uiState.value
            if (latestState.query.trim().length >= 3) {
                customerActivityTracker?.recordSearchQuery(latestState.query)
            }
            _uiState.update { it.copy(resultsState = UiState.Loading) }
            val result = marketplaceRepository.fetchPublishedProducts(
                query = latestState.query,
                categoryId = latestState.selectedCategoryId,
                maxPrice = latestState.maxPriceFilter,
                location = latestState.selectedLocation,
                barterAvailable = if (latestState.barterOnly) true else null,
                availableOnly = if (latestState.inStockOnly) true else null,
                sortBy = latestState.sortOption
            )
            result.fold(
                onSuccess = { items ->
                    _uiState.update {
                        it.copy(
                            availableLocations = marketplaceRepository.getAvailableLocations(),
                            resultsState = if (items.isEmpty()) {
                                UiState.Empty("No village goods matched your search or filters.")
                            } else {
                                UiState.Success(items)
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            resultsState = UiState.Error(
                                err.message ?: "Unable to search marketplace."
                            )
                        )
                    }
                }
            )
        }
    }
}
