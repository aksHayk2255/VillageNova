package com.villagenova.app

import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.BarterCashAdjustment
import com.villagenova.app.data.model.BarterCoordinationMethod
import com.villagenova.app.data.model.BarterCounterOffer
import com.villagenova.app.data.model.BarterDeliveryCoordination
import com.villagenova.app.data.model.BarterPartySummary
import com.villagenova.app.data.model.BarterProductSummary
import com.villagenova.app.data.model.BarterRequest
import com.villagenova.app.data.model.BarterRequestStatus
import com.villagenova.app.data.model.CashAdjustmentDirection
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.remote.StubRemoteDataSource
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.BarterRepository
import com.villagenova.app.data.repository.DefaultMarketplaceRepository
import com.villagenova.app.navigation.VillageNovaRoute
import com.villagenova.app.viewmodel.BarterHubViewModel
import com.villagenova.app.viewmodel.BarterRequestDetailsViewModel
import com.villagenova.app.viewmodel.BarterSortMode
import com.villagenova.app.viewmodel.CreateBarterRequestViewModel
import com.villagenova.app.viewmodel.MyBarterRequestsViewModel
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
class BarterFlowTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeAuthRepository(initial: UserProfile) : AuthRepository {
        private val _currentUser = MutableStateFlow<UserProfile?>(initial)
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
        ) = Result.success(_currentUser.value!!)
        override suspend fun requestPasswordRecovery(identifier: String) = Result.success("")
        override suspend fun signOut() { _currentUser.value = null }
    }

    private class FakeBarterRepository(
        private val currentActorId: String = SeedDataSource.defaultCustomerProfile.id
    ) : BarterRepository {
        val catalog = mutableListOf(
            SeedDataSource.products[0].copy(
                id = "prod_1",
                sellerId = "demo_seller_1",
                name = "Pure Raw Forest Honey",
                category = "Honey & Natural Products",
                sellerLocation = "Kolaripur",
                barterAvailable = true,
                barterPartialCashAllowed = true,
                stock = 10,
                listingStatus = ListingStatus.PUBLISHED
            ),
            SeedDataSource.products[1].copy(
                id = "prod_2",
                sellerId = "demo_seller_1",
                name = "Unavailable Draft Item",
                category = "Handloom",
                sellerLocation = "Sundarpur",
                barterAvailable = true,
                stock = 0,
                listingStatus = ListingStatus.DRAFT
            ),
            SeedDataSource.products[2].copy(
                id = "prod_3",
                sellerId = "demo_seller_2",
                name = "Bamboo Craft Basket",
                category = "Handicrafts",
                sellerLocation = "Sundarpur",
                barterAvailable = true,
                barterPartialCashAllowed = false,
                stock = 6,
                listingStatus = ListingStatus.PUBLISHED
            )
        )

        val ownedProducts = mutableListOf(
            SeedDataSource.products[0].copy(
                id = "owned_rice_1",
                sellerId = currentActorId,
                name = "Heirloom Red Rice",
                category = "Grains & Millets",
                stock = 8,
                barterAvailable = true,
                listingStatus = ListingStatus.PUBLISHED
            )
        )

        val requests = mutableListOf<BarterRequest>()

        override suspend fun getBarterProducts(
            category: String?,
            location: String?,
            search: String?,
            sort: String,
            nearLocation: String?
        ): Result<List<Product>> {
            val filtered = catalog.filter { p ->
                (category == null || p.category == category) &&
                    (location == null || p.sellerLocation.equals(location, ignoreCase = true)) &&
                    (search.isNullOrBlank() || p.name.contains(search, ignoreCase = true))
            }
            return Result.success(filtered)
        }

        override suspend fun getMyOwnedProducts(): Result<List<Product>> =
            Result.success(ownedProducts.toList())

        override suspend fun createMyBarterProduct(
            name: String,
            description: String,
            category: String,
            price: Double,
            quantity: Int,
            unit: String,
            location: String
        ): Result<Product> {
            val created = ownedProducts.first().copy(
                id = "owned_${ownedProducts.size + 1}",
                name = name,
                description = description,
                category = category,
                price = price,
                stock = quantity,
                unit = unit,
                sellerLocation = location
            )
            ownedProducts.add(0, created)
            return Result.success(created)
        }

        override suspend fun createBarterRequest(
            requestedProductId: String,
            offeredProductId: String,
            requestedQuantity: Int,
            offeredQuantity: Int,
            message: String,
            offeredProductDescription: String,
            cashAdjustmentAmount: Double,
            cashAdjustmentDirection: CashAdjustmentDirection,
            localImagePaths: List<String>
        ): Result<BarterRequest> {
            val reqProd = catalog.first { it.id == requestedProductId }
            val offProd = ownedProducts.first { it.id == offeredProductId }
            val created = BarterRequest(
                id = "br_${requests.size + 1}",
                requesterId = currentActorId,
                requester = BarterPartySummary(id = currentActorId, fullName = "Aarav Customer"),
                receiverId = reqProd.sellerId,
                receiver = BarterPartySummary(id = reqProd.sellerId, fullName = reqProd.sellerName),
                requestedProductId = reqProd.id,
                requestedProduct = BarterProductSummary(id = reqProd.id, name = reqProd.name, quantity = reqProd.stock),
                offeredProductId = offProd.id,
                offeredProduct = BarterProductSummary(id = offProd.id, name = offProd.name, quantity = offProd.stock),
                requestedQuantity = requestedQuantity,
                offeredQuantity = offeredQuantity,
                message = message,
                offeredProductDescription = offeredProductDescription,
                cashAdjustment = BarterCashAdjustment(cashAdjustmentAmount, cashAdjustmentDirection),
                status = BarterRequestStatus.PENDING
            )
            requests.add(created)
            return Result.success(created)
        }

        override suspend fun getSentRequests(statusFilter: BarterRequestStatus?): Result<List<BarterRequest>> =
            Result.success(
                requests.filter { it.requesterId == currentActorId && (statusFilter == null || it.status == statusFilter) }
            )

        override suspend fun getReceivedRequests(statusFilter: BarterRequestStatus?): Result<List<BarterRequest>> =
            Result.success(
                requests.filter { it.receiverId == currentActorId && (statusFilter == null || it.status == statusFilter) }
            )

        override suspend fun getRequestById(requestId: String): Result<BarterRequest> {
            val found = requests.firstOrNull { it.id == requestId }
                ?: return Result.failure(NoSuchElementException("Not found"))
            return Result.success(found)
        }

        override suspend fun acceptRequest(requestId: String, note: String): Result<BarterRequest> {
            val idx = requests.indexOfFirst { it.id == requestId }
            val updated = requests[idx].copy(status = BarterRequestStatus.ACCEPTED)
            requests[idx] = updated
            return Result.success(updated)
        }

        override suspend fun rejectRequest(requestId: String, reason: String): Result<BarterRequest> {
            val idx = requests.indexOfFirst { it.id == requestId }
            val updated = requests[idx].copy(status = BarterRequestStatus.REJECTED)
            requests[idx] = updated
            return Result.success(updated)
        }

        override suspend fun cancelRequest(requestId: String, reason: String): Result<BarterRequest> {
            val idx = requests.indexOfFirst { it.id == requestId }
            val updated = requests[idx].copy(status = BarterRequestStatus.CANCELLED)
            requests[idx] = updated
            return Result.success(updated)
        }

        override suspend fun sendCounterOffer(
            requestId: String,
            offeredQuantity: Int,
            requestedQuantity: Int,
            cashAdjustmentAmount: Double,
            cashAdjustmentDirection: CashAdjustmentDirection,
            message: String,
            expiresInDays: Int
        ): Result<BarterRequest> {
            val idx = requests.indexOfFirst { it.id == requestId }
            val updated = requests[idx].copy(
                status = BarterRequestStatus.COUNTER_OFFERED,
                counterOffer = BarterCounterOffer(
                    offeredQuantity = offeredQuantity,
                    requestedQuantity = requestedQuantity,
                    cashAdjustment = BarterCashAdjustment(cashAdjustmentAmount, cashAdjustmentDirection),
                    message = message,
                    proposedBy = requests[idx].receiverId
                )
            )
            requests[idx] = updated
            return Result.success(updated)
        }

        override suspend fun respondToCounterOffer(
            requestId: String,
            accept: Boolean,
            note: String
        ): Result<BarterRequest> {
            val idx = requests.indexOfFirst { it.id == requestId }
            val existing = requests[idx]
            val co = existing.counterOffer!!
            val updated = if (accept) {
                existing.copy(
                    status = BarterRequestStatus.ACCEPTED,
                    offeredQuantity = co.offeredQuantity,
                    requestedQuantity = co.requestedQuantity,
                    cashAdjustment = co.cashAdjustment
                )
            } else {
                existing.copy(status = BarterRequestStatus.REJECTED)
            }
            requests[idx] = updated
            return Result.success(updated)
        }

        override suspend fun updateCoordination(
            requestId: String,
            method: BarterCoordinationMethod,
            pickupLocation: String,
            notes: String
        ): Result<BarterRequest> {
            val idx = requests.indexOfFirst { it.id == requestId }
            val updated = requests[idx].copy(
                deliveryCoordination = BarterDeliveryCoordination(method, pickupLocation, notes)
            )
            requests[idx] = updated
            return Result.success(updated)
        }

        override suspend fun confirmCompletion(requestId: String): Result<BarterRequest> {
            val idx = requests.indexOfFirst { it.id == requestId }
            val existing = requests[idx]
            val reqDone = existing.requesterConfirmedCompletion || currentActorId == existing.requesterId
            val recDone = existing.receiverConfirmedCompletion || currentActorId == existing.receiverId
            val nextStatus = if (reqDone && recDone) BarterRequestStatus.COMPLETED else existing.status
            val updated = existing.copy(
                requesterConfirmedCompletion = reqDone,
                receiverConfirmedCompletion = recDone,
                status = nextStatus
            )
            requests[idx] = updated
            return Result.success(updated)
        }

        override suspend fun flagForReview(requestId: String, reason: String): Result<BarterRequest> {
            val idx = requests.indexOfFirst { it.id == requestId }
            val updated = requests[idx].copy(flaggedForReview = true, flagReason = reason)
            requests[idx] = updated
            return Result.success(updated)
        }
    }

    @Test
    fun barterHubShowsOnlyEligibleInStockListingsAndFiltersCleanly() = runTest {
        val repo = FakeBarterRepository()
        val auth = FakeAuthRepository(SeedDataSource.defaultCustomerProfile)
        val hubVm = BarterHubViewModel(repo, auth)
        advanceUntilIdle()

        // prod_2 is DRAFT & stock 0, so only 2 eligible items remain
        assertEquals(2, hubVm.uiState.value.products.size)

        hubVm.selectCategory("Handicrafts")
        advanceUntilIdle()
        assertEquals(1, hubVm.uiState.value.products.size)
        assertEquals("Bamboo Craft Basket", hubVm.uiState.value.products.first().name)

        hubVm.selectSortMode(BarterSortMode.NEARBY)
        hubVm.clearFilters()
        advanceUntilIdle()
        assertEquals(2, hubVm.uiState.value.products.size)
    }

    @Test
    fun createBarterRequestValidatesPartialCashAndSubmitsOwnedItem() = runTest {
        val repo = FakeBarterRepository()
        val auth = FakeAuthRepository(SeedDataSource.defaultCustomerProfile)
        val marketplace = DefaultMarketplaceRepository(StubRemoteDataSource())
        val createVm = CreateBarterRequestViewModel(marketplace, repo, auth)

        // prod_1 allows barter in seed data
        createVm.initialize("prod_1")
        advanceUntilIdle()
        assertNotNull(createVm.uiState.value.requestedProduct)
        assertEquals("owned_rice_1", createVm.uiState.value.selectedOfferedProductId)

        createVm.onCashAdjustmentChange("50")
        createVm.onMessageChange("Ready to swap rice for ragi!")
        createVm.submitRequest()
        advanceUntilIdle()

        assertNotNull(createVm.uiState.value.createdRequest)
        assertEquals(BarterRequestStatus.PENDING, repo.requests.first().status)
    }

    @Test
    fun barterRequestDetailsSupportsCounterOfferCoordinationDualConfirmAndFlag() = runTest {
        val sellerProfile = SeedDataSource.defaultSellerProfile
        val repo = FakeBarterRepository(currentActorId = sellerProfile.id)
        val auth = FakeAuthRepository(sellerProfile)

        repo.requests.add(
            BarterRequest(
                id = "br_1",
                requesterId = "cust_1",
                requester = BarterPartySummary(id = "cust_1", fullName = "Aarav"),
                receiverId = sellerProfile.id,
                receiver = BarterPartySummary(id = sellerProfile.id, fullName = sellerProfile.fullName),
                requestedProductId = "prod_1",
                requestedProduct = BarterProductSummary(id = "prod_1", name = "Forest Honey", quantity = 10),
                offeredProductId = "owned_rice_1",
                offeredProduct = BarterProductSummary(id = "owned_rice_1", name = "Red Rice", quantity = 8),
                requestedQuantity = 1,
                offeredQuantity = 3,
                status = BarterRequestStatus.PENDING
            )
        )

        val myVm = MyBarterRequestsViewModel(repo)
        advanceUntilIdle()
        assertEquals(1, myVm.uiState.value.receivedRequests.size)

        val detailsVm = BarterRequestDetailsViewModel(repo, auth)
        detailsVm.loadRequest("br_1")
        advanceUntilIdle()
        assertTrue(detailsVm.uiState.value.isReceiver)

        // Owner sends counter-offer
        detailsVm.sendCounterOffer(4, 1, 50.0, CashAdjustmentDirection.REQUESTER_PAYS, "Make it 4 kg", 5)
        advanceUntilIdle()
        assertEquals(BarterRequestStatus.COUNTER_OFFERED, detailsVm.uiState.value.request?.status)

        // Simulate requester already accepted counter-offer & confirmed receipt
        repo.requests[0] = repo.requests[0].copy(
            status = BarterRequestStatus.ACCEPTED,
            requesterConfirmedCompletion = true,
            receiverConfirmedCompletion = false
        )
        detailsVm.loadRequest("br_1")
        advanceUntilIdle()

        detailsVm.updateCoordination(BarterCoordinationMethod.LOCAL_MEETUP, "Village Square", "Saturday")
        advanceUntilIdle()
        assertEquals(
            BarterCoordinationMethod.LOCAL_MEETUP,
            detailsVm.uiState.value.request?.deliveryCoordination?.method
        )

        // Receiver confirms completion -> transitions to COMPLETED since requester already confirmed
        detailsVm.confirmCompletion()
        advanceUntilIdle()
        assertEquals(BarterRequestStatus.COMPLETED, detailsVm.uiState.value.request?.status)

        // Flagging works and persists flagReason
        detailsVm.flagIssue("Weight mismatch noticed")
        advanceUntilIdle()
        assertTrue(detailsVm.uiState.value.request?.flaggedForReview == true)
        assertNull(detailsVm.uiState.value.errorMessage)
    }

    @Test
    fun phase9BarterRoutesAreProtectedAndAccessibleToCustomersAndSellers() {
        val barterRoutes = listOf(
            VillageNovaRoute.Barter.route,
            VillageNovaRoute.BarterProductDetails.route,
            VillageNovaRoute.CreateBarterRequest.route,
            VillageNovaRoute.MyBarterRequests.route,
            VillageNovaRoute.BarterRequestDetails.route
        )
        assertTrue(barterRoutes.all { it in VillageNovaRoute.protectedRoutes })
        assertFalse(barterRoutes.any { it in VillageNovaRoute.sellerOnlyRoutes })
    }
}
