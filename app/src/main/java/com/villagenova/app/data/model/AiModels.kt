package com.villagenova.app.data.model

/**
 * AI-generated product copy suggestion returned by POST /api/ai/generate-description.
 */
data class GeneratedProductDescription(
    val attractiveTitle: String,
    val shortDescription: String,
    val detailedDescription: String,
    val keyHighlights: List<String> = emptyList(),
    val suggestedTags: List<String> = emptyList(),
    val sellerProvidedFactsUsed: List<String> = emptyList(),
    val aiDisclaimer: String = ""
)

enum class ChatSender {
    USER,
    ASSISTANT
}

/**
 * Single message bubble in VillageNova Assistant chat.
 */
data class AiChatMessage(
    val id: String,
    val sender: ChatSender,
    val text: String,
    val matchedProducts: List<Product> = emptyList(),
    val suggestedPrompts: List<String> = emptyList(),
    val disclaimer: String? = null,
    val isError: Boolean = false
)

/**
 * Server response payload for POST /api/ai/chat.
 */
data class AiChatResponse(
    val reply: String,
    val matchedProducts: List<Product> = emptyList(),
    val suggestedPrompts: List<String> = emptyList(),
    val disclaimer: String = ""
)

data class AiTranslation(
    val originalText: String,
    val translatedText: String,
    val targetLanguage: String,
    val disclaimer: String
)

/**
 * Grouped marketplace recommendations section returned by GET /api/ai/recommendations.
 */
data class AiRecommendationSection(
    val key: String,
    val title: String,
    val subtitle: String,
    val products: List<Product>
)

data class AiRecommendationsResult(
    val sections: List<AiRecommendationSection> = emptyList(),
    val personalized: Boolean = false,
    val fallbackUsed: Boolean = true
)

/**
 * Visual-only AI observation card for seller product photos (POST /api/ai/analyze-product-image).
 */
data class AiImageAssessment(
    val summary: String,
    val visibleObservations: List<String> = emptyList(),
    val possibleConcerns: List<String> = emptyList(),
    val imageQualityFeedback: List<String> = emptyList(),
    val disclaimer: String = ""
)
