package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.model.AiImageAssessment
import com.villagenova.app.data.model.GeneratedProductDescription
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.model.SellerAnalytics
import com.villagenova.app.data.model.StockStatus
import com.villagenova.app.data.model.computeStockStatus
import com.villagenova.app.data.repository.AiRepository
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.AnalyticsRepository
import com.villagenova.app.data.repository.OrderRepository
import com.villagenova.app.data.repository.SellerRepository
import com.villagenova.app.utils.ProductValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the Seller Dashboard screen.
 */
data class SellerDashboardUiState(
    val isLoading: Boolean = true,
    val sellerName: String = "",
    val sellerLocation: String = "",
    val products: List<Product> = emptyList(),
    val monthlySales: Double = 0.0,
    val pendingOrders: Int = 0,
    val activeListingsCount: Int = 0,
    val barterLeadsCount: Int = 0,
    val lowStockCount: Int = 0,
    val feedbackMessage: String? = null
)

data class SellerInsightsUiState(
    val isLoading: Boolean = false,
    val analytics: SellerAnalytics? = null,
    val recommendations: List<String> = emptyList(),
    val errorMessage: String? = null,
    val aiErrorMessage: String? = null
)

/**
 * Manages Seller Dashboard metrics, listings overview, availability toggles, and deletion.
 */
class SellerViewModel(
    private val sellerRepository: SellerRepository,
    private val authRepository: AuthRepository,
    private val analyticsRepository: AnalyticsRepository? = null
) : ViewModel() {

    private val _isLoading = MutableStateFlow(true)
    private val _feedbackMessage = MutableStateFlow<String?>(null)
    private val _insights = MutableStateFlow(SellerInsightsUiState())
    val insights: StateFlow<SellerInsightsUiState> = _insights.asStateFlow()

    val uiState: StateFlow<SellerDashboardUiState> = combine(
        sellerRepository.products,
        sellerRepository.orders,
        sellerRepository.lowStockThreshold,
        _isLoading,
        _feedbackMessage
    ) { products, orders, threshold, loading, feedback ->
        val user = authRepository.currentUser.value
        val activeCount = products.count { it.listingStatus == ListingStatus.PUBLISHED }
        val barterCount = products.count { it.barterAvailable }
        val lowStock = products.count { computeStockStatus(it.stock, threshold) != StockStatus.IN_STOCK }
        val pendingCount = orders.count { it.orderStatus == OrderStatus.PENDING }
        val deliveredSales = orders
            .filter { it.orderStatus != OrderStatus.CANCELLED }
            .sumOf { it.totalAmount }

        SellerDashboardUiState(
            isLoading = loading,
            sellerName = user?.fullName.orEmpty(),
            sellerLocation = user?.village.orEmpty(),
            products = products,
            monthlySales = if (deliveredSales > 0.0) deliveredSales else 14850.0,
            pendingOrders = pendingCount,
            activeListingsCount = activeCount,
            barterLeadsCount = barterCount,
            lowStockCount = lowStock,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SellerDashboardUiState()
    )

    private var skipNextComposeRefresh = true

    init {
        refreshWorkspace()
    }

    fun onScreenEntered() {
        if (skipNextComposeRefresh) {
            skipNextComposeRefresh = false
            return
        }
        refreshWorkspace()
    }

    fun refreshWorkspace() {
        val user = authRepository.currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            sellerRepository.loadSellerWorkspace(
                sellerId = user.id,
                sellerName = user.fullName,
                sellerLocation = user.village
            )
            _isLoading.value = false
        }
        loadInsights()
    }

    fun loadInsights() {
        val repository = analyticsRepository ?: return
        viewModelScope.launch {
            _insights.update { it.copy(isLoading = true, errorMessage = null, aiErrorMessage = null) }
            repository.getSellerOverview().fold(
                onSuccess = { data ->
                    _insights.update { it.copy(isLoading = false, analytics = data) }
                },
                onFailure = { error ->
                    _insights.update {
                        it.copy(isLoading = false, errorMessage = error.message ?: "Unable to load sales history.")
                    }
                    return@launch
                }
            )
            repository.getSellerAiRecommendations().fold(
                onSuccess = { recommendations ->
                    _insights.update { it.copy(recommendations = recommendations, aiErrorMessage = null) }
                },
                onFailure = { error ->
                    _insights.update {
                        it.copy(aiErrorMessage = error.message ?: "AI recommendations are unavailable.")
                    }
                }
            )
        }
    }

    fun toggleAvailability(productId: String) {
        val sellerId = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch {
            sellerRepository.toggleAvailability(productId, sellerId).fold(
                onSuccess = { updated ->
                    _feedbackMessage.value =
                        "${updated.name} marked as ${updated.listingStatus.label}"
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.message ?: "Unable to update listing status."
                }
            )
        }
    }

    fun deleteProduct(productId: String) {
        val sellerId = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch {
            sellerRepository.deleteProduct(productId, sellerId).fold(
                onSuccess = {
                    _feedbackMessage.value = "Listing deleted."
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.message ?: "Unable to delete listing."
                }
            )
        }
    }

    fun onNotificationsClicked() {
        _feedbackMessage.value = "Check Inventory & Orders for low-stock and pending alerts."
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}

/**
 * UI state for Add New Product and Edit Product screens.
 */
data class SellerProductFormUiState(
    val editingProductId: String? = null,
    val name: String = "",
    val category: String = SellerCatalogOptions.categories.first(),
    val description: String = "",
    val priceInput: String = "",
    val quantityInput: String = "",
    val unit: String = SellerCatalogOptions.units.first(),
    val imagePaths: List<String> = emptyList(),
    val location: String = "",
    val barterAvailable: Boolean = false,
    val barterPreferences: String = "",
    val barterPreferredCategories: List<String> = emptyList(),
    val barterPreferredItems: String = "",
    val barterPartialCashAllowed: Boolean = true,
    val currentStatus: ListingStatus = ListingStatus.DRAFT,
    val nameError: String? = null,
    val categoryError: String? = null,
    val descriptionError: String? = null,
    val priceError: String? = null,
    val quantityError: String? = null,
    val unitError: String? = null,
    val locationError: String? = null,
    val imagesError: String? = null,
    val generalError: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saveCompleted: Boolean = false,
    val aiMaterialsOrIngredients: String = "",
    val aiSpecialCharacteristics: String = "",
    val isGeneratingDescription: Boolean = false,
    val aiDescriptionError: String? = null,
    val generatedDescription: GeneratedProductDescription? = null,
    val isAssessingImage: Boolean = false,
    val aiImageError: String? = null,
    val imageAssessment: AiImageAssessment? = null,
    val assessedImagePath: String? = null
)

/**
 * Manages validation and persistence for creating or editing a seller product listing.
 */
class SellerProductFormViewModel(
    private val sellerRepository: SellerRepository,
    private val authRepository: AuthRepository,
    private val aiRepository: AiRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(SellerProductFormUiState())
    val uiState: StateFlow<SellerProductFormUiState> = _uiState.asStateFlow()

    fun initialize(productId: String?) {
        val user = authRepository.currentUser.value
        if (productId == null) {
            _uiState.value = SellerProductFormUiState(
                location = user?.village.orEmpty()
            )
            return
        }

        val sellerId = user?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, generalError = null) }
            val existing = sellerRepository.getProductForSeller(productId, sellerId)
            if (existing == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        generalError = "Listing not found or access denied."
                    )
                }
            } else {
                _uiState.value = SellerProductFormUiState(
                    editingProductId = existing.id,
                    name = existing.name,
                    category = existing.category,
                    description = existing.description,
                    priceInput = if (existing.price % 1.0 == 0.0) {
                        existing.price.toInt().toString()
                    } else {
                        existing.price.toString()
                    },
                    quantityInput = existing.stock.toString(),
                    unit = existing.unit,
                    imagePaths = existing.imagePaths,
                    location = existing.sellerLocation,
                    barterAvailable = existing.barterAvailable,
                    barterPreferences = existing.barterPreference.orEmpty(),
                    barterPreferredCategories = existing.barterPreferredCategories,
                    barterPreferredItems = existing.barterPreferredItems.orEmpty(),
                    barterPartialCashAllowed = existing.barterPartialCashAllowed,
                    currentStatus = existing.listingStatus,
                    isLoading = false
                )
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, nameError = null) }
    fun onCategoryChange(value: String) = _uiState.update { it.copy(category = value, categoryError = null) }
    fun onDescriptionChange(value: String) = _uiState.update { it.copy(description = value, descriptionError = null) }
    fun onPriceChange(value: String) = _uiState.update { it.copy(priceInput = value, priceError = null) }
    fun onQuantityChange(value: String) = _uiState.update { it.copy(quantityInput = value, quantityError = null) }
    fun onUnitChange(value: String) = _uiState.update { it.copy(unit = value, unitError = null) }
    fun onLocationChange(value: String) = _uiState.update { it.copy(location = value, locationError = null) }
    fun onBarterToggle(enabled: Boolean) = _uiState.update { it.copy(barterAvailable = enabled) }
    fun onBarterPreferencesChange(value: String) = _uiState.update { it.copy(barterPreferences = value) }
    fun onTogglePreferredCategory(category: String) {
        _uiState.update { state ->
            val updated = if (category in state.barterPreferredCategories) {
                state.barterPreferredCategories - category
            } else {
                state.barterPreferredCategories + category
            }
            state.copy(barterPreferredCategories = updated)
        }
    }
    fun onBarterPreferredItemsChange(value: String) = _uiState.update { it.copy(barterPreferredItems = value) }
    fun onPartialCashToggle(allowed: Boolean) = _uiState.update { it.copy(barterPartialCashAllowed = allowed) }
    fun onAiMaterialsChange(value: String) = _uiState.update { it.copy(aiMaterialsOrIngredients = value, aiDescriptionError = null) }
    fun onAiCharacteristicsChange(value: String) = _uiState.update { it.copy(aiSpecialCharacteristics = value, aiDescriptionError = null) }

    fun generateDescriptionWithAi() {
        val state = _uiState.value
        if (state.isGeneratingDescription) return
        val repo = aiRepository ?: run {
            _uiState.update { it.copy(aiDescriptionError = "AI assistant service is unavailable.") }
            return
        }
        if (state.name.trim().length < 2) {
            _uiState.update {
                it.copy(
                    nameError = "Enter at least 2 characters for the product name.",
                    aiDescriptionError = "Please enter a product name before generating a description."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingDescription = true, aiDescriptionError = null) }
            repo.generateProductDescription(
                name = state.name.trim(),
                category = state.category,
                basicDetails = state.description.trim(),
                materialsOrIngredients = state.aiMaterialsOrIngredients.trim(),
                originLocation = state.location.trim(),
                specialCharacteristics = state.aiSpecialCharacteristics.trim()
            ).fold(
                onSuccess = { generated ->
                    _uiState.update {
                        it.copy(
                            isGeneratingDescription = false,
                            generatedDescription = generated,
                            aiDescriptionError = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingDescription = false,
                            aiDescriptionError = err.message ?: "Unable to generate description right now."
                        )
                    }
                }
            )
        }
    }

    fun applyGeneratedDescription() {
        val generated = _uiState.value.generatedDescription ?: return
        val formattedDescription = buildString {
            append(generated.detailedDescription.ifBlank { generated.shortDescription })
            if (generated.keyHighlights.isNotEmpty()) {
                append("\n\nKey Highlights:\n")
                generated.keyHighlights.forEach { bullet -> append("• ").append(bullet).append('\n') }
            }
            if (generated.suggestedTags.isNotEmpty()) {
                append("\nTags: ").append(generated.suggestedTags.joinToString(", "))
            }
        }.trim()

        _uiState.update {
            it.copy(
                name = generated.attractiveTitle.ifBlank { it.name },
                description = formattedDescription,
                nameError = null,
                descriptionError = null
            )
        }
    }

    fun dismissGeneratedDescription() {
        _uiState.update { it.copy(generatedDescription = null, aiDescriptionError = null) }
    }

    fun analyzeImageWithAi(imagePath: String) {
        val state = _uiState.value
        if (state.isAssessingImage) return
        val repo = aiRepository ?: run {
            _uiState.update { it.copy(aiImageError = "AI visual assessment service is unavailable.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAssessingImage = true,
                    aiImageError = null,
                    assessedImagePath = imagePath
                )
            }
            repo.analyzeProductImage(
                localImagePath = imagePath,
                productName = state.name.trim(),
                category = state.category
            ).fold(
                onSuccess = { assessment ->
                    _uiState.update {
                        it.copy(
                            isAssessingImage = false,
                            imageAssessment = assessment,
                            aiImageError = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAssessingImage = false,
                            aiImageError = err.message ?: "Visual assessment failed."
                        )
                    }
                }
            )
        }
    }

    fun dismissImageAssessment() {
        _uiState.update { it.copy(imageAssessment = null, aiImageError = null) }
    }

    fun addImages(paths: List<String>) {
        if (paths.isEmpty()) return
        _uiState.update {
            it.copy(
                imagePaths = (it.imagePaths + paths).distinct(),
                imagesError = null
            )
        }
    }

    fun addSampleImageForCategory() {
        val iconKey = SellerCatalogOptions.categoryToIconKey(_uiState.value.category)
        val sampleRef = "sample://${iconKey.name}"
        addImages(listOf(sampleRef))
    }

    fun removeImage(path: String) {
        _uiState.update { state ->
            state.copy(imagePaths = state.imagePaths.filterNot { it == path })
        }
    }

    fun saveProduct(targetStatus: ListingStatus) {
        val state = _uiState.value
        if (state.isSaving) return

        val user = authRepository.currentUser.value ?: run {
            _uiState.update { it.copy(generalError = "You must be signed in as a seller.") }
            return
        }

        val nameErr = ProductValidator.validateName(state.name)
        val catErr = ProductValidator.validateCategory(state.category)
        val descErr = ProductValidator.validateDescription(state.description)
        val priceErr = ProductValidator.validatePrice(state.priceInput)
        val qtyErr = ProductValidator.validateQuantity(state.quantityInput)
        val unitErr = ProductValidator.validateUnit(state.unit)
        val locErr = ProductValidator.validateLocation(state.location)
        val imgErr = ProductValidator.validateImages(state.imagePaths)

        if (listOf(nameErr, catErr, descErr, priceErr, qtyErr, unitErr, locErr, imgErr).any { it != null }) {
            _uiState.update {
                it.copy(
                    nameError = nameErr,
                    categoryError = catErr,
                    descriptionError = descErr,
                    priceError = priceErr,
                    quantityError = qtyErr,
                    unitError = unitErr,
                    locationError = locErr,
                    imagesError = imgErr,
                    generalError = "Please complete all required fields."
                )
            }
            return
        }

        val parsedPrice = state.priceInput.trim().toDouble()
        val parsedQty = state.quantityInput.trim().toInt()

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, generalError = null) }
            val editingId = state.editingProductId
            val result = if (editingId == null) {
                sellerRepository.createProduct(
                    sellerId = user.id,
                    sellerName = user.fullName,
                    name = state.name,
                    category = state.category,
                    description = state.description,
                    price = parsedPrice,
                    quantity = parsedQty,
                    unit = state.unit,
                    imagePaths = state.imagePaths,
                    location = state.location,
                    barterAvailable = state.barterAvailable,
                    barterPreferences = state.barterPreferences,
                    listingStatus = targetStatus,
                    barterPreferredCategories = state.barterPreferredCategories,
                    barterPreferredItems = state.barterPreferredItems,
                    barterPartialCashAllowed = state.barterPartialCashAllowed
                )
            } else {
                sellerRepository.updateProduct(
                    productId = editingId,
                    sellerId = user.id,
                    name = state.name,
                    category = state.category,
                    description = state.description,
                    price = parsedPrice,
                    quantity = parsedQty,
                    unit = state.unit,
                    imagePaths = state.imagePaths,
                    location = state.location,
                    barterAvailable = state.barterAvailable,
                    barterPreferences = state.barterPreferences,
                    listingStatus = targetStatus,
                    barterPreferredCategories = state.barterPreferredCategories,
                    barterPreferredItems = state.barterPreferredItems,
                    barterPartialCashAllowed = state.barterPartialCashAllowed
                )
            }

            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isSaving = false, saveCompleted = true) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            generalError = err.message ?: "Unable to save product."
                        )
                    }
                }
            )
        }
    }

    fun consumeSaveCompleted() {
        _uiState.update { it.copy(saveCompleted = false) }
    }
}

/**
 * UI state for Seller Product Details screen.
 */
data class SellerProductDetailsUiState(
    val product: Product? = null,
    val isLoading: Boolean = true,
    val deleted: Boolean = false,
    val feedbackMessage: String? = null
)

class SellerProductDetailsViewModel(
    private val sellerRepository: SellerRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SellerProductDetailsUiState())
    val uiState: StateFlow<SellerProductDetailsUiState> = _uiState.asStateFlow()

    fun loadProduct(productId: String) {
        val sellerId = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val product = sellerRepository.getProductForSeller(productId, sellerId)
            _uiState.update {
                it.copy(product = product, isLoading = false)
            }
        }
    }

    fun toggleAvailability() {
        val productId = _uiState.value.product?.id ?: return
        val sellerId = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch {
            sellerRepository.toggleAvailability(productId, sellerId).fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            product = updated,
                            feedbackMessage = "Listing status updated to ${updated.listingStatus.label}"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(feedbackMessage = err.message) }
                }
            )
        }
    }

    fun deleteProduct() {
        val productId = _uiState.value.product?.id ?: return
        val sellerId = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch {
            sellerRepository.deleteProduct(productId, sellerId).fold(
                onSuccess = {
                    _uiState.update { it.copy(deleted = true) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(feedbackMessage = err.message) }
                }
            )
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

/**
 * UI state for Seller Inventory Management screen.
 */
data class SellerInventoryUiState(
    val products: List<Product> = emptyList(),
    val lowStockThreshold: Int = 5,
    val selectedFilter: StockStatus? = null,
    val feedbackMessage: String? = null
)

class SellerInventoryViewModel(
    private val sellerRepository: SellerRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow<StockStatus?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SellerInventoryUiState> = combine(
        sellerRepository.products,
        sellerRepository.lowStockThreshold,
        _selectedFilter,
        _feedbackMessage
    ) { products, threshold, filter, feedback ->
        val filtered = if (filter == null) {
            products
        } else {
            products.filter { computeStockStatus(it.stock, threshold) == filter }
        }
        SellerInventoryUiState(
            products = filtered,
            lowStockThreshold = threshold,
            selectedFilter = filter,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SellerInventoryUiState()
    )

    init {
        val user = authRepository.currentUser.value
        if (user != null) {
            viewModelScope.launch {
                sellerRepository.loadSellerWorkspace(user.id, user.fullName, user.village)
            }
        }
    }

    fun selectFilter(status: StockStatus?) {
        _selectedFilter.value = if (_selectedFilter.value == status) null else status
    }

    fun adjustStock(productId: String, newQuantity: Int) {
        val sellerId = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch {
            sellerRepository.updateStock(productId, sellerId, newQuantity).fold(
                onSuccess = { updated ->
                    _feedbackMessage.value = "${updated.name} stock updated to ${updated.stock}"
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.message
                }
            )
        }
    }

    fun updateThreshold(newThreshold: Int) {
        val sellerId = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch {
            sellerRepository.updateLowStockThreshold(newThreshold, sellerId)
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}

/**
 * UI state for Seller Incoming Orders screen backed by MongoDB Order APIs.
 */
data class SellerOrdersUiState(
    val isLoading: Boolean = true,
    val orders: List<Order> = emptyList(),
    val selectedStatus: OrderStatus? = null,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

class SellerOrdersViewModel(
    private val orderRepository: OrderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SellerOrdersUiState())
    val uiState: StateFlow<SellerOrdersUiState> = _uiState.asStateFlow()

    private var skipNextComposeRefresh = true

    init {
        loadOrders()
    }

    fun onScreenEntered() {
        if (skipNextComposeRefresh) {
            skipNextComposeRefresh = false
            return
        }
        loadOrders()
    }

    fun selectStatusFilter(status: OrderStatus?) {
        val next = if (_uiState.value.selectedStatus == status) null else status
        _uiState.update { it.copy(selectedStatus = next) }
        loadOrders(next)
    }

    fun loadOrders(status: OrderStatus? = _uiState.value.selectedStatus) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            orderRepository.getSellerOrders(status).fold(
                onSuccess = { orders ->
                    _uiState.update {
                        it.copy(isLoading = false, orders = orders, errorMessage = null)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load incoming orders."
                        )
                    }
                }
            )
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        viewModelScope.launch {
            orderRepository.updateSellerOrderStatus(orderId, newStatus).fold(
                onSuccess = { updated ->
                    _uiState.update { state ->
                        val updatedList = state.orders.map {
                            if (it.id == updated.id) updated else it
                        }
                        state.copy(
                            orders = updatedList,
                            feedbackMessage = "Order ${updated.orderNumber} updated to ${newStatus.label}"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(feedbackMessage = err.message ?: "Unable to update order status.")
                    }
                }
            )
        }
    }

    fun markCodCollected(orderId: String) {
        viewModelScope.launch {
            orderRepository.markCodCollected(orderId).fold(
                onSuccess = { updated ->
                    _uiState.update { state ->
                        state.copy(
                            orders = state.orders.map { if (it.id == updated.id) updated else it },
                            feedbackMessage = "COD payment for ${updated.orderNumber} recorded as collected."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            feedbackMessage = error.message ?: "Unable to collect COD payment."
                        )
                    }
                }
            )
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
