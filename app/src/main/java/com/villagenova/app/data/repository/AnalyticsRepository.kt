package com.villagenova.app.data.repository

import com.villagenova.app.data.model.RiskFlag
import com.villagenova.app.data.model.SellerAnalytics
import com.villagenova.app.data.model.SellerForecast
import com.villagenova.app.data.model.SellerProductSales
import com.villagenova.app.data.remote.RiskFlagReviewRequest
import com.villagenova.app.data.remote.VillageNovaApiService

interface AnalyticsRepository {
    suspend fun getSellerOverview(): Result<SellerAnalytics>
    suspend fun getSellerAiRecommendations(): Result<List<String>>
    suspend fun getRiskFlags(risk: String? = null, status: String? = null): Result<List<RiskFlag>>
    suspend fun reviewRiskFlag(id: String, note: String): Result<Unit>
    suspend fun dismissRiskFlag(id: String, note: String): Result<Unit>
}

class RemoteAnalyticsRepository(
    private val apiService: VillageNovaApiService
) : AnalyticsRepository {
    override suspend fun getSellerOverview(): Result<SellerAnalytics> = runCatching {
        val response = apiService.getSellerAnalyticsOverview()
        val data = response.data
            ?: error(response.message ?: "Seller analytics are unavailable.")
        SellerAnalytics(
            totalProductsSold = data.totalProductsSold,
            totalRevenue = data.totalRevenue,
            bestSellingProducts = data.bestSellingProducts.map {
                SellerProductSales(it.productId, it.productName, it.category, it.quantitySold, it.revenue)
            },
            popularCategories = data.popularCategories.map { it.category to it.quantitySold },
            forecasts = data.forecasts.map {
                SellerForecast(
                    productId = it.productId,
                    productName = it.productName,
                    category = it.category,
                    currentStock = it.currentStock,
                    unit = it.unit,
                    quantitySold = it.quantitySold,
                    sufficientData = it.sufficientData,
                    observationDays = it.observationDays,
                    estimated7DayDemand = it.estimated7DayDemand,
                    estimated30DayDemand = it.estimated30DayDemand,
                    trend = it.trend,
                    recommendation = it.recommendation
                )
            },
            seasonalPatterns = data.seasonalPatterns,
            forecastDisclaimer = data.forecastDisclaimer
        )
    }

    override suspend fun getSellerAiRecommendations(): Result<List<String>> = runCatching {
        val response = apiService.getSellerAiRecommendations()
        response.data?.recommendations
            ?: error(response.message ?: "AI seller recommendations are unavailable.")
    }

    override suspend fun getRiskFlags(
        risk: String?,
        status: String?
    ): Result<List<RiskFlag>> = runCatching {
        val response = apiService.getRiskFlags(risk = risk, status = status)
        val flags = response.data?.flags
            ?: error(response.message ?: "Risk flags are unavailable.")
        flags.map {
            RiskFlag(
                id = it.id,
                type = it.type,
                score = it.score,
                risk = it.risk,
                reason = it.reason,
                userName = it.userId?.fullName.orEmpty(),
                productName = it.productId?.name.orEmpty(),
                orderNumber = it.orderId?.orderNumber.orEmpty(),
                status = it.status,
                createdAt = it.createdAt.orEmpty(),
                auditNotes = it.auditTrail.mapNotNull { entry ->
                    entry.note.takeIf(String::isNotBlank)
                }
            )
        }
    }

    override suspend fun reviewRiskFlag(id: String, note: String): Result<Unit> =
        riskFlagAction(id, note) { flagId, body -> apiService.reviewRiskFlag(flagId, body) }

    override suspend fun dismissRiskFlag(id: String, note: String): Result<Unit> =
        riskFlagAction(id, note) { flagId, body -> apiService.dismissRiskFlag(flagId, body) }

    private suspend fun riskFlagAction(
        id: String,
        note: String,
        action: suspend (String, RiskFlagReviewRequest) -> com.villagenova.app.data.remote.ApiResponse<com.villagenova.app.data.remote.RiskFlagWrapperDto>
    ): Result<Unit> = runCatching {
        val response = action(id, RiskFlagReviewRequest(note))
        if (!response.success || response.data == null) {
            error(response.message ?: "Unable to update risk flag.")
        }
    }
}
