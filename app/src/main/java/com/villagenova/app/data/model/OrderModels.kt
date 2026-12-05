package com.villagenova.app.data.model

/**
 * Delivery address captured during Checkout.
 */
data class ShippingAddress(
    val fullName: String,
    val mobileNumber: String,
    val houseName: String,
    val village: String,
    val district: String,
    val pinCode: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)

enum class PaymentMethod(val label: String) {
    COD("Cash on Delivery"),
    ONLINE("Online Payment")
}

enum class PaymentStatus(val label: String) {
    PENDING("Pending"),
    SUCCESS("Paid"),
    PAID("Paid"),
    FAILED("Failed"),
    COD_PENDING("Pay on Delivery"),
    PENDING_GATEWAY("Awaiting Payment")
}

data class OrderItem(
    val productId: String,
    val productName: String,
    val productImage: String,
    val sellerId: String,
    val quantity: Int,
    val unitPrice: Double,
    val totalPrice: Double,
    val sellerLocation: String = ""
)

data class OrderTimelineStep(
    val status: OrderStatus,
    val note: String,
    val timestamp: Long
)

/**
 * Seller-specific order (linked via [checkoutGroupId] for multi-seller checkouts).
 */
data class Order(
    val id: String,
    val orderNumber: String,
    val checkoutGroupId: String,
    val customerId: String,
    val customerName: String,
    val sellerId: String,
    val sellerName: String,
    val items: List<OrderItem>,
    val shippingAddress: ShippingAddress,
    val subtotal: Double,
    val deliveryCharge: Double,
    val totalAmount: Double,
    val paymentMethod: PaymentMethod,
    val paymentStatus: PaymentStatus,
    val orderStatus: OrderStatus,
    val statusHistory: List<OrderTimelineStep> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isCancellableByCustomer: Boolean
        get() = orderStatus == OrderStatus.PENDING || orderStatus == OrderStatus.CONFIRMED

    val summaryTitle: String
        get() = if (items.size <= 1) {
            items.firstOrNull()?.productName ?: orderNumber
        } else {
            "${items.first().productName} + ${items.size - 1} more"
        }

}

data class PaymentTransaction(
    val id: String,
    val transactionReference: String,
    val checkoutGroupId: String,
    val orderIds: List<String>,
    val paymentMethod: PaymentMethod,
    val status: PaymentStatus,
    val amount: Double,
    val attemptNumber: Int,
    val createdAt: Long,
    val completedAt: Long? = null
)

data class AppNotification(
    val id: String,
    val orderId: String = "",
    val orderNumber: String = "",
    val barterRequestId: String = "",
    val type: String,
    val title: String,
    val message: String,
    val isRead: Boolean,
    val createdAt: Long
)
