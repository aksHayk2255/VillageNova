package com.villagenova.app.data.remote

import com.google.gson.annotations.SerializedName
import com.villagenova.app.data.model.AiChatResponse
import com.villagenova.app.data.model.AiImageAssessment
import com.villagenova.app.data.model.AiRecommendationSection
import com.villagenova.app.data.model.AiRecommendationsResult
import com.villagenova.app.data.model.AppNotification
import com.villagenova.app.data.model.BarterCashAdjustment
import com.villagenova.app.data.model.BarterCoordinationMethod
import com.villagenova.app.data.model.BarterCounterOffer
import com.villagenova.app.data.model.BarterDeliveryCoordination
import com.villagenova.app.data.model.BarterOfferHistoryEntry
import com.villagenova.app.data.model.BarterPartySummary
import com.villagenova.app.data.model.BarterProductSummary
import com.villagenova.app.data.model.BarterRequest
import com.villagenova.app.data.model.BarterRequestStatus
import com.villagenova.app.data.model.CashAdjustmentDirection
import com.villagenova.app.data.model.GeneratedProductDescription
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderItem
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.OrderTimelineStep
import com.villagenova.app.data.model.PaymentMethod
import com.villagenova.app.data.model.PaymentStatus
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.model.ShippingAddress
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import java.time.Instant

/**
 * Standard JSON envelope returned by the VillageNova Express backend.
 */
data class ApiResponse<T>(
    val success: Boolean = false,
    val message: String? = null,
    val data: T? = null,
    val details: List<String>? = null
)

data class AuthPayloadDto(
    val token: String,
    val user: UserDto
)

data class UserWrapperDto(
    val user: UserDto
)

data class UserDto(
    val id: String,
    val fullName: String,
    val email: String? = null,
    val mobileNumber: String? = null,
    val village: String = "",
    val district: String = "",
    val role: String = "CUSTOMER",
    val profileImage: String? = null,
    val isActive: Boolean = true,
    val createdAt: String? = null
) {
    fun toUserProfile(): UserProfile {
        val parsedRole = UserRole.entries.firstOrNull {
            it.name.equals(role, ignoreCase = true)
        } ?: UserRole.CUSTOMER
        val parsedCreatedAt = createdAt?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: System.currentTimeMillis()

        return UserProfile(
            id = id,
            fullName = fullName,
            email = email.orEmpty(),
            mobileNumber = mobileNumber.orEmpty(),
            village = village,
            district = district,
            role = parsedRole,
            createdAt = parsedCreatedAt
        )
    }
}

data class RegisterRequest(
    val fullName: String,
    val identifier: String,
    val village: String,
    val district: String,
    val password: String,
    val role: String
)

data class LoginRequest(
    val identifier: String,
    val password: String
)

data class AvailabilityRequest(
    val listingStatus: String
)

data class StockRequest(
    val quantity: Int
)

data class PaginationDto(
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val totalPages: Int = 1
)

data class ProductListDataDto(
    val products: List<ProductDto> = emptyList(),
    val pagination: PaginationDto? = null
)

data class SellerProductsDataDto(
    val products: List<ProductDto> = emptyList()
)

data class ProductWrapperDto(
    val product: ProductDto
)

data class ProductDto(
    val id: String? = null,
    val sellerId: String? = null,
    val sellerName: String? = null,
    val sellerLocation: String? = null,
    val sellerDistrict: String? = null,
    val name: String? = null,
    val description: String? = null,
    val category: String? = null,
    val price: Double = 0.0,
    val quantity: Int = 0,
    val unit: String? = null,
    val images: List<String>? = null,
    val location: String? = null,
    val district: String? = null,
    val barterAvailable: Boolean = false,
    val barterPreferences: String? = null,
    val barterPreferredCategories: List<String>? = null,
    val barterPreferredItems: String? = null,
    val barterPartialCashAllowed: Boolean = true,
    val rating: Double = 4.8,
    val reviewCount: Int = 0,
    val listingStatus: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    fun toProduct(): Product {
        val statusName = listingStatus?.takeIf { it.isNotBlank() } ?: "PUBLISHED"
        val status = ListingStatus.entries.firstOrNull {
            it.name.equals(statusName, ignoreCase = true)
        } ?: ListingStatus.PUBLISHED
        val createdMillis = createdAt?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: 0L
        val updatedMillis = updatedAt?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: createdMillis
        val resolvedLocation = sellerLocation?.takeIf { it.isNotBlank() }
            ?: location?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedDistrict = sellerDistrict?.takeIf { it.isNotBlank() }
            ?: district?.takeIf { it.isNotBlank() }
            ?: resolvedLocation
        val safeImages = images.orEmpty()
        val safeCategory = category?.takeIf { it.isNotBlank() } ?: "Other"

        return Product(
            id = id.orEmpty(),
            sellerId = sellerId.orEmpty(),
            name = name.orEmpty(),
            description = description.orEmpty(),
            price = price,
            unit = unit?.takeIf { it.isNotBlank() } ?: "piece",
            imageUrl = safeImages.firstOrNull(),
            imagePaths = safeImages,
            categoryId = SellerCatalogOptions.categoryToId(safeCategory),
            category = safeCategory,
            categoryIconKey = SellerCatalogOptions.categoryToIconKey(safeCategory),
            sellerName = sellerName?.takeIf { it.isNotBlank() } ?: "Village Producer",
            sellerLocation = resolvedLocation,
            sellerDistrict = resolvedDistrict,
            rating = rating,
            reviewCount = reviewCount,
            stock = quantity,
            barterAvailable = barterAvailable,
            barterPreference = barterPreferences?.takeIf { it.isNotBlank() },
            barterPreferredCategories = barterPreferredCategories.orEmpty(),
            barterPreferredItems = barterPreferredItems?.takeIf { it.isNotBlank() },
            barterPartialCashAllowed = barterPartialCashAllowed,
            badge = if (status == ListingStatus.DRAFT) "Draft" else null,
            isCommunityPick = rating >= 4.7,
            listingStatus = status,
            createdAt = createdMillis,
            updatedAt = updatedMillis
        )
    }
}

data class HealthResponseDto(
    val success: Boolean,
    val message: String,
    @SerializedName("status")
    val status: String? = null
)

// Order & Notification DTOs
data class OrderItemRequest(
    val productId: String,
    val quantity: Int
)

data class ShippingAddressDto(
    val fullName: String,
    val mobileNumber: String,
    val houseName: String,
    val village: String,
    val district: String,
    val pinCode: String,
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    fun toShippingAddress(): ShippingAddress = ShippingAddress(
        fullName = fullName,
        mobileNumber = mobileNumber,
        houseName = houseName,
        village = village,
        district = district,
        pinCode = pinCode,
        latitude = latitude,
        longitude = longitude
    )
}

data class CreateOrderRequest(
    val items: List<OrderItemRequest>,
    val shippingAddress: ShippingAddressDto,
    val paymentMethod: String,
    val idempotencyKey: String? = null
)

data class UpdateOrderStatusRequest(
    val orderStatus: String,
    val note: String? = null
)

data class CancelOrderRequest(
    val reason: String? = null
)

data class OrderItemDto(
    val productId: String,
    val productName: String,
    val productImage: String = "",
    val sellerLocation: String = "",
    val sellerId: String = "",
    val quantity: Int,
    val unitPrice: Double,
    val totalPrice: Double
) {
    fun toOrderItem(): OrderItem = OrderItem(
        productId = productId,
        productName = productName,
        productImage = productImage,
        sellerLocation = sellerLocation,
        sellerId = sellerId,
        quantity = quantity,
        unitPrice = unitPrice,
        totalPrice = totalPrice
    )
}

data class OrderTimelineStepDto(
    val status: String,
    val note: String = "",
    val timestamp: String? = null
) {
    fun toTimelineStep(): OrderTimelineStep {
        val parsedStatus = OrderStatus.entries.firstOrNull {
            it.name.equals(status, ignoreCase = true)
        } ?: OrderStatus.PENDING
        val millis = timestamp?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: 0L
        return OrderTimelineStep(status = parsedStatus, note = note, timestamp = millis)
    }
}

data class OrderDto(
    val id: String,
    val orderNumber: String,
    val checkoutGroupId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val items: List<OrderItemDto> = emptyList(),
    val shippingAddress: ShippingAddressDto,
    val subtotal: Double,
    val deliveryCharge: Double,
    val totalAmount: Double,
    val paymentMethod: String = "COD",
    val paymentStatus: String = "PENDING",
    val orderStatus: String = "PENDING",
    val statusHistory: List<OrderTimelineStepDto> = emptyList(),
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    fun toOrder(): Order {
        val parsedMethod = PaymentMethod.entries.firstOrNull {
            it.name.equals(paymentMethod, ignoreCase = true)
        } ?: PaymentMethod.COD
        val parsedPaymentStatus = PaymentStatus.entries.firstOrNull {
            it.name.equals(paymentStatus, ignoreCase = true)
        } ?: PaymentStatus.PENDING
        val parsedOrderStatus = OrderStatus.entries.firstOrNull {
            it.name.equals(orderStatus, ignoreCase = true)
        } ?: OrderStatus.PENDING
        val createdMillis = createdAt?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: 0L
        val updatedMillis = updatedAt?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: createdMillis

        return Order(
            id = id,
            orderNumber = orderNumber,
            checkoutGroupId = checkoutGroupId,
            customerId = customerId,
            customerName = customerName,
            sellerId = sellerId,
            sellerName = sellerName,
            items = items.map { it.toOrderItem() },
            shippingAddress = shippingAddress.toShippingAddress(),
            subtotal = subtotal,
            deliveryCharge = deliveryCharge,
            totalAmount = totalAmount,
            paymentMethod = parsedMethod,
            paymentStatus = parsedPaymentStatus,
            orderStatus = parsedOrderStatus,
            statusHistory = statusHistory.map { it.toTimelineStep() },
            createdAt = createdMillis,
            updatedAt = updatedMillis
        )
    }
}

data class PaymentTransactionDto(
    val id: String,
    val transactionReference: String,
    val checkoutGroupId: String,
    val orderIds: List<String> = emptyList(),
    val paymentMethod: String,
    val status: String,
    val amount: Double,
    val attemptNumber: Int = 1,
    val createdAt: String? = null,
    val completedAt: String? = null
) {
    fun toPaymentTransaction(): com.villagenova.app.data.model.PaymentTransaction {
        fun parseDate(value: String?) = value?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        }
        val method = PaymentMethod.entries.firstOrNull {
            it.name.equals(paymentMethod, ignoreCase = true)
        } ?: PaymentMethod.COD
        val paymentStatus = PaymentStatus.entries.firstOrNull {
            it.name.equals(status, ignoreCase = true)
        } ?: PaymentStatus.PENDING
        return com.villagenova.app.data.model.PaymentTransaction(
            id = id,
            transactionReference = transactionReference,
            checkoutGroupId = checkoutGroupId,
            orderIds = orderIds,
            paymentMethod = method,
            status = paymentStatus,
            amount = amount,
            attemptNumber = attemptNumber,
            createdAt = parseDate(createdAt) ?: 0L,
            completedAt = parseDate(completedAt)
        )
    }
}

data class PaymentTransactionRequest(
    val orderIds: List<String>,
    val idempotencyKey: String
)

data class PaymentStatusRequest(val transactionId: String)

data class PaymentTransactionWrapperDto(val transaction: PaymentTransactionDto)
data class PaymentTransactionsListDto(val transactions: List<PaymentTransactionDto> = emptyList())
data class PaymentTransactionResultDto(
    val transaction: PaymentTransactionDto,
    val demo: Boolean = true
)
data class CodCollectedDataDto(
    val order: OrderDto,
    val transaction: PaymentTransactionDto
)

data class CreateOrdersDataDto(
    val checkoutGroupId: String = "",
    val orders: List<OrderDto> = emptyList(),
    val duplicatePrevented: Boolean = false
)

data class OrdersListDataDto(
    val orders: List<OrderDto> = emptyList()
)

data class OrderWrapperDto(
    val order: OrderDto
)

data class NotificationDto(
    val id: String,
    val orderId: String = "",
    val orderNumber: String = "",
    val barterRequestId: String = "",
    val productId: String = "",
    val targetUserId: String = "",
    val riskFlagId: String = "",
    val type: String = "",
    val title: String = "",
    val message: String = "",
    val isRead: Boolean = false,
    val createdAt: String? = null
) {
    fun toNotification(): AppNotification {
        val millis = createdAt?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: 0L
        return AppNotification(
            id = id,
            orderId = orderId,
            orderNumber = orderNumber,
            barterRequestId = barterRequestId,
            type = type,
            title = title,
            message = message,
            isRead = isRead,
            createdAt = millis
        )
    }
}

data class NotificationsDataDto(
    val notifications: List<NotificationDto> = emptyList(),
    val unreadCount: Int = 0
)

data class NotificationWrapperDto(
    val notification: NotificationDto
)

// AI Integration DTOs (Phase 8)

data class AiDescriptionRequest(
    val name: String,
    val category: String = "",
    val basicDetails: String = "",
    val materialsOrIngredients: String = "",
    val originLocation: String = "",
    val specialCharacteristics: String = ""
)

data class AiDescriptionDataDto(
    val attractiveTitle: String = "",
    val shortDescription: String = "",
    val detailedDescription: String = "",
    val keyHighlights: List<String> = emptyList(),
    val suggestedTags: List<String> = emptyList(),
    val sellerProvidedFactsUsed: List<String> = emptyList(),
    val aiDisclaimer: String = ""
) {
    fun toDomain(): GeneratedProductDescription = GeneratedProductDescription(
        attractiveTitle = attractiveTitle,
        shortDescription = shortDescription,
        detailedDescription = detailedDescription,
        keyHighlights = keyHighlights,
        suggestedTags = suggestedTags,
        sellerProvidedFactsUsed = sellerProvidedFactsUsed,
        aiDisclaimer = aiDisclaimer
    )
}

data class AiChatHistoryTurnDto(
    val role: String,
    val text: String
)

data class AiChatRequest(
    val message: String,
    val history: List<AiChatHistoryTurnDto> = emptyList(),
    val targetLanguage: String = "en"
)

data class AiTranslateRequest(
    val text: String,
    val targetLanguage: String
)

data class AiTranslateDataDto(
    val originalText: String = "",
    val translatedText: String = "",
    val targetLanguage: String = "en",
    val aiGenerated: Boolean = true,
    val disclaimer: String = ""
)

data class AiChatDataDto(
    val reply: String? = null,
    val matchedProducts: List<ProductDto>? = null,
    val suggestedPrompts: List<String>? = null,
    val disclaimer: String? = null
) {
    fun toDomain(): AiChatResponse = AiChatResponse(
        reply = reply.orEmpty(),
        matchedProducts = matchedProducts.orEmpty().map { it.toProduct() },
        suggestedPrompts = suggestedPrompts.orEmpty(),
        disclaimer = disclaimer.orEmpty()
    )
}

data class AiRecommendationSectionDto(
    val key: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val products: List<ProductDto>? = null
) {
    fun toDomain(): AiRecommendationSection = AiRecommendationSection(
        key = key.orEmpty(),
        title = title.orEmpty(),
        subtitle = subtitle.orEmpty(),
        products = products.orEmpty().map { it.toProduct() }
    )
}

data class AiRecommendationsDataDto(
    val sections: List<AiRecommendationSectionDto>? = null,
    val personalized: Boolean = false,
    val fallbackUsed: Boolean = true
) {
    fun toDomain(): AiRecommendationsResult = AiRecommendationsResult(
        sections = sections.orEmpty().map { it.toDomain() },
        personalized = personalized,
        fallbackUsed = fallbackUsed
    )
}

data class SellerProductSalesDto(
    val productId: String = "",
    val productName: String = "",
    val category: String = "",
    val quantitySold: Int = 0,
    val revenue: Double = 0.0
)

data class SellerCategorySalesDto(
    val category: String = "",
    val quantitySold: Int = 0
)

data class SellerForecastDto(
    val productId: String = "",
    val productName: String = "",
    val category: String = "",
    val currentStock: Int = 0,
    val unit: String = "",
    val quantitySold: Int = 0,
    val sufficientData: Boolean = false,
    val observationDays: Int = 0,
    val estimated7DayDemand: Double? = null,
    val estimated30DayDemand: Double? = null,
    val trend: String = "INSUFFICIENT_DATA",
    val recommendation: String = ""
)

data class SellerAnalyticsOverviewDto(
    val totalProductsSold: Int = 0,
    val totalRevenue: Double = 0.0,
    val bestSellingProducts: List<SellerProductSalesDto> = emptyList(),
    val popularCategories: List<SellerCategorySalesDto> = emptyList(),
    val orderFrequency: SellerOrderFrequencyDto = SellerOrderFrequencyDto(),
    val forecasts: List<SellerForecastDto> = emptyList(),
    val seasonalPatterns: String = "",
    val forecastDisclaimer: String = ""
)

data class SellerDemandForecastDto(
    val forecasts: List<SellerForecastDto> = emptyList(),
    val sufficientData: Boolean = false,
    val disclaimer: String = ""
)

data class SellerStockRecommendationDto(
    val productId: String = "",
    val productName: String = "",
    val currentStock: Int = 0,
    val unit: String = "",
    val estimated7DayDemand: Double? = null,
    val sufficientData: Boolean = false,
    val recommendation: String = ""
)

data class SellerStockRecommendationsDto(
    val recommendations: List<SellerStockRecommendationDto> = emptyList(),
    val sufficientData: Boolean = false,
    val disclaimer: String = ""
)

data class SellerOrderFrequencyDto(
    val qualifyingOrders: Int = 0,
    val activeSalesDays: Int = 0
)

data class SellerAiRecommendationsDto(
    val recommendations: List<String> = emptyList(),
    val disclaimer: String = ""
)

data class RiskFlagDto(
    val id: String = "",
    val type: String = "",
    val score: Int = 0,
    val risk: String = "LOW",
    val reason: String = "",
    val userId: RiskUserDto? = null,
    val productId: RiskProductDto? = null,
    val orderId: RiskOrderDto? = null,
    val barterRequestId: String? = null,
    val status: String = "OPEN",
    val reviewedBy: String? = null,
    val reviewedAt: String? = null,
    val createdAt: String? = null,
    val auditTrail: List<RiskAuditEntryDto> = emptyList()
)

data class RiskUserDto(
    val id: String = "",
    val fullName: String = "",
    val role: String = ""
)

data class RiskProductDto(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val price: Double = 0.0
)

data class RiskOrderDto(
    val id: String = "",
    val orderNumber: String = "",
    val orderStatus: String = ""
)

data class RiskAuditEntryDto(
    val actorId: String = "",
    val action: String = "",
    val note: String = "",
    val timestamp: String? = null
)

data class RiskFlagsDataDto(val flags: List<RiskFlagDto> = emptyList())
data class RiskFlagWrapperDto(val flag: RiskFlagDto)
data class RiskFlagReviewRequest(val note: String = "")

data class AiImageAssessmentDataDto(
    val summary: String = "",
    val visibleObservations: List<String> = emptyList(),
    val possibleConcerns: List<String> = emptyList(),
    val imageQualityFeedback: List<String> = emptyList(),
    val disclaimer: String = ""
) {
    fun toDomain(): AiImageAssessment = AiImageAssessment(
        summary = summary,
        visibleObservations = visibleObservations,
        possibleConcerns = possibleConcerns,
        imageQualityFeedback = imageQualityFeedback,
        disclaimer = disclaimer
    )
}

// Barter & Goods Exchange DTOs (Phase 9)

data class BarterCashAdjustmentDto(
    val amount: Double = 0.0,
    val direction: String = "NONE"
) {
    fun toDomain(): BarterCashAdjustment = BarterCashAdjustment(
        amount = amount,
        direction = CashAdjustmentDirection.entries.firstOrNull {
            it.name.equals(direction, ignoreCase = true)
        } ?: CashAdjustmentDirection.NONE
    )
}

data class BarterPartySummaryDto(
    val id: String = "",
    val fullName: String = "Community Member",
    val village: String = "",
    val district: String = ""
) {
    fun toDomain(): BarterPartySummary = BarterPartySummary(
        id = id,
        fullName = fullName,
        village = village,
        district = district
    )
}

data class BarterProductSummaryDto(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val price: Double = 0.0,
    val unit: String = "Piece",
    val quantity: Int = 0,
    val images: List<String> = emptyList(),
    val location: String = "",
    val barterAvailable: Boolean = false,
    val barterPreferences: String = "",
    val barterPreferredCategories: List<String> = emptyList(),
    val barterPreferredItems: String = "",
    val barterPartialCashAllowed: Boolean = true
) {
    fun toDomain(): BarterProductSummary = BarterProductSummary(
        id = id,
        name = name,
        category = category,
        price = price,
        unit = unit,
        quantity = quantity,
        images = images,
        location = location,
        barterAvailable = barterAvailable,
        barterPreferences = barterPreferences,
        barterPreferredCategories = barterPreferredCategories,
        barterPreferredItems = barterPreferredItems,
        barterPartialCashAllowed = barterPartialCashAllowed
    )
}

data class BarterCounterOfferDto(
    val offeredQuantity: Int = 1,
    val requestedQuantity: Int = 1,
    val cashAdjustment: BarterCashAdjustmentDto? = null,
    val message: String = "",
    val proposedBy: String = "",
    val expiresAt: String? = null,
    val status: String = "PENDING"
) {
    fun toDomain(): BarterCounterOffer = BarterCounterOffer(
        offeredQuantity = offeredQuantity,
        requestedQuantity = requestedQuantity,
        cashAdjustment = cashAdjustment?.toDomain() ?: BarterCashAdjustment(),
        message = message,
        proposedBy = proposedBy,
        expiresAt = expiresAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L,
        status = status
    )
}

data class BarterOfferHistoryEntryDto(
    val actorId: String = "",
    val action: String = "",
    val offeredQuantity: Int = 1,
    val requestedQuantity: Int = 1,
    val cashAdjustment: BarterCashAdjustmentDto? = null,
    val message: String = "",
    val expiresAt: String? = null,
    val timestamp: String? = null
) {
    fun toDomain(): BarterOfferHistoryEntry = BarterOfferHistoryEntry(
        actorId = actorId,
        action = action,
        offeredQuantity = offeredQuantity,
        requestedQuantity = requestedQuantity,
        cashAdjustment = cashAdjustment?.toDomain() ?: BarterCashAdjustment(),
        message = message,
        expiresAt = expiresAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L,
        timestamp = timestamp?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L
    )
}

data class BarterDeliveryCoordinationDto(
    val method: String = "UNDECIDED",
    val pickupLocation: String = "",
    val notes: String = ""
) {
    fun toDomain(): BarterDeliveryCoordination = BarterDeliveryCoordination(
        method = BarterCoordinationMethod.entries.firstOrNull {
            it.name.equals(method, ignoreCase = true)
        } ?: BarterCoordinationMethod.UNDECIDED,
        pickupLocation = pickupLocation,
        notes = notes
    )
}

data class BarterRequestDto(
    val id: String,
    val requesterId: String = "",
    val requester: BarterPartySummaryDto? = null,
    val receiverId: String = "",
    val receiver: BarterPartySummaryDto? = null,
    val requestedProductId: String = "",
    val requestedProduct: BarterProductSummaryDto? = null,
    val offeredProductId: String = "",
    val offeredProduct: BarterProductSummaryDto? = null,
    val requestedQuantity: Int = 1,
    val offeredQuantity: Int = 1,
    val message: String = "",
    val offeredProductDescription: String = "",
    val offeredProductImages: List<String> = emptyList(),
    val cashAdjustment: BarterCashAdjustmentDto? = null,
    val counterOffer: BarterCounterOfferDto? = null,
    val offerHistory: List<BarterOfferHistoryEntryDto> = emptyList(),
    val deliveryCoordination: BarterDeliveryCoordinationDto? = null,
    val requesterConfirmedCompletion: Boolean = false,
    val receiverConfirmedCompletion: Boolean = false,
    val flaggedForReview: Boolean = false,
    val flagReason: String = "",
    val status: String = "PENDING",
    val expiresAt: String? = null,
    val completedAt: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    fun toDomain(): BarterRequest {
        fun parseTime(iso: String?): Long =
            iso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L

        return BarterRequest(
            id = id,
            requesterId = requesterId,
            requester = requester?.toDomain() ?: BarterPartySummary(id = requesterId),
            receiverId = receiverId,
            receiver = receiver?.toDomain() ?: BarterPartySummary(id = receiverId),
            requestedProductId = requestedProductId,
            requestedProduct = requestedProduct?.toDomain(),
            offeredProductId = offeredProductId,
            offeredProduct = offeredProduct?.toDomain(),
            requestedQuantity = requestedQuantity,
            offeredQuantity = offeredQuantity,
            message = message,
            offeredProductDescription = offeredProductDescription,
            offeredProductImages = offeredProductImages,
            cashAdjustment = cashAdjustment?.toDomain() ?: BarterCashAdjustment(),
            counterOffer = counterOffer?.toDomain(),
            offerHistory = offerHistory.map { it.toDomain() },
            deliveryCoordination = deliveryCoordination?.toDomain() ?: BarterDeliveryCoordination(),
            requesterConfirmedCompletion = requesterConfirmedCompletion,
            receiverConfirmedCompletion = receiverConfirmedCompletion,
            flaggedForReview = flaggedForReview,
            flagReason = flagReason,
            status = BarterRequestStatus.entries.firstOrNull {
                it.name.equals(status, ignoreCase = true)
            } ?: BarterRequestStatus.PENDING,
            expiresAt = parseTime(expiresAt),
            completedAt = parseTime(completedAt),
            createdAt = parseTime(createdAt),
            updatedAt = parseTime(updatedAt)
        )
    }
}

data class BarterProductsDataDto(
    val products: List<ProductDto> = emptyList()
)

data class BarterRequestWrapperDto(
    val request: BarterRequestDto
)

data class BarterRequestsListDataDto(
    val requests: List<BarterRequestDto> = emptyList()
)

data class CreateMyBarterProductBody(
    val name: String,
    val description: String,
    val category: String,
    val price: Double,
    val quantity: Int,
    val unit: String,
    val location: String
)

data class AcceptBarterRequestBody(
    val confirmed: Boolean = true,
    val note: String = ""
)

data class RejectBarterRequestBody(
    val reason: String = ""
)

data class CancelBarterRequestBody(
    val reason: String = ""
)

data class CounterOfferRequestBody(
    val offeredQuantity: Int,
    val requestedQuantity: Int,
    val cashAdjustmentAmount: Double = 0.0,
    val cashAdjustmentDirection: String = "NONE",
    val message: String = "",
    val expiresInDays: Int = 5
)

data class RespondCounterOfferBody(
    val action: String,
    val confirmed: Boolean = false,
    val note: String = ""
)

data class CoordinateBarterRequestBody(
    val method: String,
    val pickupLocation: String = "",
    val notes: String = ""
)

data class AdminDashboardUserStatsDto(
    val totalUsers: Int = 0,
    val totalCustomers: Int = 0,
    val totalSellers: Int = 0,
    val totalAdmins: Int = 0,
    val activeUsers: Int = 0,
    val suspendedUsers: Int = 0,
    val recentlyRegisteredUsers: Int = 0
)

data class AdminDashboardProductStatsDto(
    val totalProducts: Int = 0,
    val activeProducts: Int = 0,
    val pendingProducts: Int = 0,
    val rejectedProducts: Int = 0,
    val outOfStockProducts: Int = 0,
    val reportedProducts: Int = 0
)

data class AdminDashboardOrderStatsDto(
    val totalOrders: Int = 0,
    val pendingOrders: Int = 0,
    val processingOrders: Int = 0,
    val shippedOrders: Int = 0,
    val deliveredOrders: Int = 0,
    val cancelledOrders: Int = 0,
    val totalOrderValue: Double = 0.0
)

data class AdminDashboardBarterStatsDto(
    val totalRequests: Int = 0,
    val pendingRequests: Int = 0,
    val acceptedRequests: Int = 0,
    val completedExchanges: Int = 0,
    val rejectedRequests: Int = 0,
    val disputedExchanges: Int = 0
)

data class AdminDashboardPaymentStatsDto(
    val demoLabel: String = "DEMO/SIMULATED PAYMENTS",
    val totalSimulatedTransactions: Int = 0,
    val successfulDemoPayments: Int = 0,
    val failedDemoPayments: Int = 0,
    val pendingDemoPayments: Int = 0,
    val codOrders: Int = 0,
    val pendingCodPayments: Int = 0
)

data class AdminDashboardRiskStatsDto(
    val openFlags: Int = 0,
    val escalatedFlags: Int = 0,
    val highRiskFlags: Int = 0
)

data class AdminChartPointDto(
    val label: String = "",
    val count: Int = 0
)

data class AdminMonthlyActivityDto(
    val month: String = "",
    val users: Int = 0,
    val orders: Int = 0,
    val barters: Int = 0,
    val products: Int = 0
)

data class AdminDashboardChartsDto(
    val userRegistrations: List<AdminChartPointDto> = emptyList(),
    val orderActivity: List<AdminChartPointDto> = emptyList(),
    val productCategoryDistribution: List<AdminChartPointDto> = emptyList(),
    val monthlyMarketplaceActivity: List<AdminMonthlyActivityDto> = emptyList(),
    val barterActivityOverview: List<AdminChartPointDto> = emptyList()
)

data class AdminDashboardOverviewDto(
    val range: String = "30d",
    val users: AdminDashboardUserStatsDto = AdminDashboardUserStatsDto(),
    val products: AdminDashboardProductStatsDto = AdminDashboardProductStatsDto(),
    val orders: AdminDashboardOrderStatsDto = AdminDashboardOrderStatsDto(),
    val barter: AdminDashboardBarterStatsDto = AdminDashboardBarterStatsDto(),
    val payments: AdminDashboardPaymentStatsDto = AdminDashboardPaymentStatsDto(),
    val risks: AdminDashboardRiskStatsDto = AdminDashboardRiskStatsDto(),
    val charts: AdminDashboardChartsDto = AdminDashboardChartsDto()
)

data class AdminUserItemDto(
    val id: String = "",
    val fullName: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val village: String = "",
    val district: String = "",
    val role: String = "CUSTOMER",
    val isActive: Boolean = true,
    val suspensionReason: String = "",
    val createdAt: String? = null,
    val openRiskFlagsCount: Int = 0
)

data class AdminUsersListDto(
    val users: List<AdminUserItemDto> = emptyList(),
    val districts: List<String> = emptyList(),
    val pagination: PaginationDto = PaginationDto()
)

data class AdminUserDetailDto(
    val user: AdminUserItemDto = AdminUserItemDto(),
    val sellerListings: List<ProductDto> = emptyList(),
    val customerOrders: List<OrderDto> = emptyList(),
    val sellerOrders: List<OrderDto> = emptyList(),
    val riskFlags: List<RiskFlagDto> = emptyList()
)

data class AdminUserStatusRequest(
    val isActive: Boolean,
    val reason: String = ""
)

data class AdminUserWrapperDto(
    val user: AdminUserItemDto = AdminUserItemDto()
)

data class AdminProductReportDto(
    val id: String = "",
    val reason: String = "",
    val reporterName: String = "",
    val createdAt: String? = null
)

data class AdminModerationEntryDto(
    val actorName: String = "",
    val action: String = "",
    val reason: String = "",
    val timestamp: String? = null
)

data class AdminProductItemDto(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val sellerDistrict: String = "",
    val price: Double = 0.0,
    val quantity: Int = 0,
    val unit: String = "Piece",
    val images: List<String> = emptyList(),
    val listingStatus: String = "PUBLISHED",
    val moderationStatus: String = "APPROVED",
    val moderationReason: String = "",
    val createdAt: String? = null,
    val reportCount: Int = 0,
    val reports: List<AdminProductReportDto> = emptyList(),
    val moderationHistory: List<AdminModerationEntryDto> = emptyList()
)

data class AdminProductsListDto(
    val products: List<AdminProductItemDto> = emptyList(),
    val categories: List<String> = emptyList(),
    val pagination: PaginationDto = PaginationDto()
)

data class AdminProductModerationRequest(
    val reason: String = "",
    val note: String = ""
)

data class AdminProductWrapperDto(
    val product: AdminProductItemDto = AdminProductItemDto()
)

data class AdminOrdersListDto(
    val orders: List<OrderDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto()
)

data class AdminBarterNoteDto(
    val adminName: String = "",
    val note: String = "",
    val timestamp: String? = null
)

data class AdminBarterItemDto(
    val id: String = "",
    val requester: BarterPartySummaryDto? = null,
    val receiver: BarterPartySummaryDto? = null,
    val requestedProduct: BarterProductSummaryDto? = null,
    val offeredProduct: BarterProductSummaryDto? = null,
    val requestedQuantity: Int = 1,
    val offeredQuantity: Int = 1,
    val cashAdjustment: BarterCashAdjustmentDto? = null,
    val status: String = "PENDING",
    val flaggedForReview: Boolean = false,
    val flagReason: String = "",
    val disputeStatus: String = "NONE",
    val disputeResolution: String = "",
    val createdAt: String? = null,
    val adminNotes: List<AdminBarterNoteDto> = emptyList()
)

data class AdminBarterListDto(
    val requests: List<AdminBarterItemDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto()
)

data class AdminBarterWrapperDto(
    val request: AdminBarterItemDto = AdminBarterItemDto()
)

data class AdminBarterNoteRequest(val note: String)
data class AdminBarterResolveRequest(val resolution: String, val clearFlag: Boolean = false)

data class AdminMonthlyRegDto(
    val month: String = "",
    val customers: Int = 0,
    val sellers: Int = 0,
    val total: Int = 0
)

data class AdminDistrictMetricDto(
    val district: String = "",
    val count: Int = 0
)

data class AdminCategoryMetricDto(
    val category: String = "",
    val listedCount: Int = 0,
    val unitsSold: Int = 0
)

data class AdminTopProductMetricDto(
    val productId: String = "",
    val productName: String = "",
    val category: String = "",
    val unitsSold: Int = 0,
    val revenue: Double = 0.0
)

data class AdminTrendPointDto(
    val date: String = "",
    val orders: Int = 0,
    val total: Int = 0,
    val completed: Int = 0
)

data class AdminAnalyticsReportDto(
    val range: String = "30d",
    val monthlyRegistrations: List<AdminMonthlyRegDto> = emptyList(),
    val districtUserDistribution: List<AdminDistrictMetricDto> = emptyList(),
    val districtSellerDistribution: List<AdminDistrictMetricDto> = emptyList(),
    val popularCategories: List<AdminCategoryMetricDto> = emptyList(),
    val bestSellingProducts: List<AdminTopProductMetricDto> = emptyList(),
    val orderTrends: List<AdminTrendPointDto> = emptyList(),
    val barterCompletionTrends: List<AdminTrendPointDto> = emptyList()
)

data class FlagBarterRequestBody(
    val reason: String
)
