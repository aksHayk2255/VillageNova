package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.local.LanguagePreferences
import com.villagenova.app.data.model.BarterOffer
import com.villagenova.app.data.model.BarterStatus
import com.villagenova.app.data.model.CartItem
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.CartRepository
import com.villagenova.app.data.repository.MarketplaceRepository
import com.villagenova.app.utils.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the community Barter exchange screen.
 */
data class BarterUiState(
    val offers: List<BarterOffer> = emptyList(),
    val selectedStatus: BarterStatus? = null
)

class BarterViewModel(
    private val marketplaceRepository: MarketplaceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BarterUiState(offers = marketplaceRepository.getBarterOffers())
    )
    val uiState: StateFlow<BarterUiState> = _uiState.asStateFlow()

    fun selectStatusFilter(status: BarterStatus?) {
        val next = if (_uiState.value.selectedStatus == status) null else status
        val allOffers = marketplaceRepository.getBarterOffers()
        _uiState.update {
            it.copy(
                selectedStatus = next,
                offers = if (next == null) allOffers else allOffers.filter { o -> o.status == next }
            )
        }
    }
}

/**
 * UI state for the Cart screen.
 */
data class CartUiState(
    val items: List<CartItem> = emptyList(),
    val subtotal: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val sellerShipmentCount: Int = 0,
    val errorMessage: String? = null
) {
    val total: Double
        get() = if (items.isEmpty()) 0.0 else subtotal + deliveryFee

    val hasUnavailableItems: Boolean
        get() = items.any { !it.product.inStock || it.quantity > it.product.stock }
}

class CartViewModel(
    private val cartRepository: CartRepository
) : ViewModel() {

    private val _errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CartUiState> = combine(
        cartRepository.cartItems,
        _errorMessage
    ) { items, error ->
        val groupedBySeller = items.groupBy { it.product.sellerId.ifBlank { it.product.sellerName } }
        val subtotal = items.sumOf { it.subtotal }
        val delivery = groupedBySeller.values.sumOf { sellerItems ->
            val sellerSubtotal = sellerItems.sumOf { it.subtotal }
            if (sellerSubtotal >= 500.0) 0.0 else 30.0
        }
        CartUiState(
            items = items,
            subtotal = subtotal,
            deliveryFee = delivery,
            sellerShipmentCount = groupedBySeller.size,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CartUiState()
    )

    fun incrementQuantity(productId: String, currentQuantity: Int) {
        cartRepository.updateQuantity(productId, currentQuantity + 1).onFailure { err ->
            _errorMessage.value = err.message ?: "Cannot increase quantity."
        }
    }

    fun decrementQuantity(productId: String, currentQuantity: Int) {
        cartRepository.updateQuantity(productId, currentQuantity - 1).onFailure { err ->
            _errorMessage.value = err.message
        }
    }

    fun removeItem(productId: String) {
        cartRepository.removeProduct(productId)
    }

    fun clearCart() {
        cartRepository.clearCart()
    }

    fun clearError() {
        _errorMessage.value = null
    }
}

class ProfileViewModel(
    private val authRepository: AuthRepository,
    private val languagePreferences: LanguagePreferences? = null
) : ViewModel() {
    val currentUser: StateFlow<UserProfile?> = authRepository.currentUser
    val language: StateFlow<AppLanguage> =
        languagePreferences?.language ?: MutableStateFlow(AppLanguage.ENGLISH)
    val voiceInputEnabled: StateFlow<Boolean> =
        languagePreferences?.voiceInputEnabled ?: MutableStateFlow(true)
    val ttsEnabled: StateFlow<Boolean> =
        languagePreferences?.ttsEnabled ?: MutableStateFlow(false)

    fun setLanguage(language: AppLanguage) {
        languagePreferences?.setLanguage(language)
    }

    fun setVoiceInputEnabled(enabled: Boolean) {
        languagePreferences?.setVoiceInputEnabled(enabled)
    }

    fun setTtsEnabled(enabled: Boolean) {
        languagePreferences?.setTtsEnabled(enabled)
    }

    fun signOut(onSignedOut: () -> Unit = {}) {
        viewModelScope.launch {
            authRepository.signOut()
            onSignedOut()
        }
    }
}
