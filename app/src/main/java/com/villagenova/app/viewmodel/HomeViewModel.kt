package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.local.CustomerActivityTracker
import com.villagenova.app.data.local.CustomerBrowsingSignals
import com.villagenova.app.data.model.AiRecommendationSection
import com.villagenova.app.data.model.Category
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.repository.AiRepository
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.CartRepository
import com.villagenova.app.data.repository.MarketplaceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the Customer Home marketplace discovery experience.
 */
data class HomeUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: String? = null,
    val communityPicks: List<Product> = emptyList(),
    val nearbyProducts: List<Product> = emptyList(),
    val nadanProducts: List<Product> = emptyList(),
    val fromYourDistrict: List<Product> = emptyList(),
    val tasteOfKerala: List<Product> = emptyList(),
    val handmadeInKerala: List<Product> = emptyList(),
    val exchangeCorner: List<Product> = emptyList(),
    val recommendationSections: List<AiRecommendationSection> = emptyList(),
    val isLoadingRecommendations: Boolean = false,
    val recommendationsError: String? = null,
    val currentLocation: String = "Sundarpur Cluster",
    val feedbackMessage: String? = null
)

/**
 * Coordinates category filtering, community picks, nearby products, AI recommendations,
 * and quick cart actions on Home.
 */
class HomeViewModel(
    private val marketplaceRepository: MarketplaceRepository,
    private val cartRepository: CartRepository,
    private val aiRepository: AiRepository? = null,
    private val customerActivityTracker: CustomerActivityTracker? = null,
    private val authRepository: AuthRepository? = null
) : ViewModel() {

    private val initialLocation = if (marketplaceRepository.isRemoteBacked) {
        authRepository?.currentUser?.value?.district?.takeIf { it.isNotBlank() } ?: "Kerala"
    } else {
        "Sundarpur Cluster"
    }

    private val _uiState = MutableStateFlow(
        HomeUiState(
            isLoading = marketplaceRepository.isRemoteBacked,
            categories = marketplaceRepository.getCategories(),
            currentLocation = initialLocation,
            communityPicks = if (marketplaceRepository.isRemoteBacked) {
                emptyList()
            } else {
                marketplaceRepository.getCommunityPicks()
            },
            nearbyProducts = if (marketplaceRepository.isRemoteBacked) {
                emptyList()
            } else {
                marketplaceRepository.getNearbyProducts()
            }
        )
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        if (marketplaceRepository.isRemoteBacked) {
            refreshCatalog()
        }
        if (aiRepository != null) {
            refreshRecommendations()
        }
    }

    fun refreshRecommendations() {
        val repo = aiRepository ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRecommendations = true, recommendationsError = null) }
            val signals = customerActivityTracker?.getSignals() ?: CustomerBrowsingSignals()
            repo.getRecommendations(
                location = _uiState.value.currentLocation,
                signals = signals
            ).fold(
                onSuccess = { result ->
                    _uiState.update {
                        it.copy(
                            isLoadingRecommendations = false,
                            recommendationSections = result.sections,
                            recommendationsError = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingRecommendations = false,
                            recommendationsError = err.message
                        )
                    }
                }
            )
        }
    }

    fun refreshCatalog() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = marketplaceRepository.fetchPublishedProducts()
            result.fold(
                onSuccess = {
                    val selectedCat = _uiState.value.selectedCategoryId
                    val sections = buildKeralaSections(selectedCat)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = null,
                            communityPicks = marketplaceRepository.getCommunityPicks(selectedCat),
                            nearbyProducts = marketplaceRepository.getNearbyProducts(selectedCat),
                            nadanProducts = sections.nadan,
                            fromYourDistrict = sections.fromDistrict,
                            tasteOfKerala = sections.tasteOfKerala,
                            handmadeInKerala = sections.handmadeInKerala,
                            exchangeCorner = sections.exchangeCorner
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to connect to marketplace API."
                        )
                    }
                }
            )
        }
    }

    fun loadOfflineSampleCatalog() {
        marketplaceRepository.loadDevelopmentSampleFallback()
        val selectedCat = _uiState.value.selectedCategoryId
        val sections = buildKeralaSections(selectedCat)
        _uiState.update {
            it.copy(
                isLoading = false,
                errorMessage = null,
                communityPicks = marketplaceRepository.getCommunityPicks(selectedCat),
                nearbyProducts = marketplaceRepository.getNearbyProducts(selectedCat),
                nadanProducts = sections.nadan,
                fromYourDistrict = sections.fromDistrict,
                tasteOfKerala = sections.tasteOfKerala,
                handmadeInKerala = sections.handmadeInKerala,
                exchangeCorner = sections.exchangeCorner,
                feedbackMessage = "Showing offline Kerala demonstration catalog for preview."
            )
        }
    }

    fun selectCategory(categoryId: String?) {
        val nextCategory = if (_uiState.value.selectedCategoryId == categoryId) null else categoryId
        val filteredCommunity = marketplaceRepository.getCommunityPicks(nextCategory)
        val filteredNearby = marketplaceRepository.getNearbyProducts(nextCategory)
        val sections = buildKeralaSections(nextCategory)
        _uiState.update {
            it.copy(
                selectedCategoryId = nextCategory,
                communityPicks = filteredCommunity,
                nearbyProducts = filteredNearby,
                nadanProducts = sections.nadan,
                fromYourDistrict = sections.fromDistrict,
                tasteOfKerala = sections.tasteOfKerala,
                handmadeInKerala = sections.handmadeInKerala,
                exchangeCorner = sections.exchangeCorner
            )
        }
    }

    private data class KeralaSections(
        val nadan: List<Product> = emptyList(),
        val fromDistrict: List<Product> = emptyList(),
        val tasteOfKerala: List<Product> = emptyList(),
        val handmadeInKerala: List<Product> = emptyList(),
        val exchangeCorner: List<Product> = emptyList()
    )

    private fun buildKeralaSections(selectedCat: String?): KeralaSections {
        val all = marketplaceRepository.getFeaturedProducts().filter {
            selectedCat == null || it.categoryId == selectedCat
        }
        if (all.isEmpty()) return KeralaSections()
        val userDistrict = authRepository?.currentUser?.value?.district
            ?.takeIf { it.isNotBlank() }
            ?: _uiState.value.currentLocation
        val tasteCats = setOf(
            "Spices and Masala",
            "Coconut Products",
            "Banana Products",
            "Traditional Snacks",
            "Dairy and Homemade Products"
        )
        val handmadeCats = setOf("Handicrafts", "Handloom and Textiles")
        return KeralaSections(
            nadan = all.take(8),
            fromDistrict = all.filter {
                it.sellerDistrict.equals(userDistrict, ignoreCase = true) ||
                    it.sellerLocation.equals(userDistrict, ignoreCase = true)
            }.take(8),
            tasteOfKerala = all.filter { it.category in tasteCats }.take(8),
            handmadeInKerala = all.filter { it.category in handmadeCats }.take(8),
            exchangeCorner = all.filter { it.barterAvailable }.take(8)
        )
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

    fun onNotificationsClicked() {
        _uiState.update {
            it.copy(feedbackMessage = "No new harvest or order alerts right now.")
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
