package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.local.CustomerActivityTracker
import com.villagenova.app.data.local.LanguagePreferences
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.repository.AiRepository
import com.villagenova.app.data.repository.CartRepository
import com.villagenova.app.data.repository.MarketplaceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the Product Details screen.
 */
data class ProductDetailsUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val product: Product? = null,
    val quantity: Int = 1,
    val feedbackMessage: String? = null,
    val translatedDescription: String? = null,
    val translationDisclaimer: String? = null,
    val isTranslating: Boolean = false
)

/**
 * Loads a selected product by ID and manages quantity, Add to Cart, Buy Now, and Barter request state.
 */
class ProductDetailsViewModel(
    private val marketplaceRepository: MarketplaceRepository,
    private val cartRepository: CartRepository,
    private val customerActivityTracker: CustomerActivityTracker? = null,
    private val aiRepository: AiRepository? = null,
    private val languagePreferences: LanguagePreferences? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProductDetailsUiState())
    val uiState: StateFlow<ProductDetailsUiState> = _uiState.asStateFlow()

    fun loadProduct(productId: String) {
        if (!marketplaceRepository.isRemoteBacked) {
            val product = marketplaceRepository.getProductById(productId)
            if (product != null) {
                customerActivityTracker?.recordProductView(product.id, product.category)
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = if (product == null) "Product not found." else null,
                    product = product,
                    quantity = 1,
                    feedbackMessage = null
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null, quantity = 1, feedbackMessage = null)
            }
            marketplaceRepository.fetchProductDetails(productId).fold(
                onSuccess = { loaded ->
                    customerActivityTracker?.recordProductView(loaded.id, loaded.category)
                    _uiState.update {
                        it.copy(isLoading = false, product = loaded, errorMessage = null)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            product = null,
                            errorMessage = err.message ?: "Unable to load product details."
                        )
                    }
                }
            )
        }
    }

    fun incrementQuantity() {
        val state = _uiState.value
        val maxStock = state.product?.stock ?: 1
        if (state.quantity < maxStock) {
            _uiState.update { it.copy(quantity = it.quantity + 1) }
        }
    }

    fun decrementQuantity() {
        if (_uiState.value.quantity > 1) {
            _uiState.update { it.copy(quantity = it.quantity - 1) }
        }
    }

    fun addToCart() {
        val state = _uiState.value
        val product = state.product ?: return
        cartRepository.addProduct(product, state.quantity).fold(
            onSuccess = {
                _uiState.update {
                    it.copy(feedbackMessage = "Added ${state.quantity} × ${product.name} to cart")
                }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(feedbackMessage = err.message ?: "Unable to add item to cart")
                }
            }
        )
    }

    fun buyNow(): Boolean {
        val state = _uiState.value
        val product = state.product ?: return false
        val result = cartRepository.addProduct(product, state.quantity)
        return if (result.isSuccess) {
            true
        } else {
            _uiState.update {
                it.copy(feedbackMessage = result.exceptionOrNull()?.message ?: "Item unavailable.")
            }
            false
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun translateDescription() {
        val description = _uiState.value.product?.description?.trim().orEmpty()
        if (description.isBlank()) return
        val targetLanguage = languagePreferences?.language?.value?.code ?: "en"
        val ai = aiRepository ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isTranslating = true, feedbackMessage = null) }
            ai.translateText(description, targetLanguage).fold(
                onSuccess = { translation ->
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            translatedDescription = translation.translatedText,
                            translationDisclaimer = translation.disclaimer
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            feedbackMessage = error.message ?: "Unable to translate description."
                        )
                    }
                }
            )
        }
    }

    fun hideTranslation() {
        _uiState.update {
            it.copy(translatedDescription = null, translationDisclaimer = null)
        }
    }
}
