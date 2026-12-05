package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.model.AiChatMessage
import com.villagenova.app.data.model.ChatSender
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.repository.AiRepository
import com.villagenova.app.data.repository.CartRepository
import com.villagenova.app.data.local.LanguagePreferences
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the VillageNova Assistant conversational shopping chatbot.
 */
data class AiAssistantUiState(
    val messages: List<AiChatMessage> = listOf(
        AiChatMessage(
            id = "welcome_msg",
            sender = ChatSender.ASSISTANT,
            text = "Namaste! I'm VillageNova Assistant. Ask me to find fresh harvests, check price ranges, discover barter-eligible items, or guide you around the marketplace.",
            suggestedPrompts = DEFAULT_SUGGESTED_PROMPTS,
            disclaimer = "Answers are grounded in live marketplace listings and cannot modify orders or accounts."
        )
    ),
    val inputText: String = "",
    val isSending: Boolean = false,
    val lastFailedPrompt: String? = null,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
) {
    companion object {
        val DEFAULT_SUGGESTED_PROMPTS = listOf(
            "I need rice under ₹100 per kg",
            "Show me handmade products",
            "Can I exchange honey for rice?",
            "What barter products are available?"
        )
    }
}

class AiAssistantViewModel(
    private val aiRepository: AiRepository,
    private val cartRepository: CartRepository,
    private val languagePreferences: LanguagePreferences? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiAssistantUiState())
    val uiState: StateFlow<AiAssistantUiState> = _uiState.asStateFlow()

    fun onInputChange(text: String) {
        _uiState.update { it.copy(inputText = text, errorMessage = null) }
    }

    fun sendSuggestedPrompt(prompt: String) {
        sendMessage(prompt)
    }

    fun retryLastPrompt() {
        val prompt = _uiState.value.lastFailedPrompt ?: return
        sendMessage(prompt)
    }

    fun sendMessage(overrideMessage: String? = null) {
        val state = _uiState.value
        if (state.isSending) return
        val cleanText = (overrideMessage ?: state.inputText).trim()
        if (cleanText.length < 2) {
            _uiState.update {
                it.copy(errorMessage = "Please enter at least 2 characters.")
            }
            return
        }

        val userBubble = AiChatMessage(
            id = UUID.randomUUID().toString(),
            sender = ChatSender.USER,
            text = cleanText
        )
        val historySnapshot = state.messages

        _uiState.update {
            it.copy(
                messages = it.messages + userBubble,
                inputText = if (overrideMessage == null) "" else it.inputText,
                isSending = true,
                lastFailedPrompt = null,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val targetLanguage = languagePreferences?.language?.value?.code ?: "en"
            aiRepository.chat(cleanText, historySnapshot, targetLanguage).fold(
                onSuccess = { response ->
                    val aiBubble = AiChatMessage(
                        id = UUID.randomUUID().toString(),
                        sender = ChatSender.ASSISTANT,
                        text = response.reply,
                        matchedProducts = response.matchedProducts,
                        suggestedPrompts = response.suggestedPrompts,
                        disclaimer = response.disclaimer.takeIf { it.isNotBlank() }
                    )
                    _uiState.update {
                        it.copy(
                            messages = it.messages + aiBubble,
                            isSending = false,
                            lastFailedPrompt = null,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    val errText = err.message ?: "Unable to reach VillageNova Assistant."
                    val errorBubble = AiChatMessage(
                        id = UUID.randomUUID().toString(),
                        sender = ChatSender.ASSISTANT,
                        text = errText,
                        isError = true
                    )
                    _uiState.update {
                        it.copy(
                            messages = it.messages + errorBubble,
                            isSending = false,
                            lastFailedPrompt = cleanText,
                            errorMessage = errText
                        )
                    }
                }
            )
        }
    }

    fun addProductToCart(product: Product) {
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
}
