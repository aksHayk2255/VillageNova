package com.villagenova.app

import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.AdminAnalyticsReport
import com.villagenova.app.data.model.AdminCategoryMetric
import com.villagenova.app.data.model.AdminDashboardOverview
import com.villagenova.app.data.model.AdminDateRange
import com.villagenova.app.data.model.AdminDistrictMetric
import com.villagenova.app.data.model.AdminManagedBarter
import com.villagenova.app.data.model.AdminManagedProduct
import com.villagenova.app.data.model.AdminManagedUser
import com.villagenova.app.data.model.AdminSection
import com.villagenova.app.data.model.AdminUserDetail
import com.villagenova.app.data.model.AppNotification
import com.villagenova.app.data.model.OnboardingPage
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.PaymentMethod
import com.villagenova.app.data.model.PaymentStatus
import com.villagenova.app.data.model.RiskFlag
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.model.ShippingAddress
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.repository.AdminRepository
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.OnboardingRepository
import com.villagenova.app.navigation.VillageNovaRoute
import com.villagenova.app.viewmodel.AdminDashboardViewModel
import com.villagenova.app.viewmodel.SplashDestination
import com.villagenova.app.viewmodel.SplashViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminDashboardTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeOnboardingRepo : OnboardingRepository {
        override fun getOnboardingPages(): List<OnboardingPage> = SeedDataSource.onboardingPages
        override suspend fun isOnboardingCompleted(): Boolean = true
        override suspend fun markOnboardingCompleted() {}
    }

    private class FakeAdminAuthRepo(user: UserProfile?) : AuthRepository {
        private val _currentUser = MutableStateFlow(user)
        override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()
        override suspend fun restoreSession(): UserProfile? = _currentUser.value
        override suspend fun getRememberedIdentifier(): String = ""
        override suspend fun isRememberMeEnabled(): Boolean = false
        override suspend fun signIn(identifier: String, password: String, rememberMe: Boolean) =
            Result.success(_currentUser.value!!)
        override suspend fun register(
            fullName: String,
            identifier: String,
            village: String,
            district: String,
            password: String,
            role: UserRole
        ) = Result.failure<UserProfile>(UnsupportedOperationException())
        override suspend fun requestPasswordRecovery(identifier: String) = Result.success("")
        override suspend fun signOut() {
            _currentUser.value = null
        }
    }

    private class FakeAdminRepo : AdminRepository {
        var lastAction: String = ""
        val users = mutableListOf(
            AdminManagedUser("u_seller", "Rajan Spices", "rajan@vn.in", "9876543210", "Kumily", "Idukki", UserRole.SELLER, true),
            AdminManagedUser("u_cust", "Ananya Nair", "ananya@vn.in", "9876543211", "Munnar", "Idukki", UserRole.CUSTOMER, true)
        )
        val products = mutableListOf(
            AdminManagedProduct("p_1", "Idukki Cardamom", "Fresh cardamom", "Spices and Masala", "u_seller", "Rajan Spices", "Idukki", 420.0, 15, "Kilogram", emptyList(), "PUBLISHED", "PENDING")
        )
        val flags = mutableListOf(
            RiskFlag("rf_1", "UNUSUAL_PRICE", 80, "HIGH", "Outlier price", "Rajan Spices", "Idukki Cardamom", "", "OPEN", "2026-12-05", emptyList())
        )
        val notifs = mutableListOf(
            AppNotification("n_1", type = "ADMIN_PRODUCT_PENDING", title = "Pending Listing", message = "Check Idukki Cardamom", isRead = false, createdAt = 1000L)
        )

        override suspend fun getDashboardOverview(range: String) = Result.success(
            AdminDashboardOverview(
                range = range,
                totalUsers = 3,
                totalCustomers = 1,
                totalSellers = 1,
                activeUsers = 3,
                totalProducts = 1,
                pendingProducts = 1,
                totalOrders = 1,
                failedDemoPayments = 1
            )
        )

        override suspend fun getUsers(search: String, role: String?, district: String?, status: String?, page: Int) =
            Result.success(users.filter { search.isBlank() || it.fullName.contains(search, true) } to listOf("Idukki"))

        override suspend fun getUserDetail(userId: String) =
            Result.success(AdminUserDetail(users.first { it.id == userId }))

        override suspend fun setUserActiveStatus(userId: String, isActive: Boolean, reason: String): Result<AdminManagedUser> {
            val idx = users.indexOfFirst { it.id == userId }
            val updated = users[idx].copy(isActive = isActive, suspensionReason = reason)
            users[idx] = updated
            lastAction = if (isActive) "activated" else "suspended"
            return Result.success(updated)
        }

        override suspend fun getProducts(search: String, category: String?, district: String?, moderationStatus: String?, reportedOnly: Boolean, page: Int) =
            Result.success(products.toList() to SellerCatalogOptions.keralaCategories)

        override suspend fun approveProduct(productId: String, note: String): Result<Unit> {
            val idx = products.indexOfFirst { it.id == productId }
            products[idx] = products[idx].copy(moderationStatus = "APPROVED")
            lastAction = "approved"
            return Result.success(Unit)
        }

        override suspend fun rejectProduct(productId: String, reason: String): Result<Unit> {
            val idx = products.indexOfFirst { it.id == productId }
            products[idx] = products[idx].copy(moderationStatus = "REJECTED", moderationReason = reason)
            lastAction = "rejected"
            return Result.success(Unit)
        }

        override suspend fun removeProduct(productId: String, reason: String): Result<Unit> {
            lastAction = "removed"
            return Result.success(Unit)
        }

        override suspend fun getOrders(search: String, orderStatus: String?, paymentStatus: String?, paymentMethod: String?, from: String?, to: String?, page: Int) =
            Result.success(
                listOf(
                    Order(
                        id = "ord_1", orderNumber = "VN-101", checkoutGroupId = "g1",
                        customerId = "u_cust", customerName = "Ananya Nair",
                        sellerId = "u_seller", sellerName = "Rajan Spices",
                        items = emptyList(),
                        shippingAddress = ShippingAddress("Ananya", "9876543211", "Tea View", "Munnar", "Idukki", "685612"),
                        subtotal = 420.0, deliveryCharge = 0.0, totalAmount = 420.0,
                        paymentMethod = PaymentMethod.ONLINE, paymentStatus = PaymentStatus.FAILED, orderStatus = OrderStatus.PENDING
                    )
                )
            )

        override suspend fun getBarterRequests(search: String, status: String?, disputedOnly: Boolean, page: Int) =
            Result.success(
                listOf(
                    AdminManagedBarter("b_1", "Ananya", "Rajan", "Honey", 1, "Cardamom", 1, 0.0, "NONE", "ACCEPTED", true, "Weight mismatch", "UNDER_REVIEW", "")
                )
            )

        override suspend fun addBarterNote(requestId: String, note: String): Result<Unit> {
            lastAction = "barter_note:$note"
            return Result.success(Unit)
        }

        override suspend fun resolveBarterDispute(requestId: String, resolution: String, clearFlag: Boolean): Result<Unit> {
            lastAction = "barter_resolved:$resolution"
            return Result.success(Unit)
        }

        override suspend fun getRiskFlags(risk: String?, status: String?) = Result.success(flags.toList())
        override suspend fun reviewRiskFlag(id: String, note: String): Result<Unit> { lastAction = "risk_reviewed"; return Result.success(Unit) }
        override suspend fun dismissRiskFlag(id: String, note: String): Result<Unit> { lastAction = "risk_dismissed"; return Result.success(Unit) }
        override suspend fun escalateRiskFlag(id: String, note: String): Result<Unit> { lastAction = "risk_escalated"; return Result.success(Unit) }
        override suspend fun getNotifications() = Result.success(notifs.toList() to notifs.count { !it.isRead })
        override suspend fun markNotificationRead(id: String): Result<Unit> { notifs[0] = notifs[0].copy(isRead = true); return Result.success(Unit) }
        override suspend fun markAllNotificationsRead(): Result<Unit> = Result.success(Unit)
        override suspend fun getAnalytics(range: String) = Result.success(
            AdminAnalyticsReport(range, districtUsers = listOf(AdminDistrictMetric("Idukki", 2)), popularCategories = listOf(AdminCategoryMetric("Spices and Masala", 1, 4)))
        )
        override suspend fun exportCsv(type: String, range: String) = Result.success("Header1,Header2\nIdukki,2")
    }

    @Test
    fun adminSplashAndProtectedRoutesAreConfiguredCorrectly() = runTest {
        val adminUser = UserProfile("admin_1", "Admin", "admin@vn.in", "", "Kakkanad", "Ernakulam", UserRole.ADMIN, 0L)
        val splashVm = SplashViewModel(FakeOnboardingRepo(), FakeAdminAuthRepo(adminUser), splashDelayMs = 0L)
        advanceUntilIdle()
        assertEquals(SplashDestination.ADMIN_DASHBOARD, splashVm.uiState.value.destination)
        assertTrue(VillageNovaRoute.AdminDashboard.route in VillageNovaRoute.adminOnlyRoutes)
        assertTrue(VillageNovaRoute.AdminDashboard.route in VillageNovaRoute.protectedRoutes)
        assertTrue("Spices and Masala" in SellerCatalogOptions.keralaCategories)
    }

    @Test
    fun adminDashboardViewModelHandlesAllManagementFlowsAndSelfSuspendGuard() = runTest {
        val adminUser = UserProfile("admin_1", "Kerala Admin", "admin@vn.in", "", "Kakkanad", "Ernakulam", UserRole.ADMIN, 0L)
        val repo = FakeAdminRepo()
        val auth = FakeAdminAuthRepo(adminUser)
        val vm = AdminDashboardViewModel(repo, auth)
        advanceUntilIdle()

        assertEquals(3, vm.uiState.value.overview.totalUsers)
        assertEquals(1, vm.uiState.value.unreadNotificationsCount)

        // Prevent self-suspension
        vm.toggleUserActiveStatus("admin_1", activate = false, reason = "Oops")
        assertTrue(vm.uiState.value.feedbackMessage!!.contains("cannot suspend your own"))

        // Suspend and reactivate seller
        vm.selectSection(AdminSection.USERS)
        advanceUntilIdle()
        vm.toggleUserActiveStatus("u_seller", activate = false, reason = "Policy review")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.users.first { it.id == "u_seller" }.isActive)

        vm.toggleUserActiveStatus("u_seller", activate = true, reason = "Cleared")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.users.first { it.id == "u_seller" }.isActive)

        // Moderate products
        vm.selectSection(AdminSection.PRODUCTS)
        advanceUntilIdle()
        vm.approveProduct("p_1")
        advanceUntilIdle()
        assertEquals("approved", repo.lastAction)

        // Monitor orders & barter
        vm.selectSection(AdminSection.ORDERS)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.orders.size)

        vm.selectSection(AdminSection.BARTER)
        advanceUntilIdle()
        vm.resolveBarterDispute("b_1", "Mediated at panchayat", clearFlag = false)
        advanceUntilIdle()
        assertEquals("barter_resolved:Mediated at panchayat", repo.lastAction)

        // Risk flag escalation
        vm.selectSection(AdminSection.RISKS)
        advanceUntilIdle()
        vm.escalateRiskFlag("rf_1", "Needs review")
        advanceUntilIdle()
        assertEquals("risk_escalated", repo.lastAction)

        // Analytics + CSV export + Date range
        vm.selectSection(AdminSection.ANALYTICS)
        vm.selectDateRange(AdminDateRange.DAYS_90)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.analytics.districtUsers.size)

        vm.exportCsv("analytics")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.exportedCsvPayload!!.second.contains("Idukki,2"))
    }
}
