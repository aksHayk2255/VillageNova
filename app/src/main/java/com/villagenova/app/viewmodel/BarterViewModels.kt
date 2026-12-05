package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.model.BarterCoordinationMethod
import com.villagenova.app.data.model.BarterRequest
import com.villagenova.app.data.model.BarterRequestStatus
import com.villagenova.app.data.model.CashAdjustmentDirection
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.BarterRepository
import com.villagenova.app.data.repository.MarketplaceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BarterSortMode(val label: String, val apiValue: String) {
    RECENT("Recently Added", "recent"),
    NEARBY("Nearby", "nearby"),
    POPULAR("Popular", "popular")
}

data class BarterHubUiState(
    val isLoading: Boolean = true,
    val products: List<Product> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String? = null,
    val selectedLocation: String? = null,
    val sortMode: BarterSortMode = BarterSortMode.RECENT,
    val availableLocations: List<String> = emptyList(),
    val errorMessage: String? = null
)

class BarterHubViewModel(
    private val barterRepository: BarterRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BarterHubUiState())
    val uiState: StateFlow<BarterHubUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var skipNextComposeRefresh = true

    init {
        refresh()
    }

    fun onScreenEntered() {
        if (skipNextComposeRefresh) {
            skipNextComposeRefresh = false
            return
        }
        refresh()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        refresh(debounceMs = 250L)
    }

    fun selectCategory(category: String?) {
        val next = if (_uiState.value.selectedCategory == category) null else category
        _uiState.update { it.copy(selectedCategory = next) }
        refresh()
    }

    fun selectLocation(location: String?) {
        val next = if (_uiState.value.selectedLocation == location) null else location
        _uiState.update { it.copy(selectedLocation = next) }
        refresh()
    }

    fun selectSortMode(mode: BarterSortMode) {
        _uiState.update { it.copy(sortMode = mode) }
        refresh()
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                selectedCategory = null,
                selectedLocation = null,
                sortMode = BarterSortMode.RECENT
            )
        }
        refresh()
    }

    fun refresh(debounceMs: Long = 0L) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val state = _uiState.value
            val userVillage = authRepository.currentUser.value?.village
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            barterRepository.getBarterProducts(
                category = state.selectedCategory,
                location = state.selectedLocation,
                search = state.searchQuery,
                sort = state.sortMode.apiValue,
                nearLocation = userVillage
            ).fold(
                onSuccess = { list ->
                    val eligible = list.filter { it.barterAvailable && it.inStock }
                    val locations = (state.availableLocations + eligible.map { it.sellerLocation })
                        .filter { it.isNotBlank() }
                        .distinct()
                        .sorted()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            products = eligible,
                            availableLocations = locations,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load barter marketplace."
                        )
                    }
                }
            )
        }
    }
}

data class BarterProductDetailsUiState(
    val isLoading: Boolean = true,
    val product: Product? = null,
    val errorMessage: String? = null
)

class BarterProductDetailsViewModel(
    private val marketplaceRepository: MarketplaceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BarterProductDetailsUiState())
    val uiState: StateFlow<BarterProductDetailsUiState> = _uiState.asStateFlow()

    fun loadProduct(productId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            marketplaceRepository.fetchProductDetails(productId).fold(
                onSuccess = { product ->
                    _uiState.update { it.copy(isLoading = false, product = product) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load barter product."
                        )
                    }
                }
            )
        }
    }
}

data class CreateBarterRequestUiState(
    val isLoading: Boolean = true,
    val requestedProduct: Product? = null,
    val myOwnedProducts: List<Product> = emptyList(),
    val selectedOfferedProductId: String? = null,
    val requestedQuantity: Int = 1,
    val offeredQuantity: Int = 1,
    val offeredDescription: String = "",
    val message: String = "",
    val cashAdjustmentInput: String = "",
    val cashDirection: CashAdjustmentDirection = CashAdjustmentDirection.NONE,
    val localImagePaths: List<String> = emptyList(),
    val isAddingOwnedItem: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val createdRequest: BarterRequest? = null
)

class CreateBarterRequestViewModel(
    private val marketplaceRepository: MarketplaceRepository,
    private val barterRepository: BarterRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateBarterRequestUiState())
    val uiState: StateFlow<CreateBarterRequestUiState> = _uiState.asStateFlow()

    fun initialize(requestedProductId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, createdRequest = null) }
            val prodResult = marketplaceRepository.fetchProductDetails(requestedProductId)
            val ownedResult = barterRepository.getMyOwnedProducts()

            val requestedProduct = prodResult.getOrNull()
            if (requestedProduct == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = prodResult.exceptionOrNull()?.message ?: "Requested product not found."
                    )
                }
                return@launch
            }

            val owned = ownedResult.getOrDefault(emptyList())
                .filter { it.id != requestedProduct.id }
            val defaultOffered = owned.firstOrNull()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    requestedProduct = requestedProduct,
                    myOwnedProducts = owned,
                    selectedOfferedProductId = defaultOffered?.id,
                    offeredDescription = defaultOffered?.description.orEmpty(),
                    errorMessage = null
                )
            }
        }
    }

    fun selectOfferedProduct(productId: String) {
        val found = _uiState.value.myOwnedProducts.firstOrNull { it.id == productId }
        _uiState.update {
            it.copy(
                selectedOfferedProductId = productId,
                offeredQuantity = 1,
                offeredDescription = found?.description.orEmpty(),
                errorMessage = null
            )
        }
    }

    fun incrementRequestedQty() {
        val max = _uiState.value.requestedProduct?.stock ?: 1
        _uiState.update {
            if (it.requestedQuantity < max) it.copy(requestedQuantity = it.requestedQuantity + 1) else it
        }
    }

    fun decrementRequestedQty() {
        _uiState.update {
            if (it.requestedQuantity > 1) it.copy(requestedQuantity = it.requestedQuantity - 1) else it
        }
    }

    fun incrementOfferedQty() {
        val offered = _uiState.value.myOwnedProducts.firstOrNull { it.id == _uiState.value.selectedOfferedProductId }
        val max = offered?.stock ?: 99
        _uiState.update {
            if (it.offeredQuantity < max) it.copy(offeredQuantity = it.offeredQuantity + 1) else it
        }
    }

    fun decrementOfferedQty() {
        _uiState.update {
            if (it.offeredQuantity > 1) it.copy(offeredQuantity = it.offeredQuantity - 1) else it
        }
    }

    fun onOfferedDescriptionChange(value: String) =
        _uiState.update { it.copy(offeredDescription = value, errorMessage = null) }

    fun onMessageChange(value: String) =
        _uiState.update { it.copy(message = value, errorMessage = null) }

    fun onCashAdjustmentChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' }
        val parsed = filtered.toDoubleOrNull() ?: 0.0
        _uiState.update {
            val nextDir = if (parsed > 0.0 && it.cashDirection == CashAdjustmentDirection.NONE) {
                CashAdjustmentDirection.REQUESTER_PAYS
            } else if (parsed == 0.0) {
                CashAdjustmentDirection.NONE
            } else {
                it.cashDirection
            }
            it.copy(cashAdjustmentInput = filtered, cashDirection = nextDir, errorMessage = null)
        }
    }

    fun onCashDirectionChange(direction: CashAdjustmentDirection) =
        _uiState.update { it.copy(cashDirection = direction, errorMessage = null) }

    fun addImages(paths: List<String>) {
        if (paths.isEmpty()) return
        _uiState.update {
            it.copy(localImagePaths = (it.localImagePaths + paths).distinct().take(4))
        }
    }

    fun removeImage(path: String) {
        _uiState.update { it.copy(localImagePaths = it.localImagePaths - path) }
    }

    fun addMyBarterItem(
        name: String,
        description: String,
        category: String,
        priceInput: String,
        quantityInput: String,
        unit: String
    ) {
        val cleanName = name.trim()
        val cleanDesc = description.trim()
        val parsedPrice = priceInput.trim().toDoubleOrNull() ?: 0.0
        val parsedQty = quantityInput.trim().toIntOrNull() ?: 0
        if (cleanName.length < 2 || cleanDesc.length < 10 || parsedQty < 1) {
            _uiState.update {
                it.copy(errorMessage = "Enter item name (2+ chars), description (10+ chars), and quantity (>= 1).")
            }
            return
        }
        val location = authRepository.currentUser.value?.village.orEmpty().ifBlank { "Sundarpur" }

        viewModelScope.launch {
            _uiState.update { it.copy(isAddingOwnedItem = true, errorMessage = null) }
            barterRepository.createMyBarterProduct(
                name = cleanName,
                description = cleanDesc,
                category = category.ifBlank { SellerCatalogOptions.categories.first() },
                price = parsedPrice.coerceAtLeast(0.0),
                quantity = parsedQty,
                unit = unit.ifBlank { SellerCatalogOptions.units.first() },
                location = location
            ).fold(
                onSuccess = { created ->
                    _uiState.update {
                        it.copy(
                            isAddingOwnedItem = false,
                            myOwnedProducts = listOf(created) + it.myOwnedProducts,
                            selectedOfferedProductId = created.id,
                            offeredDescription = created.description,
                            offeredQuantity = 1
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAddingOwnedItem = false,
                            errorMessage = err.message ?: "Unable to add offered item."
                        )
                    }
                }
            )
        }
    }

    fun submitRequest() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val requested = state.requestedProduct ?: return
        val offeredId = state.selectedOfferedProductId

        if (offeredId.isNullOrBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Select or add one of your items to offer in exchange.")
            }
            return
        }
        val currentUserId = authRepository.currentUser.value?.id
        if (currentUserId != null && currentUserId == requested.sellerId) {
            _uiState.update { it.copy(errorMessage = "You cannot exchange a product with yourself.") }
            return
        }
        val cashAmount = state.cashAdjustmentInput.trim().toDoubleOrNull() ?: 0.0
        if (cashAmount > 0.0 && !requested.barterPartialCashAllowed) {
            _uiState.update {
                it.copy(errorMessage = "The product owner does not accept partial cash adjustments.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            barterRepository.createBarterRequest(
                requestedProductId = requested.id,
                offeredProductId = offeredId,
                requestedQuantity = state.requestedQuantity,
                offeredQuantity = state.offeredQuantity,
                message = state.message,
                offeredProductDescription = state.offeredDescription,
                cashAdjustmentAmount = cashAmount,
                cashAdjustmentDirection = if (cashAmount > 0) state.cashDirection else CashAdjustmentDirection.NONE,
                localImagePaths = state.localImagePaths
            ).fold(
                onSuccess = { created ->
                    _uiState.update { it.copy(isSubmitting = false, createdRequest = created) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.message ?: "Failed to submit barter request."
                        )
                    }
                }
            )
        }
    }

    fun consumeCreatedRequest() {
        _uiState.update { it.copy(createdRequest = null) }
    }
}

data class MyBarterRequestsUiState(
    val selectedTab: Int = 0, // 0 = Sent, 1 = Received
    val isLoading: Boolean = true,
    val sentRequests: List<BarterRequest> = emptyList(),
    val receivedRequests: List<BarterRequest> = emptyList(),
    val selectedStatusFilter: BarterRequestStatus? = null,
    val errorMessage: String? = null
)

class MyBarterRequestsViewModel(
    private val barterRepository: BarterRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MyBarterRequestsUiState())
    val uiState: StateFlow<MyBarterRequestsUiState> = _uiState.asStateFlow()

    private var skipNextComposeRefresh = true

    init {
        refresh()
    }

    fun onScreenEntered() {
        if (skipNextComposeRefresh) {
            skipNextComposeRefresh = false
            return
        }
        refresh()
    }

    fun selectTab(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
    }

    fun selectStatusFilter(status: BarterRequestStatus?) {
        val next = if (_uiState.value.selectedStatusFilter == status) null else status
        _uiState.update { it.copy(selectedStatusFilter = next) }
        refresh()
    }

    fun refresh() {
        val status = _uiState.value.selectedStatusFilter
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val sentRes = barterRepository.getSentRequests(status)
            val recRes = barterRepository.getReceivedRequests(status)

            if (sentRes.isFailure && recRes.isFailure) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = sentRes.exceptionOrNull()?.message ?: "Unable to load barter requests."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        sentRequests = sentRes.getOrDefault(emptyList()),
                        receivedRequests = recRes.getOrDefault(emptyList()),
                        errorMessage = null
                    )
                }
            }
        }
    }
}

data class BarterRequestDetailsUiState(
    val isLoading: Boolean = true,
    val isUpdating: Boolean = false,
    val request: BarterRequest? = null,
    val currentUserId: String = "",
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
) {
    val isReceiver: Boolean
        get() = request != null && currentUserId.isNotBlank() && request.receiverId == currentUserId

    val isRequester: Boolean
        get() = request != null && currentUserId.isNotBlank() && request.requesterId == currentUserId
}

class BarterRequestDetailsViewModel(
    private val barterRepository: BarterRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BarterRequestDetailsUiState(
            currentUserId = authRepository.currentUser.value?.id.orEmpty()
        )
    )
    val uiState: StateFlow<BarterRequestDetailsUiState> = _uiState.asStateFlow()

    fun loadRequest(requestId: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    currentUserId = authRepository.currentUser.value?.id.orEmpty(),
                    errorMessage = null
                )
            }
            barterRepository.getRequestById(requestId).fold(
                onSuccess = { req ->
                    _uiState.update { it.copy(isLoading = false, request = req) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load barter request."
                        )
                    }
                }
            )
        }
    }

    fun acceptRequest() {
        val req = _uiState.value.request ?: return
        runMutation("Exchange accepted! Coordinate pickup or delivery.") {
            barterRepository.acceptRequest(req.id)
        }
    }

    fun rejectRequest(reason: String = "") {
        val req = _uiState.value.request ?: return
        runMutation("Barter request declined.") {
            barterRepository.rejectRequest(req.id, reason)
        }
    }

    fun cancelRequest(reason: String = "") {
        val req = _uiState.value.request ?: return
        runMutation("Barter request cancelled.") {
            barterRepository.cancelRequest(req.id, reason)
        }
    }

    fun sendCounterOffer(
        offeredQty: Int,
        requestedQty: Int,
        cashAmount: Double,
        direction: CashAdjustmentDirection,
        message: String,
        expiresInDays: Int
    ) {
        val req = _uiState.value.request ?: return
        runMutation("Counter-offer sent to requester.") {
            barterRepository.sendCounterOffer(
                requestId = req.id,
                offeredQuantity = offeredQty,
                requestedQuantity = requestedQty,
                cashAdjustmentAmount = cashAmount,
                cashAdjustmentDirection = direction,
                message = message,
                expiresInDays = expiresInDays
            )
        }
    }

    fun respondToCounterOffer(accept: Boolean) {
        val req = _uiState.value.request ?: return
        val msg = if (accept) "Counter-offer accepted! Coordinate exchange." else "Counter-offer rejected."
        runMutation(msg) {
            barterRepository.respondToCounterOffer(req.id, accept)
        }
    }

    fun updateCoordination(method: BarterCoordinationMethod, pickupLocation: String, notes: String) {
        val req = _uiState.value.request ?: return
        runMutation("Pickup / delivery coordination updated.") {
            barterRepository.updateCoordination(req.id, method, pickupLocation, notes)
        }
    }

    fun confirmCompletion() {
        val req = _uiState.value.request ?: return
        runMutation("Completion confirmation recorded.") {
            barterRepository.confirmCompletion(req.id)
        }
    }

    fun flagIssue(reason: String) {
        val req = _uiState.value.request ?: return
        runMutation("Exchange flagged for admin review.") {
            barterRepository.flagForReview(req.id, reason)
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<BarterRequest>) {
        if (_uiState.value.isUpdating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true, feedbackMessage = null) }
            block().fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isUpdating = false,
                            request = updated,
                            feedbackMessage = if (updated.status == BarterRequestStatus.COMPLETED) {
                                "Exchange completed and inventory updated!"
                            } else {
                                successMessage
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isUpdating = false,
                            feedbackMessage = err.message ?: "Action failed."
                        )
                    }
                }
            )
        }
    }
}
