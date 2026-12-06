package com.villagenova.app.data.repository

import com.villagenova.app.data.local.CustomerBrowsingSignals
import com.villagenova.app.data.model.AiChatMessage
import com.villagenova.app.data.model.AiChatResponse
import com.villagenova.app.data.model.AiImageAssessment
import com.villagenova.app.data.model.AiRecommendationsResult
import com.villagenova.app.data.model.AiTranslation
import com.villagenova.app.data.model.ChatSender
import com.villagenova.app.data.model.GeneratedProductDescription
import com.villagenova.app.data.remote.AiChatHistoryTurnDto
import com.villagenova.app.data.remote.AiChatRequest
import com.villagenova.app.data.remote.AiDescriptionRequest
import com.villagenova.app.data.remote.AiTranslateRequest
import com.villagenova.app.data.remote.ApiErrorParser
import com.villagenova.app.data.remote.VillageNovaApiService
import com.villagenova.app.utils.isRemoteOrHostedImageRef
import java.io.File
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Repository contract for all Gemini-powered VillageNova AI endpoints.
 */
interface AiRepository {
    suspend fun generateProductDescription(
        name: String,
        category: String,
        basicDetails: String,
        materialsOrIngredients: String,
        originLocation: String,
        specialCharacteristics: String
    ): Result<GeneratedProductDescription>

    suspend fun chat(
        message: String,
        history: List<AiChatMessage>,
        targetLanguage: String = "en"
    ): Result<AiChatResponse>

    suspend fun translateText(text: String, targetLanguage: String): Result<AiTranslation>

    suspend fun getRecommendations(
        location: String? = null,
        signals: CustomerBrowsingSignals = CustomerBrowsingSignals()
    ): Result<AiRecommendationsResult>

    suspend fun analyzeProductImage(
        localImagePath: String,
        productName: String,
        category: String
    ): Result<AiImageAssessment>
}

/**
 * Retrofit-backed [AiRepository] delegating all Gemini requests securely through the backend API.
 */
class RemoteAiRepository(
    private val apiService: VillageNovaApiService
) : AiRepository {

    override suspend fun generateProductDescription(
        name: String,
        category: String,
        basicDetails: String,
        materialsOrIngredients: String,
        originLocation: String,
        specialCharacteristics: String
    ): Result<GeneratedProductDescription> {
        return try {
            val response = apiService.generateProductDescription(
                AiDescriptionRequest(
                    name = name,
                    category = category,
                    basicDetails = basicDetails,
                    materialsOrIngredients = materialsOrIngredients,
                    originLocation = originLocation,
                    specialCharacteristics = specialCharacteristics
                )
            )
            val data = response.data
            if (response.success && data != null) {
                Result.success(data.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to generate description."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to generate description."), t))
        }
    }

    override suspend fun chat(
        message: String,
        history: List<AiChatMessage>,
        targetLanguage: String
    ): Result<AiChatResponse> {
        return try {
            val sanitizedHistory = history
                .filter { !it.isError }
                .takeLast(6)
                .map {
                    AiChatHistoryTurnDto(
                        role = if (it.sender == ChatSender.USER) "user" else "assistant",
                        text = it.text
                    )
                }

            val response = apiService.chatWithAi(
                AiChatRequest(
                    message = message,
                    history = sanitizedHistory,
                    targetLanguage = targetLanguage
                )
            )
            val data = response.data
            if (response.success && data != null) {
                Result.success(data.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Assistant unavailable."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Assistant unavailable."), t))
        }
    }

    override suspend fun translateText(text: String, targetLanguage: String): Result<AiTranslation> {
        return try {
            val response = apiService.translateText(
                AiTranslateRequest(text = text, targetLanguage = targetLanguage)
            )
            val data = response.data
            if (response.success && data != null && data.translatedText.isNotBlank()) {
                Result.success(
                    AiTranslation(
                        originalText = data.originalText.ifBlank { text },
                        translatedText = data.translatedText,
                        targetLanguage = data.targetLanguage,
                        disclaimer = data.disclaimer
                    )
                )
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to translate description."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to translate description."), t))
        }
    }

    override suspend fun getRecommendations(
        location: String?,
        signals: CustomerBrowsingSignals
    ): Result<AiRecommendationsResult> {
        return try {
            val response = apiService.getAiRecommendations(
                location = location?.takeIf { it.isNotBlank() },
                recentProductIds = signals.recentProductIds.takeIf { it.isNotEmpty() }?.joinToString(","),
                recentCategories = signals.recentCategories.takeIf { it.isNotEmpty() }?.joinToString(","),
                searchQueries = signals.recentSearchQueries.takeIf { it.isNotEmpty() }?.joinToString(",")
            )
            val data = response.data
            if (response.success && data != null) {
                Result.success(data.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to load recommendations."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to load recommendations."), t))
        }
    }

    override suspend fun analyzeProductImage(
        localImagePath: String,
        productName: String,
        category: String
    ): Result<AiImageAssessment> {
        if (isRemoteOrHostedImageRef(localImagePath)) {
            return Result.failure(
                IllegalArgumentException("Please select a photo from your device gallery to run AI visual assessment.")
            )
        }
        val file = File(localImagePath)
        if (!file.exists() || file.length() == 0L) {
            return Result.failure(IllegalArgumentException("Selected image file could not be read."))
        }

        val mimeType = when (file.extension.lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }

        return try {
            val fileBody = file.asRequestBody(mimeType.toMediaTypeOrNull())
            val imagePart = MultipartBody.Part.createFormData("image", file.name, fileBody)
            val textMedia = "text/plain".toMediaTypeOrNull()
            val response = apiService.analyzeProductImage(
                image = imagePart,
                productName = productName.toRequestBody(textMedia),
                category = category.toRequestBody(textMedia)
            )
            val data = response.data
            if (response.success && data != null) {
                Result.success(data.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Visual assessment failed."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Visual assessment failed."), t))
        }
    }
}
