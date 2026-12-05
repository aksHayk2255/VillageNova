package com.villagenova.app

import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.AppNotification
import com.villagenova.app.data.model.CartItem
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderItem
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.PaymentMethod
import com.villagenova.app.data.model.PaymentStatus
import com.villagenova.app.data.model.PaymentTransaction
import com.villagenova.app.data.model.ShippingAddress
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.InMemoryCartRepository
import com.villagenova.app.data.repository.OrderRepository
import com.villagenova.app.navigation.VillageNovaRoute
import com.villagenova.app.utils.CheckoutValidator
import com.villagenova.app.utils.DeliveryCoordinates
import com.villagenova.app.utils.DeliveryLocationUtils
import com.villagenova.app.viewmodel.CartViewModel
import com.villagenova.app.viewmodel.CheckoutViewModel
import com.villagenova.app.viewmodel.DemoPaymentViewModel
import com.villagenova.app.viewmodel.NotificationsViewModel
import com.villagenova.app.viewmodel.OrderDetailsViewModel
import com.villagenova.app.viewmodel.OrderHistoryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OrderFlowTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeCustomerAuthRepository : AuthRepository {
        private val _currentUser = MutableStateFlow<UserProfile?>(SeedDataSource.defaultCustomerProfile)
        override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()
        override suspend fun restoreSession(): UserProfile? = _currentUser.value
        override suspend fun getRememberedIdentifier(): String = ""
        override suspend fun isRememberMeEnabled(): Boolean = false
        override suspend fun signIn(identifier: String, password: String, rememberMe: Boolean) =
            Result.success(SeedDataSource.defaultCustomerProfile)
        override suspend fun register(
            fullName: String,
            identifier: String,
            village: String,
            district: String,
            password: String,
            role: UserRole
        ) = Result.success(SeedDataSource.defaultCustomerProfile)
        override suspend fun requestPasswordRecovery(identifier: String) = Result.success("")
        override suspend fun signOut() { _currentUser.value = null }
    }

    private class FakeOrderRepository : OrderRepository {
        val orders = mutableListOf<Order>()
        val transactions = mutableListOf<PaymentTransaction>()
        val notifications = mutableListOf(
            AppNotification(
                id = "notif_1",
                orderId = "ord_1",
                orderNumber = "VN-1001",
                type = "ORDER_PLACED",
                title = "Order Placed",
                message = "Order VN-1001 confirmed.",
                isRead = false,
                createdAt = 1000L
            ),
            AppNotification(
                id = "notif_2",
                orderId = "ord_1",
                orderNumber = "VN-1001",
                type = "ORDER_SHIPPED",
                title = "Order Shipped",
                message = "Order VN-1001 shipped.",
                isRead = false,
                createdAt = 2000L
            )
        )

        override suspend fun placeOrder(
            items: List<CartItem>,
            shippingAddress: ShippingAddress,
            paymentMethod: PaymentMethod,
            idempotencyKey: String
        ): Result<List<Order>> {
            val grouped = items.groupBy { it.product.sellerId.ifBlank { it.product.sellerName } }
            val created = grouped.entries.mapIndexed { idx, (sellerKey, sellerItems) ->
                val subtotal = sellerItems.sumOf { it.subtotal }
                val delivery = if (subtotal >= 500.0) 0.0 else 30.0
                val payStatus = if (paymentMethod == PaymentMethod.ONLINE) {
                    PaymentStatus.PENDING
                } else {
                    PaymentStatus.COD_PENDING
                }
                Order(
                    id = "ord_${orders.size + idx + 1}",
                    orderNumber = "VN-GROUP-${idx + 1}",
                    checkoutGroupId = idempotencyKey,
                    customerId = SeedDataSource.defaultCustomerProfile.id,
                    customerName = shippingAddress.fullName,
                    sellerId = sellerKey,
                    sellerName = sellerItems.first().product.sellerName,
                    items = sellerItems.map {
                        OrderItem(
                            productId = it.product.id,
                            productName = it.product.name,
                            productImage = it.product.imageUrl.orEmpty(),
                            sellerId = sellerKey,
                            quantity = it.quantity,
                            unitPrice = it.product.price,
                            totalPrice = it.subtotal
                        )
                    },
                    shippingAddress = shippingAddress,
                    subtotal = subtotal,
                    deliveryCharge = delivery,
                    totalAmount = subtotal + delivery,
                    paymentMethod = paymentMethod,
                    paymentStatus = payStatus,
                    orderStatus = OrderStatus.PENDING
                )
            }
            orders.addAll(created)
            return Result.success(created)
        }

        override suspend fun getMyOrders(statusFilter: OrderStatus?): Result<List<Order>> {
            val filtered = if (statusFilter == null) orders else orders.filter { it.orderStatus == statusFilter }
            return Result.success(filtered.toList())
        }

        override suspend fun getSellerOrders(statusFilter: OrderStatus?): Result<List<Order>> =
            Result.success(orders.toList())

        override suspend fun getOrderById(orderId: String): Result<Order> {
            val found = orders.firstOrNull { it.id == orderId }
                ?: return Result.failure(NoSuchElementException("Order not found"))
            return Result.success(found)
        }

        override suspend fun updateSellerOrderStatus(
            orderId: String,
            newStatus: OrderStatus,
            note: String?
        ): Result<Order> {
            val index = orders.indexOfFirst { it.id == orderId }
            if (index < 0) return Result.failure(NoSuchElementException("Not found"))
            val updated = orders[index].copy(orderStatus = newStatus)
            orders[index] = updated
            return Result.success(updated)
        }

        override suspend fun cancelOrder(orderId: String, reason: String?): Result<Order> {
            val index = orders.indexOfFirst { it.id == orderId }
            if (index < 0) return Result.failure(NoSuchElementException("Not found"))
            val existing = orders[index]
            if (!existing.isCancellableByCustomer) {
                return Result.failure(IllegalStateException("Cannot cancel after shipping"))
            }
            val cancelled = existing.copy(orderStatus = OrderStatus.CANCELLED)
            orders[index] = cancelled
            return Result.success(cancelled)
        }

        override suspend fun createDemoPayment(
            orderIds: List<String>,
            idempotencyKey: String
        ): Result<PaymentTransaction> {
            transactions.lastOrNull {
                it.checkoutGroupId == orders.firstOrNull()?.checkoutGroupId &&
                    it.status == PaymentStatus.PENDING
            }?.let { return Result.success(it) }
            val associatedOrders = orders.filter { it.id in orderIds }
            val transaction = PaymentTransaction(
                id = "txn_${transactions.size + 1}",
                transactionReference = "VN-DEMO-${transactions.size + 1}",
                checkoutGroupId = associatedOrders.firstOrNull()?.checkoutGroupId.orEmpty(),
                orderIds = associatedOrders.map { it.id },
                paymentMethod = PaymentMethod.ONLINE,
                status = PaymentStatus.PENDING,
                amount = associatedOrders.sumOf { it.totalAmount },
                attemptNumber = transactions.size + 1,
                createdAt = 1000L
            )
            transactions += transaction
            return Result.success(transaction)
        }

        override suspend fun completeDemoPayment(
            transactionId: String
        ): Result<PaymentTransaction> = updatePayment(transactionId, PaymentStatus.SUCCESS)

        override suspend fun failDemoPayment(
            transactionId: String
        ): Result<PaymentTransaction> = updatePayment(transactionId, PaymentStatus.FAILED)

        private fun updatePayment(
            transactionId: String,
            status: PaymentStatus
        ): Result<PaymentTransaction> {
            val index = transactions.indexOfFirst { it.id == transactionId }
            if (index < 0) return Result.failure(NoSuchElementException("Payment not found"))
            val updated = transactions[index].copy(status = status)
            transactions[index] = updated
            orders.indices.forEach { orderIndex ->
                if (orders[orderIndex].id in updated.orderIds) {
                    orders[orderIndex] = orders[orderIndex].copy(paymentStatus = status)
                }
            }
            return Result.success(updated)
        }

        override suspend fun getMyPaymentTransactions(): Result<List<PaymentTransaction>> =
            Result.success(transactions.toList())

        override suspend fun markCodCollected(orderId: String): Result<Order> {
            val index = orders.indexOfFirst { it.id == orderId }
            if (index < 0) return Result.failure(NoSuchElementException("Order not found"))
            val updated = orders[index].copy(paymentStatus = PaymentStatus.SUCCESS)
            orders[index] = updated
            return Result.success(updated)
        }

        override suspend fun getNotifications(): Result<Pair<List<AppNotification>, Int>> =
            Result.success(notifications.toList() to notifications.count { !it.isRead })

        override suspend fun markNotificationRead(notificationId: String): Result<Unit> {
            val idx = notifications.indexOfFirst { it.id == notificationId }
            if (idx >= 0) notifications[idx] = notifications[idx].copy(isRead = true)
            return Result.success(Unit)
        }

        override suspend fun markAllNotificationsRead(): Result<Unit> {
            notifications.replaceAll { it.copy(isRead = true) }
            return Result.success(Unit)
        }
    }

    @Test
    fun cartEnforcesStockLimitsAndUnavailableProducts() = runTest {
        val cartRepo = InMemoryCartRepository()
        cartRepo.clearCart()

        val limitedProduct = SeedDataSource.products[0].copy(
            id = "p_limited",
            price = 200.0,
            stock = 2,
            listingStatus = ListingStatus.PUBLISHED,
            sellerId = "seller_a",
            sellerName = "Seller A"
        )
        val unavailableProduct = SeedDataSource.products[1].copy(
            id = "p_out",
            price = 150.0,
            stock = 0,
            listingStatus = ListingStatus.UNAVAILABLE,
            sellerId = "seller_a",
            sellerName = "Seller A"
        )

        assertTrue(cartRepo.addProduct(unavailableProduct).isFailure)
        assertTrue(cartRepo.addProduct(limitedProduct, 2).isSuccess)
        // Adding 1 more exceeds available stock (2)
        assertTrue(cartRepo.addProduct(limitedProduct, 1).isFailure)

        val vm = CartViewModel(cartRepo)
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }
        advanceUntilIdle()

        assertEquals(400.0, vm.uiState.value.subtotal, 0.01)
        assertEquals(30.0, vm.uiState.value.deliveryFee, 0.01)
        assertEquals(430.0, vm.uiState.value.total, 0.01)

        vm.incrementQuantity(limitedProduct.id, 2)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.errorMessage)
        vm.clearError()
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorMessage)

        vm.decrementQuantity(limitedProduct.id, 1)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.items.isEmpty())
        assertEquals(0.0, vm.uiState.value.total, 0.01)
        collector.cancel()
    }

    @Test
    fun checkoutValidatorAndCheckoutViewModelPlaceMultiSellerOrder() = runTest {
        assertNotNull(CheckoutValidator.validateFullName("A"))
        assertNotNull(CheckoutValidator.validateMobileNumber("12345"))
        assertNotNull(CheckoutValidator.validatePinCode("1234"))
        assertNull(CheckoutValidator.validateFullName("Aarav Verma"))
        assertNull(CheckoutValidator.validateMobileNumber("9876543210"))
        assertNull(CheckoutValidator.validatePinCode("570001"))

        val cartRepo = InMemoryCartRepository()
        cartRepo.clearCart()
        val prodA = SeedDataSource.products[0].copy(
            id = "p_a",
            sellerId = "seller_a",
            sellerName = "Seller A",
            price = 600.0,
            stock = 5,
            listingStatus = ListingStatus.PUBLISHED
        )
        val prodB = SeedDataSource.products[1].copy(
            id = "p_b",
            sellerId = "seller_b",
            sellerName = "Seller B",
            price = 180.0,
            stock = 5,
            listingStatus = ListingStatus.PUBLISHED
        )
        assertTrue(cartRepo.addProduct(prodA).isSuccess)
        assertTrue(cartRepo.addProduct(prodB).isSuccess)

        val orderRepo = FakeOrderRepository()
        val authRepo = FakeCustomerAuthRepository()
        val checkoutVm = CheckoutViewModel(cartRepo, orderRepo, authRepo)
        advanceUntilIdle()

        // Seller A >= 500 -> free shipping (0), Seller B < 500 -> 30 => total delivery = 30
        assertEquals(2, checkoutVm.uiState.value.sellerShipmentCount)
        assertEquals(30.0, checkoutVm.uiState.value.deliveryCharge, 0.01)
        assertEquals(810.0, checkoutVm.uiState.value.totalAmount, 0.01)

        // Missing houseName and pinCode -> validation blocks submit
        checkoutVm.placeOrder()
        advanceUntilIdle()
        assertNotNull(checkoutVm.uiState.value.houseNameError)
        assertNotNull(checkoutVm.uiState.value.pinCodeError)
        assertTrue(orderRepo.orders.isEmpty())

        checkoutVm.onHouseNameChange("12 Banyan House")
        checkoutVm.onPinCodeChange("570001")
        checkoutVm.onPaymentMethodSelected(PaymentMethod.ONLINE)
        checkoutVm.placeOrder()
        advanceUntilIdle()

        assertEquals(2, checkoutVm.uiState.value.placedOrders.size)
        assertTrue(checkoutVm.uiState.value.placedOrders.all { it.paymentStatus == PaymentStatus.PENDING })
        assertTrue(cartRepo.cartItems.value.isEmpty())

        val orderCountBeforePayment = orderRepo.orders.size
        val paymentVm = DemoPaymentViewModel(orderRepo)
        paymentVm.load(checkoutVm.uiState.value.placedOrders.map { it.id })
        advanceUntilIdle()
        assertEquals(PaymentStatus.PENDING, paymentVm.uiState.value.transaction?.status)
        paymentVm.startDemoPayment()
        paymentVm.simulateFailure()
        advanceUntilIdle()
        assertEquals(PaymentStatus.FAILED, paymentVm.uiState.value.result?.status)
        paymentVm.retryPayment()
        advanceUntilIdle()
        assertEquals(2, paymentVm.uiState.value.transaction?.attemptNumber)
        paymentVm.startDemoPayment()
        paymentVm.simulateSuccess()
        advanceUntilIdle()
        assertEquals(PaymentStatus.SUCCESS, paymentVm.uiState.value.result?.status)
        assertEquals(orderCountBeforePayment, orderRepo.orders.size)
    }

    @Test
    fun deliveryCoordinatesValidateAndDistanceIsCalculatedInKilometers() {
        assertNull(DeliveryLocationUtils.validate("", ""))
        assertNotNull(DeliveryLocationUtils.validate("12.9", ""))
        assertNotNull(DeliveryLocationUtils.validate("91", "77"))
        assertFalse(DeliveryLocationUtils.isMapsConfigured(""))
        val distance = DeliveryLocationUtils.distanceKm(
            DeliveryCoordinates(0.0, 0.0),
            DeliveryCoordinates(0.0, 1.0)
        )
        assertEquals(111.2, distance, 1.0)
    }

    @Test
    fun orderHistoryFiltersAndOrderDetailsCancelRules() = runTest {
        val orderRepo = FakeOrderRepository()
        val address = ShippingAddress("Aarav Verma", "9876543210", "12 House", "Kolaripur", "Mysuru", "570001")
        val pendingOrder = Order(
            id = "ord_pending",
            orderNumber = "VN-1",
            checkoutGroupId = "grp_1",
            customerId = "cust_1",
            customerName = "Aarav Verma",
            sellerId = "seller_1",
            sellerName = "Seller One",
            items = listOf(OrderItem("p1", "Ragi", "", "seller_1", 1, 180.0, 180.0)),
            shippingAddress = address,
            subtotal = 180.0,
            deliveryCharge = 30.0,
            totalAmount = 210.0,
            paymentMethod = PaymentMethod.COD,
            paymentStatus = PaymentStatus.PENDING,
            orderStatus = OrderStatus.PENDING
        )
        val shippedOrder = pendingOrder.copy(
            id = "ord_shipped",
            orderNumber = "VN-2",
            orderStatus = OrderStatus.SHIPPED
        )
        orderRepo.orders.addAll(listOf(pendingOrder, shippedOrder))

        val historyVm = OrderHistoryViewModel(orderRepo)
        advanceUntilIdle()
        assertEquals(2, historyVm.uiState.value.orders.size)

        historyVm.selectFilter(OrderStatus.SHIPPED)
        advanceUntilIdle()
        assertEquals(1, historyVm.uiState.value.orders.size)
        assertEquals("VN-2", historyVm.uiState.value.orders.first().orderNumber)

        val detailsVm = OrderDetailsViewModel(orderRepo)
        detailsVm.loadOrder("ord_pending")
        advanceUntilIdle()
        assertTrue(detailsVm.uiState.value.order?.isCancellableByCustomer == true)

        detailsVm.cancelOrder("Changed my mind")
        advanceUntilIdle()
        assertEquals(OrderStatus.CANCELLED, detailsVm.uiState.value.order?.orderStatus)

        detailsVm.loadOrder("ord_shipped")
        advanceUntilIdle()
        assertFalse(detailsVm.uiState.value.order?.isCancellableByCustomer == true)
    }

    @Test
    fun notificationsViewModelTracksUnreadAndMarksRead() = runTest {
        val orderRepo = FakeOrderRepository()
        val notifVm = NotificationsViewModel(orderRepo)
        advanceUntilIdle()

        assertEquals(2, notifVm.uiState.value.unreadCount)

        notifVm.markRead("notif_1")
        advanceUntilIdle()
        assertEquals(1, notifVm.uiState.value.unreadCount)

        notifVm.markAllRead()
        advanceUntilIdle()
        assertEquals(0, notifVm.uiState.value.unreadCount)
    }

    @Test
    fun phase7RoutesAreProtectedAndCustomerAccessible() {
        val customerOrderRoutes = listOf(
            VillageNovaRoute.Checkout.route,
            VillageNovaRoute.OrderHistory.route,
            VillageNovaRoute.OrderDetails.route,
            VillageNovaRoute.Notifications.route
        )
        assertTrue(customerOrderRoutes.all { it in VillageNovaRoute.protectedRoutes })
        assertTrue(customerOrderRoutes.none { it in VillageNovaRoute.sellerOnlyRoutes })
    }
}
