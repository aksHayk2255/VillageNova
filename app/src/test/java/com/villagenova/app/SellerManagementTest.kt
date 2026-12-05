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
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.model.SellerOrder
import com.villagenova.app.data.model.ShippingAddress
import com.villagenova.app.data.model.StockStatus
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.model.computeStockStatus
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.OrderRepository
import com.villagenova.app.data.repository.SellerRepository
import com.villagenova.app.navigation.VillageNovaRoute
import com.villagenova.app.viewmodel.SellerInventoryViewModel
import com.villagenova.app.viewmodel.SellerOrdersViewModel
import com.villagenova.app.viewmodel.SellerProductDetailsViewModel
import com.villagenova.app.viewmodel.SellerProductFormViewModel
import com.villagenova.app.viewmodel.SellerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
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
class SellerManagementTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeSellerAuthRepository(initialUser: UserProfile?) : AuthRepository {
        private val _currentUser = MutableStateFlow(initialUser)
        override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()
        override suspend fun restoreSession(): UserProfile? = _currentUser.value
        override suspend fun getRememberedIdentifier(): String = ""
        override suspend fun isRememberMeEnabled(): Boolean = false
        override suspend fun signIn(identifier: String, password: String, rememberMe: Boolean) =
            Result.success(_currentUser.value ?: SeedDataSource.defaultSellerProfile)
        override suspend fun register(
            fullName: String,
            identifier: String,
            village: String,
            district: String,
            password: String,
            role: UserRole
        ) = Result.success(SeedDataSource.defaultSellerProfile)
        override suspend fun requestPasswordRecovery(identifier: String) = Result.success("")
        override suspend fun signOut() { _currentUser.value = null }
    }

    private class FakeSellerRepository : SellerRepository {
        private val store = linkedMapOf<String, Product>()
        private val orderStore = linkedMapOf<String, SellerOrder>()

        private val _products = MutableStateFlow<List<Product>>(emptyList())
        override val products: StateFlow<List<Product>> = _products.asStateFlow()

        private val _orders = MutableStateFlow<List<SellerOrder>>(emptyList())
        override val orders: StateFlow<List<SellerOrder>> = _orders.asStateFlow()

        private val _lowStockThreshold = MutableStateFlow(5)
        override val lowStockThreshold: StateFlow<Int> = _lowStockThreshold.asStateFlow()

        override suspend fun loadSellerWorkspace(sellerId: String, sellerName: String, sellerLocation: String) {
            if (orderStore.isEmpty()) {
                orderStore["ORD-1"] = SellerOrder(
                    id = "ORD-1",
                    sellerId = sellerId,
                    productId = "p1",
                    productName = "Organic Finger Millet (Ragi)",
                    quantity = 2,
                    totalAmount = 360.0,
                    customerName = "Aarav Verma",
                    orderDate = 1_000L,
                    orderStatus = OrderStatus.PENDING
                )
            }
            _products.value = store.values.filter { it.sellerId == sellerId }
            _orders.value = orderStore.values.filter { it.sellerId == sellerId }
        }

        override suspend fun getProductForSeller(productId: String, sellerId: String): Product? {
            val found = store[productId]
            return if (found != null && found.sellerId == sellerId) found else null
        }

        override suspend fun createProduct(
            sellerId: String,
            sellerName: String,
            name: String,
            category: String,
            description: String,
            price: Double,
            quantity: Int,
            unit: String,
            imagePaths: List<String>,
            location: String,
            barterAvailable: Boolean,
            barterPreferences: String?,
            listingStatus: ListingStatus,
            barterPreferredCategories: List<String>,
            barterPreferredItems: String?,
            barterPartialCashAllowed: Boolean
        ): Result<Product> {
            val id = "p_${store.size + 1}"
            val item = Product(
                id = id,
                sellerId = sellerId,
                sellerName = sellerName,
                name = name.trim(),
                description = description.trim(),
                category = category,
                categoryId = SellerCatalogOptions.categoryToId(category),
                categoryIconKey = SellerCatalogOptions.categoryToIconKey(category),
                price = price,
                stock = quantity,
                unit = unit,
                imagePaths = imagePaths,
                sellerLocation = location,
                barterAvailable = barterAvailable,
                barterPreference = barterPreferences,
                listingStatus = listingStatus,
                createdAt = 100L,
                updatedAt = 100L
            )
            store[id] = item
            _products.value = store.values.filter { it.sellerId == sellerId }
            return Result.success(item)
        }

        override suspend fun updateProduct(
            productId: String,
            sellerId: String,
            name: String,
            category: String,
            description: String,
            price: Double,
            quantity: Int,
            unit: String,
            imagePaths: List<String>,
            location: String,
            barterAvailable: Boolean,
            barterPreferences: String?,
            listingStatus: ListingStatus,
            barterPreferredCategories: List<String>,
            barterPreferredItems: String?,
            barterPartialCashAllowed: Boolean
        ): Result<Product> {
            val existing = store[productId] ?: return Result.failure(NoSuchElementException())
            if (existing.sellerId != sellerId) return Result.failure(SecurityException("Forbidden"))
            val updated = existing.copy(
                name = name.trim(),
                category = category,
                description = description.trim(),
                price = price,
                stock = quantity,
                unit = unit,
                imagePaths = imagePaths,
                sellerLocation = location,
                barterAvailable = barterAvailable,
                barterPreference = barterPreferences,
                listingStatus = listingStatus
            )
            store[productId] = updated
            _products.value = store.values.filter { it.sellerId == sellerId }
            return Result.success(updated)
        }

        override suspend fun deleteProduct(productId: String, sellerId: String): Result<Unit> {
            val existing = store[productId] ?: return Result.failure(NoSuchElementException())
            if (existing.sellerId != sellerId) return Result.failure(SecurityException("Forbidden"))
            store.remove(productId)
            _products.value = store.values.filter { it.sellerId == sellerId }
            return Result.success(Unit)
        }

        override suspend fun toggleAvailability(productId: String, sellerId: String): Result<Product> {
            val existing = store[productId] ?: return Result.failure(NoSuchElementException())
            if (existing.sellerId != sellerId) return Result.failure(SecurityException("Forbidden"))
            val next = if (existing.listingStatus == ListingStatus.PUBLISHED) {
                ListingStatus.UNAVAILABLE
            } else {
                ListingStatus.PUBLISHED
            }
            val updated = existing.copy(listingStatus = next)
            store[productId] = updated
            _products.value = store.values.filter { it.sellerId == sellerId }
            return Result.success(updated)
        }

        override suspend fun updateStock(productId: String, sellerId: String, newQuantity: Int): Result<Product> {
            val existing = store[productId] ?: return Result.failure(NoSuchElementException())
            if (existing.sellerId != sellerId) return Result.failure(SecurityException("Forbidden"))
            val updated = existing.copy(stock = newQuantity.coerceAtLeast(0))
            store[productId] = updated
            _products.value = store.values.filter { it.sellerId == sellerId }
            return Result.success(updated)
        }

        override suspend fun updateLowStockThreshold(threshold: Int, sellerId: String) {
            _lowStockThreshold.value = threshold.coerceIn(1, 100)
        }

        override suspend fun updateOrderStatus(orderId: String, sellerId: String, newStatus: OrderStatus): Result<Unit> {
            val order = orderStore[orderId] ?: return Result.failure(NoSuchElementException())
            if (order.sellerId != sellerId) return Result.failure(SecurityException("Forbidden"))
            orderStore[orderId] = order.copy(orderStatus = newStatus)
            _orders.value = orderStore.values.filter { it.sellerId == sellerId }
            return Result.success(Unit)
        }
    }

    @Test
    fun formValidationRejectsEmptyFieldsAndMissingImages() = runTest {
        val repo = FakeSellerRepository()
        val auth = FakeSellerAuthRepository(SeedDataSource.defaultSellerProfile)
        val formVm = SellerProductFormViewModel(repo, auth)

        formVm.initialize(null)
        formVm.saveProduct(ListingStatus.PUBLISHED)
        advanceUntilIdle()

        val state = formVm.uiState.value
        assertNotNull(state.nameError)
        assertNotNull(state.descriptionError)
        assertNotNull(state.priceError)
        assertNotNull(state.quantityError)
        assertNotNull(state.imagesError)
        assertFalse(state.saveCompleted)
    }

    @Test
    fun createDraftPublishEditToggleAndDeleteProductFlow() = runTest {
        val repo = FakeSellerRepository()
        val auth = FakeSellerAuthRepository(SeedDataSource.defaultSellerProfile)
        val formVm = SellerProductFormViewModel(repo, auth)
        val dashVm = SellerViewModel(repo, auth)

        // Save Draft with sample image
        formVm.initialize(null)
        formVm.onNameChange("Fresh Jaggery Blocks")
        formVm.onCategoryChange("Homemade Products")
        formVm.onDescriptionChange("Pure sugarcane jaggery boiled in small rural batches.")
        formVm.onPriceChange("140")
        formVm.onQuantityChange("12")
        formVm.onUnitChange("Kilogram")
        formVm.addSampleImageForCategory()
        formVm.onBarterToggle(true)
        formVm.onBarterPreferencesChange("Groundnuts")
        formVm.saveProduct(ListingStatus.DRAFT)
        advanceUntilIdle()

        assertTrue(formVm.uiState.value.saveCompleted)
        val createdId = repo.products.value.first().id
        assertEquals(ListingStatus.DRAFT, repo.products.value.first().listingStatus)

        // Edit & Publish
        formVm.initialize(createdId)
        advanceUntilIdle()
        assertEquals("Fresh Jaggery Blocks", formVm.uiState.value.name)
        formVm.onPriceChange("160")
        formVm.saveProduct(ListingStatus.PUBLISHED)
        advanceUntilIdle()

        assertEquals(160.0, repo.products.value.first().price, 0.01)
        assertEquals(ListingStatus.PUBLISHED, repo.products.value.first().listingStatus)

        // Toggle availability and delete via SellerProductDetailsViewModel
        val detailsVm = SellerProductDetailsViewModel(repo, auth)
        detailsVm.loadProduct(createdId)
        advanceUntilIdle()
        detailsVm.toggleAvailability()
        advanceUntilIdle()
        assertEquals(ListingStatus.UNAVAILABLE, repo.products.value.first().listingStatus)

        detailsVm.deleteProduct()
        advanceUntilIdle()
        assertTrue(detailsVm.uiState.value.deleted)
        assertTrue(repo.products.value.isEmpty())

        dashVm.refreshWorkspace()
        advanceUntilIdle()
        assertEquals(0, dashVm.uiState.value.activeListingsCount)
    }

    @Test
    fun inventoryThresholdLowStockIndicatorsAndStockUpdatesWork() = runTest {
        val repo = FakeSellerRepository()
        val auth = FakeSellerAuthRepository(SeedDataSource.defaultSellerProfile)
        repo.createProduct(
            sellerId = SeedDataSource.defaultSellerProfile.id,
            sellerName = SeedDataSource.defaultSellerProfile.fullName,
            name = "Wild Honey",
            category = "Honey & Natural Products",
            description = "Pure raw forest honey collected naturally.",
            price = 320.0,
            quantity = 4,
            unit = "Gram",
            imagePaths = listOf("sample://HONEY"),
            location = "Kolaripur",
            barterAvailable = false,
            barterPreferences = null,
            listingStatus = ListingStatus.PUBLISHED
        )

        val invVm = SellerInventoryViewModel(repo, auth)
        advanceUntilIdle()
        val prod = repo.products.value.first()

        assertEquals(StockStatus.LOW_STOCK, computeStockStatus(prod.stock, 5))
        assertEquals(StockStatus.OUT_OF_STOCK, computeStockStatus(0, 5))
        assertEquals(StockStatus.IN_STOCK, computeStockStatus(10, 5))

        invVm.adjustStock(prod.id, 10)
        advanceUntilIdle()
        assertEquals(10, repo.products.value.first().stock)

        invVm.updateThreshold(12)
        advanceUntilIdle()
        assertEquals(StockStatus.LOW_STOCK, computeStockStatus(10, repo.lowStockThreshold.value))
    }

    private class FakeSellerOrderRepository : OrderRepository {
        val orders = mutableListOf(
            Order(
                id = "ORD-1",
                orderNumber = "VN-ORD-1001",
                checkoutGroupId = "GRP-1",
                customerId = "cust_1",
                customerName = "Aarav Verma",
                sellerId = SeedDataSource.defaultSellerProfile.id,
                sellerName = SeedDataSource.defaultSellerProfile.fullName,
                items = listOf(
                    OrderItem(
                        productId = "p1",
                        productName = "Organic Finger Millet (Ragi)",
                        productImage = "",
                        sellerId = SeedDataSource.defaultSellerProfile.id,
                        quantity = 2,
                        unitPrice = 180.0,
                        totalPrice = 360.0
                    )
                ),
                shippingAddress = ShippingAddress(
                    fullName = "Aarav Verma",
                    mobileNumber = "9876543210",
                    houseName = "14 Green Lane",
                    village = "Kolaripur",
                    district = "Mysuru",
                    pinCode = "570001"
                ),
                subtotal = 360.0,
                deliveryCharge = 30.0,
                totalAmount = 390.0,
                paymentMethod = PaymentMethod.COD,
                paymentStatus = PaymentStatus.COD_PENDING,
                orderStatus = OrderStatus.PENDING
            )
        )

        override suspend fun placeOrder(
            items: List<CartItem>,
            shippingAddress: ShippingAddress,
            paymentMethod: PaymentMethod,
            idempotencyKey: String
        ): Result<List<Order>> = Result.success(emptyList())

        override suspend fun getMyOrders(statusFilter: OrderStatus?): Result<List<Order>> =
            Result.success(orders.toList())

        override suspend fun getSellerOrders(statusFilter: OrderStatus?): Result<List<Order>> {
            val filtered = if (statusFilter == null) orders else orders.filter { it.orderStatus == statusFilter }
            return Result.success(filtered.toList())
        }

        override suspend fun getOrderById(orderId: String): Result<Order> {
            val found = orders.firstOrNull { it.id == orderId }
                ?: return Result.failure(NoSuchElementException("Not found"))
            return Result.success(found)
        }

        override suspend fun updateSellerOrderStatus(
            orderId: String,
            newStatus: OrderStatus,
            note: String?
        ): Result<Order> {
            val idx = orders.indexOfFirst { it.id == orderId }
            if (idx < 0) return Result.failure(NoSuchElementException("Order not found"))
            val updated = orders[idx].copy(orderStatus = newStatus)
            orders[idx] = updated
            return Result.success(updated)
        }

        override suspend fun cancelOrder(orderId: String, reason: String?): Result<Order> =
            Result.failure(UnsupportedOperationException("unused"))

        override suspend fun createDemoPayment(
            orderIds: List<String>,
            idempotencyKey: String
        ): Result<PaymentTransaction> = Result.failure(UnsupportedOperationException("unused"))

        override suspend fun completeDemoPayment(
            transactionId: String
        ): Result<PaymentTransaction> = Result.failure(UnsupportedOperationException("unused"))

        override suspend fun failDemoPayment(
            transactionId: String
        ): Result<PaymentTransaction> = Result.failure(UnsupportedOperationException("unused"))

        override suspend fun getMyPaymentTransactions(): Result<List<PaymentTransaction>> =
            Result.success(emptyList())

        override suspend fun markCodCollected(orderId: String): Result<Order> {
            val index = orders.indexOfFirst { it.id == orderId }
            if (index < 0) return Result.failure(NoSuchElementException("Order not found"))
            val updated = orders[index].copy(paymentStatus = PaymentStatus.SUCCESS)
            orders[index] = updated
            return Result.success(updated)
        }

        override suspend fun getNotifications(): Result<Pair<List<AppNotification>, Int>> =
            Result.success(emptyList<AppNotification>() to 0)

        override suspend fun markNotificationRead(notificationId: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun markAllNotificationsRead(): Result<Unit> =
            Result.success(Unit)
    }

    @Test
    fun orderStatusUpdatesAndSellerOwnershipSecurityEnforced() = runTest {
        val repo = FakeSellerRepository()
        val orderRepo = FakeSellerOrderRepository()
        val ordersVm = SellerOrdersViewModel(orderRepo)
        advanceUntilIdle()

        assertEquals(OrderStatus.PENDING, ordersVm.uiState.value.orders.first().orderStatus)
        ordersVm.updateOrderStatus("ORD-1", OrderStatus.SHIPPED)
        advanceUntilIdle()
        assertEquals(OrderStatus.SHIPPED, ordersVm.uiState.value.orders.first().orderStatus)

        // Ownership guard: another seller cannot view, modify, or delete demo_seller_1's product
        val created = repo.createProduct(
            sellerId = SeedDataSource.defaultSellerProfile.id,
            sellerName = SeedDataSource.defaultSellerProfile.fullName,
            name = "Millet",
            category = "Grains & Millets",
            description = "Organic millet harvested cleanly.",
            price = 180.0,
            quantity = 10,
            unit = "Kilogram",
            imagePaths = listOf("sample://GRAINS"),
            location = "Kolaripur",
            barterAvailable = true,
            barterPreferences = "Spices",
            listingStatus = ListingStatus.PUBLISHED
        ).getOrThrow()

        assertNull(repo.getProductForSeller(created.id, "other_seller"))
        assertTrue(repo.deleteProduct(created.id, "other_seller").isFailure)
        assertTrue(repo.updateStock(created.id, "other_seller", 99).isFailure)

        // All seller management routes are marked seller-only & protected
        assertTrue(VillageNovaRoute.AddProduct.route in VillageNovaRoute.sellerOnlyRoutes)
        assertTrue(VillageNovaRoute.SellerInventory.route in VillageNovaRoute.sellerOnlyRoutes)
        assertTrue(VillageNovaRoute.SellerOrders.route in VillageNovaRoute.sellerOnlyRoutes)
        assertTrue(VillageNovaRoute.sellerOnlyRoutes.all { it in VillageNovaRoute.protectedRoutes })
    }
}
