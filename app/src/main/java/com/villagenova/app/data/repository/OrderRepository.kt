package com.villagenova.app.data.repository

import com.villagenova.app.data.model.AppNotification
import com.villagenova.app.data.model.CartItem
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.PaymentMethod
import com.villagenova.app.data.model.PaymentTransaction
import com.villagenova.app.data.model.ShippingAddress
import com.villagenova.app.data.remote.ApiErrorParser
import com.villagenova.app.data.remote.CancelOrderRequest
import com.villagenova.app.data.remote.CreateOrderRequest
import com.villagenova.app.data.remote.OrderItemRequest
import com.villagenova.app.data.remote.PaymentStatusRequest
import com.villagenova.app.data.remote.PaymentTransactionRequest
import com.villagenova.app.data.remote.ShippingAddressDto
import com.villagenova.app.data.remote.UpdateOrderStatusRequest
import com.villagenova.app.data.remote.VillageNovaApiService

/**
 * Repository contract for customer checkout, order history, seller incoming orders,
 * and in-app order notifications.
 */
interface OrderRepository {
    suspend fun placeOrder(
        items: List<CartItem>,
        shippingAddress: ShippingAddress,
        paymentMethod: PaymentMethod,
        idempotencyKey: String
    ): Result<List<Order>>

    suspend fun getMyOrders(statusFilter: OrderStatus? = null): Result<List<Order>>
    suspend fun getSellerOrders(statusFilter: OrderStatus? = null): Result<List<Order>>
    suspend fun getOrderById(orderId: String): Result<Order>
    suspend fun updateSellerOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        note: String? = null
    ): Result<Order>

    suspend fun cancelOrder(orderId: String, reason: String? = null): Result<Order>
    suspend fun createDemoPayment(
        orderIds: List<String>,
        idempotencyKey: String
    ): Result<PaymentTransaction>
    suspend fun completeDemoPayment(transactionId: String): Result<PaymentTransaction>
    suspend fun failDemoPayment(transactionId: String): Result<PaymentTransaction>
    suspend fun getMyPaymentTransactions(): Result<List<PaymentTransaction>>
    suspend fun markCodCollected(orderId: String): Result<Order>
    suspend fun getNotifications(): Result<Pair<List<AppNotification>, Int>>
    suspend fun markNotificationRead(notificationId: String): Result<Unit>
    suspend fun markAllNotificationsRead(): Result<Unit>
}

/**
 * Retrofit-backed [OrderRepository] connecting directly to MongoDB order & notification APIs.
 */
class RemoteOrderRepository(
    private val apiService: VillageNovaApiService
) : OrderRepository {

    override suspend fun placeOrder(
        items: List<CartItem>,
        shippingAddress: ShippingAddress,
        paymentMethod: PaymentMethod,
        idempotencyKey: String
    ): Result<List<Order>> {
        return try {
            val request = CreateOrderRequest(
                items = items.map { OrderItemRequest(it.product.id, it.quantity) },
                shippingAddress = ShippingAddressDto(
                    fullName = shippingAddress.fullName.trim(),
                    mobileNumber = shippingAddress.mobileNumber.trim(),
                    houseName = shippingAddress.houseName.trim(),
                    village = shippingAddress.village.trim(),
                    district = shippingAddress.district.trim(),
                    pinCode = shippingAddress.pinCode.trim(),
                    latitude = shippingAddress.latitude,
                    longitude = shippingAddress.longitude
                ),
                paymentMethod = paymentMethod.name,
                idempotencyKey = idempotencyKey
            )
            val response = apiService.placeOrder(request)
            val orders = response.data?.orders?.map { it.toOrder() }
                ?: return Result.failure(
                    IllegalStateException(response.message ?: "Unable to place order.")
                )
            Result.success(orders)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, "Unable to place order.")))
        }
    }

    override suspend fun getMyOrders(statusFilter: OrderStatus?): Result<List<Order>> {
        return try {
            val response = apiService.getMyOrders(statusFilter?.name)
            val orders = response.data?.orders?.map { it.toOrder() }.orEmpty()
            Result.success(orders)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, "Unable to load orders.")))
        }
    }

    override suspend fun getSellerOrders(statusFilter: OrderStatus?): Result<List<Order>> {
        return try {
            val response = apiService.getSellerOrders(statusFilter?.name)
            val orders = response.data?.orders?.map { it.toOrder() }.orEmpty()
            Result.success(orders)
        } catch (t: Throwable) {
            Result.failure(
                Exception(ApiErrorParser.extractMessage(t, "Unable to load incoming orders."))
            )
        }
    }

    override suspend fun getOrderById(orderId: String): Result<Order> {
        return try {
            val response = apiService.getOrderById(orderId)
            val order = response.data?.order?.toOrder()
                ?: return Result.failure(NoSuchElementException("Order not found."))
            Result.success(order)
        } catch (t: Throwable) {
            Result.failure(
                Exception(ApiErrorParser.extractMessage(t, "Unable to load order details."))
            )
        }
    }

    override suspend fun updateSellerOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        note: String?
    ): Result<Order> {
        return try {
            val response = apiService.updateOrderStatus(
                orderId,
                UpdateOrderStatusRequest(orderStatus = newStatus.name, note = note)
            )
            val updated = response.data?.order?.toOrder()
                ?: return Result.failure(IllegalStateException("Order update failed."))
            Result.success(updated)
        } catch (t: Throwable) {
            Result.failure(
                Exception(ApiErrorParser.extractMessage(t, "Unable to update order status."))
            )
        }
    }

    override suspend fun cancelOrder(orderId: String, reason: String?): Result<Order> {
        return try {
            val response = apiService.cancelOrder(orderId, CancelOrderRequest(reason))
            val updated = response.data?.order?.toOrder()
                ?: return Result.failure(IllegalStateException("Order cancellation failed."))
            Result.success(updated)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, "Unable to cancel order.")))
        }
    }

    override suspend fun createDemoPayment(
        orderIds: List<String>,
        idempotencyKey: String
    ): Result<PaymentTransaction> = paymentCall("Unable to create demo payment.") {
        apiService.createDemoPayment(
            PaymentTransactionRequest(orderIds, idempotencyKey)
        ).data?.transaction?.toPaymentTransaction()
            ?: throw IllegalStateException("Demo payment response was empty.")
    }

    override suspend fun completeDemoPayment(
        transactionId: String
    ): Result<PaymentTransaction> = paymentCall("Unable to complete demo payment.") {
        apiService.completeDemoPayment(PaymentStatusRequest(transactionId))
            .data?.transaction?.toPaymentTransaction()
            ?: throw IllegalStateException("Demo payment response was empty.")
    }

    override suspend fun failDemoPayment(
        transactionId: String
    ): Result<PaymentTransaction> = paymentCall("Unable to fail demo payment.") {
        apiService.failDemoPayment(PaymentStatusRequest(transactionId))
            .data?.transaction?.toPaymentTransaction()
            ?: throw IllegalStateException("Demo payment response was empty.")
    }

    override suspend fun getMyPaymentTransactions(): Result<List<PaymentTransaction>> =
        paymentCall("Unable to load payment history.") {
            apiService.getMyPaymentTransactions().data?.transactions
                ?.map { it.toPaymentTransaction() }.orEmpty()
        }

    override suspend fun markCodCollected(orderId: String): Result<Order> =
        paymentCall("Unable to update COD payment.") {
            apiService.markCodCollected(orderId).data?.order?.toOrder()
                ?: throw IllegalStateException("COD payment response was empty.")
        }

    private suspend fun <T> paymentCall(fallback: String, block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, fallback)))
        }

    override suspend fun getNotifications(): Result<Pair<List<AppNotification>, Int>> {
        return try {
            val response = apiService.getNotifications()
            val data = response.data
            val list = data?.notifications?.map { it.toNotification() }.orEmpty()
            val unread = data?.unreadCount ?: list.count { !it.isRead }
            Result.success(list to unread)
        } catch (t: Throwable) {
            Result.failure(
                Exception(ApiErrorParser.extractMessage(t, "Unable to load notifications."))
            )
        }
    }

    override suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        return try {
            apiService.markNotificationRead(notificationId)
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t)))
        }
    }

    override suspend fun markAllNotificationsRead(): Result<Unit> {
        return try {
            apiService.markAllNotificationsRead()
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t)))
        }
    }
}
