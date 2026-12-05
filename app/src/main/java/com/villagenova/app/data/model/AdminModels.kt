package com.villagenova.app.data.model

/**
 * Domain models for Phase 13 Admin Dashboard & Marketplace Management.
 */
enum class AdminSection(val label: String) {
    OVERVIEW("Overview"),
    USERS("Users"),
    PRODUCTS("Products"),
    ORDERS("Orders"),
    BARTER("Barter"),
    RISKS("Fraud & Risk"),
    NOTIFICATIONS("Notifications"),
    ANALYTICS("Analytics")
}

enum class AdminDateRange(val label: String, val apiValue: String) {
    DAYS_7("7 Days", "7d"),
    DAYS_30("30 Days", "30d"),
    DAYS_90("90 Days", "90d"),
    ALL_TIME("All Time", "all")
}

data class AdminChartPoint(
    val label: String,
    val count: Int
)

data class AdminMonthlyActivityPoint(
    val month: String,
    val users: Int,
    val orders: Int,
    val barters: Int,
    val products: Int
)

data class AdminDashboardOverview(
    val range: String = "30d",
    val totalUsers: Int = 0,
    val totalCustomers: Int = 0,
    val totalSellers: Int = 0,
    val activeUsers: Int = 0,
    val suspendedUsers: Int = 0,
    val recentlyRegisteredUsers: Int = 0,
    val totalProducts: Int = 0,
    val activeProducts: Int = 0,
    val pendingProducts: Int = 0,
    val rejectedProducts: Int = 0,
    val outOfStockProducts: Int = 0,
    val reportedProducts: Int = 0,
    val totalOrders: Int = 0,
    val pendingOrders: Int = 0,
    val processingOrders: Int = 0,
    val shippedOrders: Int = 0,
    val deliveredOrders: Int = 0,
    val cancelledOrders: Int = 0,
    val totalOrderValue: Double = 0.0,
    val totalBarterRequests: Int = 0,
    val pendingBarterRequests: Int = 0,
    val acceptedBarterRequests: Int = 0,
    val completedBarterExchanges: Int = 0,
    val rejectedBarterRequests: Int = 0,
    val disputedBarterExchanges: Int = 0,
    val demoPaymentLabel: String = "DEMO/SIMULATED PAYMENTS",
    val totalSimulatedTransactions: Int = 0,
    val successfulDemoPayments: Int = 0,
    val failedDemoPayments: Int = 0,
    val codOrders: Int = 0,
    val pendingCodPayments: Int = 0,
    val openRiskFlags: Int = 0,
    val escalatedRiskFlags: Int = 0,
    val highRiskFlags: Int = 0,
    val userRegistrationsChart: List<AdminChartPoint> = emptyList(),
    val orderActivityChart: List<AdminChartPoint> = emptyList(),
    val categoryDistributionChart: List<AdminChartPoint> = emptyList(),
    val monthlyActivityChart: List<AdminMonthlyActivityPoint> = emptyList(),
    val barterOverviewChart: List<AdminChartPoint> = emptyList()
)

data class AdminManagedUser(
    val id: String,
    val fullName: String,
    val email: String,
    val mobileNumber: String,
    val village: String,
    val district: String,
    val role: UserRole,
    val isActive: Boolean,
    val suspensionReason: String = "",
    val createdAt: String = "",
    val openRiskFlagsCount: Int = 0
)

data class AdminUserDetail(
    val user: AdminManagedUser,
    val sellerListings: List<Product> = emptyList(),
    val customerOrders: List<Order> = emptyList(),
    val sellerOrders: List<Order> = emptyList(),
    val riskFlags: List<RiskFlag> = emptyList()
)

data class AdminProductReport(
    val id: String,
    val reason: String,
    val reporterName: String,
    val createdAt: String = ""
)

data class AdminModerationEntry(
    val actorName: String,
    val action: String,
    val reason: String,
    val timestamp: String = ""
)

data class AdminManagedProduct(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val sellerId: String,
    val sellerName: String,
    val sellerDistrict: String,
    val price: Double,
    val stock: Int,
    val unit: String,
    val images: List<String>,
    val listingStatus: String,
    val moderationStatus: String,
    val moderationReason: String = "",
    val createdAt: String = "",
    val reportCount: Int = 0,
    val reports: List<AdminProductReport> = emptyList(),
    val moderationHistory: List<AdminModerationEntry> = emptyList()
)

data class AdminBarterNote(
    val adminName: String,
    val note: String,
    val timestamp: String = ""
)

data class AdminManagedBarter(
    val id: String,
    val requesterName: String,
    val receiverName: String,
    val offeredProductName: String,
    val offeredQuantity: Int,
    val requestedProductName: String,
    val requestedQuantity: Int,
    val cashAdjustmentAmount: Double,
    val cashAdjustmentDirection: String,
    val status: String,
    val flaggedForReview: Boolean,
    val flagReason: String,
    val disputeStatus: String,
    val disputeResolution: String,
    val createdAt: String = "",
    val adminNotes: List<AdminBarterNote> = emptyList()
)

data class AdminDistrictMetric(
    val district: String,
    val count: Int
)

data class AdminCategoryMetric(
    val category: String,
    val listedCount: Int,
    val unitsSold: Int
)

data class AdminTopProductMetric(
    val productId: String,
    val productName: String,
    val category: String,
    val unitsSold: Int,
    val revenue: Double
)

data class AdminAnalyticsReport(
    val range: String = "30d",
    val monthlyRegistrations: List<AdminMonthlyActivityPoint> = emptyList(),
    val districtUsers: List<AdminDistrictMetric> = emptyList(),
    val districtSellers: List<AdminDistrictMetric> = emptyList(),
    val popularCategories: List<AdminCategoryMetric> = emptyList(),
    val bestSellingProducts: List<AdminTopProductMetric> = emptyList(),
    val totalOrderTrendCount: Int = 0,
    val totalBarterTrendCount: Int = 0
)

data class AdminPagination(
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val totalPages: Int = 1
)
