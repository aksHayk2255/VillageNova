package com.villagenova.app.data.model

enum class BarterRequestStatus(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    REJECTED("Rejected"),
    COUNTER_OFFERED("Counter-Offered"),
    CANCELLED("Cancelled"),
    COMPLETED("Completed")
}

enum class CashAdjustmentDirection(val label: String) {
    NONE("No Cash Adjustment"),
    REQUESTER_PAYS("Requester Pays Cash"),
    RECEIVER_PAYS("Owner Pays Cash")
}

enum class BarterCoordinationMethod(val label: String) {
    UNDECIDED("Not Decided"),
    PICKUP("Seller Pickup"),
    LOCAL_MEETUP("Village Meetup"),
    DELIVERY("Local Delivery")
}

data class BarterCashAdjustment(
    val amount: Double = 0.0,
    val direction: CashAdjustmentDirection = CashAdjustmentDirection.NONE
)

data class BarterPartySummary(
    val id: String = "",
    val fullName: String = "Community Member",
    val village: String = "",
    val district: String = ""
)

data class BarterProductSummary(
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
)

data class BarterCounterOffer(
    val offeredQuantity: Int = 1,
    val requestedQuantity: Int = 1,
    val cashAdjustment: BarterCashAdjustment = BarterCashAdjustment(),
    val message: String = "",
    val proposedBy: String = "",
    val expiresAt: Long = 0L,
    val status: String = "PENDING"
)

data class BarterOfferHistoryEntry(
    val actorId: String = "",
    val action: String = "",
    val offeredQuantity: Int = 1,
    val requestedQuantity: Int = 1,
    val cashAdjustment: BarterCashAdjustment = BarterCashAdjustment(),
    val message: String = "",
    val expiresAt: Long = 0L,
    val timestamp: Long = 0L
)

data class BarterDeliveryCoordination(
    val method: BarterCoordinationMethod = BarterCoordinationMethod.UNDECIDED,
    val pickupLocation: String = "",
    val notes: String = ""
)

/**
 * Full Barter Exchange Request between a requester and a product owner.
 */
data class BarterRequest(
    val id: String,
    val requesterId: String,
    val requester: BarterPartySummary,
    val receiverId: String,
    val receiver: BarterPartySummary,
    val requestedProductId: String,
    val requestedProduct: BarterProductSummary?,
    val offeredProductId: String,
    val offeredProduct: BarterProductSummary?,
    val requestedQuantity: Int,
    val offeredQuantity: Int,
    val message: String = "",
    val offeredProductDescription: String = "",
    val offeredProductImages: List<String> = emptyList(),
    val cashAdjustment: BarterCashAdjustment = BarterCashAdjustment(),
    val counterOffer: BarterCounterOffer? = null,
    val offerHistory: List<BarterOfferHistoryEntry> = emptyList(),
    val deliveryCoordination: BarterDeliveryCoordination = BarterDeliveryCoordination(),
    val requesterConfirmedCompletion: Boolean = false,
    val receiverConfirmedCompletion: Boolean = false,
    val flaggedForReview: Boolean = false,
    val flagReason: String = "",
    val status: BarterRequestStatus = BarterRequestStatus.PENDING,
    val expiresAt: Long = 0L,
    val completedAt: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)
