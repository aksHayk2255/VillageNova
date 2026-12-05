package com.villagenova.app

import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.local.TokenStorage
import com.villagenova.app.data.model.AppNotification
import com.villagenova.app.data.model.CartItem
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.PaymentMethod
import com.villagenova.app.data.model.PaymentTransaction
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.ShippingAddress
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.remote.AuthInterceptor
import com.villagenova.app.data.repository.CartRepository
import com.villagenova.app.data.repository.MarketplaceRepository
import com.villagenova.app.data.repository.OrderRepository
import com.villagenova.app.data.repository.ProductSortOption
import com.villagenova.app.navigation.VillageNovaRoute
import com.villagenova.app.utils.AuthValidator
import com.villagenova.app.utils.CheckoutValidator
import com.villagenova.app.utils.ProductValidator
import com.villagenova.app.viewmodel.NotificationsViewModel
import com.villagenova.app.viewmodel.OrderHistoryViewModel
import com.villagenova.app.viewmodel.SearchViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase14SecurityAndPerformanceTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class MemoryTokenStorage(private var token: String? = null) : TokenStorage {
        override fun saveToken(token: String) {
            this.token = token
        }

        override fun getToken(): String? = token

        override fun clearToken() {
            this.token = null
        }
    }

    @Test
    fun authInterceptorClearsTokenAndNotifiesOn401ForProtectedRequestsOnly() {
        val storage = MemoryTokenStorage("expired_jwt_token")
        var unauthorizedCallbacks = 0

        val protectedClient = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(storage) { unauthorizedCallbacks += 1 })
            .addInterceptor { chain ->
                val statusCode = if (chain.request().url.encodedPath.endsWith("/auth/login")) 401 else 401
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(statusCode)
                    .message("Unauthorized")
                    .body("{\"success\":false}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        // Protected route triggers 401 token clear & callback
        protectedClient.newCall(Request.Builder().url("http://localhost/api/orders/my-orders").build()).execute().close()
        assertNull(storage.getToken())
        assertEquals(1, unauthorizedCallbacks)

        // Login route 401 without prior clear does not trigger session-expiry callback when token absent
        storage.saveToken("stale_ignored")
        protectedClient.newCall(Request.Builder().url("http://localhost/api/auth/login").build()).execute().close()
        assertEquals(1, unauthorizedCallbacks)
        assertEquals("stale_ignored", storage.getToken())
    }

    @Test
    fun searchViewModelDebouncesTypingAndAvoidsDuplicateRequests() = runTest {
        var remoteFetchCount = 0
        var lastFetchedQuery = ""

        val remoteFakeMarketplace = object : MarketplaceRepository {
            override val isRemoteBacked: Boolean = true
            override fun getOnboardingPages() = SeedDataSource.onboardingPages
            override fun getCategories() = SeedDataSource.categories
            override fun getFeaturedProducts() = SeedDataSource.products
            override fun getCommunityPicks(categoryId: String?) = SeedDataSource.products
            override fun getNearbyProducts(categoryId: String?) = SeedDataSource.products
            override fun getProductById(productId: String) = SeedDataSource.products.firstOrNull { it.id == productId }
            override fun getAvailableLocations() = listOf("Munnar", "Aluva")
            override fun getSearchSuggestions() = listOf("Cardamom", "Pepper")
            override fun searchProducts(query: String, categoryId: String?) = emptyList<Product>()
            override fun searchProducts(
                query: String,
                categoryId: String?,
                maxPrice: Double?,
                location: String?,
                sortBy: ProductSortOption
            ) = emptyList<Product>()
            override fun getBarterOffers() = SeedDataSource.barterOffers
            override fun getSellerProducts(sellerName: String?) = emptyList<Product>()

            override suspend fun fetchPublishedProducts(
                query: String,
                categoryId: String?,
                maxPrice: Double?,
                location: String?,
                sortBy: ProductSortOption,
                barterAvailable: Boolean?,
                availableOnly: Boolean?
            ): Result<List<Product>> {
                remoteFetchCount += 1
                lastFetchedQuery = query
                return Result.success(emptyList())
            }
        }

        val fakeCart = object : CartRepository {
            private val _items = MutableStateFlow<List<CartItem>>(emptyList())
            override val cartItems: StateFlow<List<CartItem>> = _items.asStateFlow()
            override fun addProduct(product: Product, quantity: Int) = Result.success(Unit)
            override fun updateQuantity(productId: String, quantity: Int) = Result.success(Unit)
            override fun removeProduct(productId: String) {}
            override fun clearCart() {}
        }

        val vm = SearchViewModel(remoteFakeMarketplace, fakeCart, customerActivityTracker = null)
        advanceUntilIdle()
        assertEquals(1, remoteFetchCount) // init load

        // Rapid keystrokes within debounce window collapse to a single HTTP fetch
        vm.onQueryChange("p")
        advanceTimeBy(100)
        vm.onQueryChange("pe")
        advanceTimeBy(100)
        vm.onQueryChange("pepper")
        advanceUntilIdle()

        assertEquals(2, remoteFetchCount)
        assertEquals("pepper", lastFetchedQuery)
    }

    @Test
    fun onScreenEnteredSuppressesInitialDuplicateAndRefreshesOnReEntry() = runTest {
        var myOrdersCalls = 0
        var notificationCalls = 0

        val fakeOrdersRepo = object : OrderRepository {
            override suspend fun placeOrder(
                items: List<CartItem>,
                shippingAddress: ShippingAddress,
                paymentMethod: PaymentMethod,
                idempotencyKey: String
            ): Result<List<Order>> = Result.success(emptyList())
            override suspend fun getMyOrders(statusFilter: OrderStatus?): Result<List<Order>> {
                myOrdersCalls += 1
                return Result.success(emptyList())
            }
            override suspend fun getSellerOrders(statusFilter: OrderStatus?) = Result.success(emptyList<Order>())
            override suspend fun getOrderById(orderId: String): Result<Order> = Result.failure(Exception("unused"))
            override suspend fun updateSellerOrderStatus(orderId: String, newStatus: OrderStatus, note: String?) = Result.failure<Order>(Exception("unused"))
            override suspend fun cancelOrder(orderId: String, reason: String?) = Result.failure<Order>(Exception("unused"))
            override suspend fun createDemoPayment(orderIds: List<String>, idempotencyKey: String) = Result.failure<PaymentTransaction>(Exception("unused"))
            override suspend fun completeDemoPayment(transactionId: String) = Result.failure<PaymentTransaction>(Exception("unused"))
            override suspend fun failDemoPayment(transactionId: String) = Result.failure<PaymentTransaction>(Exception("unused"))
            override suspend fun getMyPaymentTransactions() = Result.success(emptyList<PaymentTransaction>())
            override suspend fun markCodCollected(orderId: String) = Result.failure<Order>(Exception("unused"))
            override suspend fun getNotifications(): Result<Pair<List<AppNotification>, Int>> {
                notificationCalls += 1
                return Result.success(emptyList<AppNotification>() to 0)
            }
            override suspend fun markNotificationRead(notificationId: String) = Result.success(Unit)
            override suspend fun markAllNotificationsRead() = Result.success(Unit)
        }

        val orderVm = OrderHistoryViewModel(fakeOrdersRepo)
        val notifVm = NotificationsViewModel(fakeOrdersRepo)
        advanceUntilIdle()
        assertEquals(1, myOrdersCalls)
        assertEquals(1, notificationCalls)

        // First LaunchedEffect(Unit) on mount is skipped (already loaded in init)
        orderVm.onScreenEntered()
        notifVm.onScreenEntered()
        advanceUntilIdle()
        assertEquals(1, myOrdersCalls)
        assertEquals(1, notificationCalls)

        // Returning to screen triggers fresh load
        orderVm.onScreenEntered()
        notifVm.onScreenEntered()
        advanceUntilIdle()
        assertEquals(2, myOrdersCalls)
        assertEquals(2, notificationCalls)
    }

    @Test
    fun validatorsAndRouteRegistrationBlockInvalidInputsAndPublicAdminCreation() {
        assertNotNull(AuthValidator.validateFullName(""))
        assertNotNull(AuthValidator.validateContactIdentifier("not-an-email"))
        assertNotNull(AuthValidator.validatePassword("123"))
        assertNotNull(AuthValidator.validateConfirmPassword("secret123", "different"))

        assertNotNull(ProductValidator.validateName("A"))
        assertNotNull(ProductValidator.validateDescription("Too short"))
        assertNotNull(ProductValidator.validatePrice("-5"))
        assertNotNull(ProductValidator.validateQuantity("0"))
        assertNotNull(ProductValidator.validateImages(emptyList()))

        assertNotNull(CheckoutValidator.validatePinCode("012345"))
        assertNull(CheckoutValidator.validatePinCode("682001"))

        // Register route never generates an ADMIN registration route
        assertEquals("Register/CUSTOMER", VillageNovaRoute.Register.createRoute(UserRole.ADMIN))
        assertTrue(VillageNovaRoute.adminOnlyRoutes.contains(VillageNovaRoute.AdminDashboard.route))
        assertTrue(VillageNovaRoute.adminOnlyRoutes.contains(VillageNovaRoute.AdminRiskDashboard.route))
    }
}
