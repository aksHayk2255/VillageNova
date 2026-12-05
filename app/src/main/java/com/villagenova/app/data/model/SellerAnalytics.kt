package com.villagenova.app.data.model

data class SellerProductSales(
    val productId: String,
    val productName: String,
    val category: String,
    val quantitySold: Int,
    val revenue: Double
)

data class SellerForecast(
    val productId: String,
    val productName: String,
    val category: String,
    val currentStock: Int,
    val unit: String,
    val quantitySold: Int,
    val sufficientData: Boolean,
    val observationDays: Int,
    val estimated7DayDemand: Double?,
    val estimated30DayDemand: Double?,
    val trend: String,
    val recommendation: String
)

data class SellerAnalytics(
    val totalProductsSold: Int,
    val totalRevenue: Double,
    val bestSellingProducts: List<SellerProductSales>,
    val popularCategories: List<Pair<String, Int>>,
    val forecasts: List<SellerForecast>,
    val seasonalPatterns: String,
    val forecastDisclaimer: String
)

data class RiskFlag(
    val id: String,
    val type: String,
    val score: Int,
    val risk: String,
    val reason: String,
    val userName: String,
    val productName: String,
    val orderNumber: String,
    val status: String,
    val createdAt: String,
    val auditNotes: List<String>
)
