package com.villagenova.app

import com.villagenova.app.data.local.TokenStorage
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.remote.AcceptBarterRequestBody
import com.villagenova.app.data.remote.AiChatDataDto
import com.villagenova.app.data.remote.AiChatRequest
import com.villagenova.app.data.remote.AiDescriptionDataDto
import com.villagenova.app.data.remote.AiDescriptionRequest
import com.villagenova.app.data.remote.AiImageAssessmentDataDto
import com.villagenova.app.data.remote.AiRecommendationsDataDto
import com.villagenova.app.data.remote.AiTranslateRequest
import com.villagenova.app.data.remote.AiTranslateDataDto
import com.villagenova.app.data.remote.ApiErrorParser
import com.villagenova.app.data.remote.ApiResponse
import com.villagenova.app.data.remote.AuthInterceptor
import com.villagenova.app.data.remote.AuthPayloadDto
import com.villagenova.app.data.remote.AvailabilityRequest
import com.villagenova.app.data.remote.BarterProductsDataDto
import com.villagenova.app.data.remote.BarterRequestWrapperDto
import com.villagenova.app.data.remote.BarterRequestsListDataDto
import com.villagenova.app.data.remote.CancelBarterRequestBody
import com.villagenova.app.data.remote.CancelOrderRequest
import com.villagenova.app.data.remote.CoordinateBarterRequestBody
import com.villagenova.app.data.remote.CounterOfferRequestBody
import com.villagenova.app.data.remote.CreateMyBarterProductBody
import com.villagenova.app.data.remote.CreateOrderRequest
import com.villagenova.app.data.remote.CreateOrdersDataDto
import com.villagenova.app.data.remote.FlagBarterRequestBody
import com.villagenova.app.data.remote.HealthResponseDto
import com.villagenova.app.data.remote.LoginRequest
import com.villagenova.app.data.remote.NotificationWrapperDto
import com.villagenova.app.data.remote.NotificationsDataDto
import com.villagenova.app.data.remote.OrderWrapperDto
import com.villagenova.app.data.remote.OrdersListDataDto
import com.villagenova.app.data.remote.ProductDto
import com.villagenova.app.data.remote.ProductListDataDto
import com.villagenova.app.data.remote.ProductWrapperDto
import com.villagenova.app.data.remote.RegisterRequest
import com.villagenova.app.data.remote.RejectBarterRequestBody
import com.villagenova.app.data.remote.RespondCounterOfferBody
import com.villagenova.app.data.remote.SellerProductsDataDto
import com.villagenova.app.data.remote.StockRequest
import com.villagenova.app.data.remote.UpdateOrderStatusRequest
import com.villagenova.app.data.remote.UserDto
import com.villagenova.app.data.remote.UserWrapperDto
import com.villagenova.app.data.remote.VillageNovaApiService
import com.villagenova.app.data.repository.RemoteMarketplaceRepository
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response as RetrofitResponse

class RemoteIntegrationTest {

    private class InMemoryTokenStorage(private var token: String? = null) : TokenStorage {
        override fun saveToken(token: String) {
            this.token = token
        }

        override fun getToken(): String? = token

        override fun clearToken() {
            this.token = null
        }
    }

    @Test
    fun dtoMappersConvertMongoUserAndCloudinaryProductCleanly() {
        val user = UserDto(
            id = "664f01",
            fullName = "Lakshmi Devi",
            email = "lakshmi@villagenova.app",
            mobileNumber = "",
            village = "Kolaripur",
            district = "Kolar",
            role = "SELLER",
            createdAt = "2026-12-05T10:00:00.000Z"
        ).toUserProfile()

        assertEquals(UserRole.SELLER, user.role)
        assertEquals("lakshmi@villagenova.app", user.email)

        val product = ProductDto(
            id = "prod_mongo_1",
            sellerId = "664f01",
            sellerName = "Lakshmi Devi",
            sellerLocation = "Kolaripur",
            name = "Organic Ragi",
            description = "Stone-cleaned heirloom millet.",
            category = "Grains & Millets",
            price = 180.0,
            quantity = 25,
            unit = "Kilogram",
            images = listOf("https://res.cloudinary.com/demo/image/upload/v1/ragi.jpg"),
            location = "Kolaripur",
            barterAvailable = true,
            barterPreferences = "Turmeric",
            rating = 4.9,
            reviewCount = 84,
            listingStatus = "PUBLISHED",
            createdAt = "2026-12-05T10:00:00.000Z",
            updatedAt = "2026-12-05T10:00:00.000Z"
        ).toProduct()

        assertEquals("https://res.cloudinary.com/demo/image/upload/v1/ragi.jpg", product.imageUrl)
        assertEquals(ListingStatus.PUBLISHED, product.listingStatus)
        assertEquals(25, product.stock)
        assertTrue(product.barterAvailable)
    }

    @Test
    fun apiErrorParserExtractsBackendMessageAndHandlesNetworkErrors() {
        val errorJson = """{"success":false,"message":"Invalid credentials."}"""
        val httpEx = HttpException(
            RetrofitResponse.error<Any>(
                401,
                errorJson.toResponseBody("application/json".toMediaType())
            )
        )
        assertEquals("Invalid credentials.", ApiErrorParser.extractMessage(httpEx))

        val ioMessage = ApiErrorParser.extractMessage(IOException("Connection refused"))
        assertTrue(ioMessage.contains("Unable to reach"))
    }

    @Test
    fun authInterceptorAttachesBearerTokenOnlyWhenPresent() {
        val storage = InMemoryTokenStorage("jwt_abc_123")
        val interceptor = AuthInterceptor(storage)
        var capturedAuthHeader: String? = null

        val client = OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .addInterceptor { chain ->
                capturedAuthHeader = chain.request().header("Authorization")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        client.newCall(Request.Builder().url("http://localhost/api/auth/me").build()).execute().close()
        assertEquals("Bearer jwt_abc_123", capturedAuthHeader)

        storage.clearToken()
        client.newCall(Request.Builder().url("http://localhost/api/auth/me").build()).execute().close()
        assertNull(capturedAuthHeader)
    }

    @Test
    fun remoteMarketplaceRepositoryFetchesAndCachesPublishedProducts() = runTest {
        val fakeApi = object : VillageNovaApiService {
            override suspend fun getHealth() = HealthResponseDto(true, "ok")
            override suspend fun register(request: RegisterRequest): ApiResponse<AuthPayloadDto> = error("unused")
            override suspend fun login(request: LoginRequest): ApiResponse<AuthPayloadDto> = error("unused")
            override suspend fun getMe(): ApiResponse<UserWrapperDto> = error("unused")
            override suspend fun logout(): ApiResponse<Unit> = ApiResponse(true)
            override suspend fun getPublishedProducts(
                page: Int,
                limit: Int,
                category: String?,
                search: String?,
                location: String?,
                district: String?,
                minPrice: Double?,
                maxPrice: Double?,
                barterAvailable: Boolean?,
                availableOnly: Boolean?,
                sort: String?
            ): ApiResponse<ProductListDataDto> = ApiResponse(
                success = true,
                data = ProductListDataDto(
                    products = listOf(
                        ProductDto(
                            id = "m1",
                            sellerId = "s1",
                            sellerName = "Bunkar Collective",
                            name = "Handwoven Khadi Stole",
                            description = "Naturally dyed organic cotton stole.",
                            category = "Handloom",
                            price = 650.0,
                            quantity = 12,
                            unit = "Piece",
                            images = listOf("https://res.cloudinary.com/demo/image/upload/v1/stole.jpg"),
                            location = "Chanderi Kalan",
                            barterAvailable = true,
                            rating = 4.8,
                            reviewCount = 52
                        )
                    )
                )
            )
            override suspend fun getProductById(productId: String): ApiResponse<ProductWrapperDto> = error("unused")
            override suspend fun getSellerProducts(status: String?): ApiResponse<SellerProductsDataDto> = error("unused")
            override suspend fun createProduct(
                fields: Map<String, RequestBody>,
                images: List<MultipartBody.Part>
            ): ApiResponse<ProductWrapperDto> = error("unused")
            override suspend fun updateProduct(
                productId: String,
                fields: Map<String, RequestBody>,
                images: List<MultipartBody.Part>
            ): ApiResponse<ProductWrapperDto> = error("unused")
            override suspend fun deleteProduct(productId: String): ApiResponse<Map<String, String>> = error("unused")
            override suspend fun updateProductAvailability(
                productId: String,
                body: AvailabilityRequest
            ): ApiResponse<ProductWrapperDto> = error("unused")
            override suspend fun updateProductStock(
                productId: String,
                body: StockRequest
            ): ApiResponse<ProductWrapperDto> = error("unused")
            override suspend fun placeOrder(request: CreateOrderRequest): ApiResponse<CreateOrdersDataDto> = error("unused")
            override suspend fun getMyOrders(status: String?): ApiResponse<OrdersListDataDto> = error("unused")
            override suspend fun getSellerOrders(status: String?): ApiResponse<OrdersListDataDto> = error("unused")
            override suspend fun getOrderById(orderId: String): ApiResponse<OrderWrapperDto> = error("unused")
            override suspend fun updateOrderStatus(
                orderId: String,
                body: UpdateOrderStatusRequest
            ): ApiResponse<OrderWrapperDto> = error("unused")
            override suspend fun cancelOrder(
                orderId: String,
                body: CancelOrderRequest
            ): ApiResponse<OrderWrapperDto> = error("unused")
            override suspend fun markCodCollected(orderId: String): ApiResponse<com.villagenova.app.data.remote.CodCollectedDataDto> = error("unused")
            override suspend fun createDemoPayment(
                request: com.villagenova.app.data.remote.PaymentTransactionRequest
            ): ApiResponse<com.villagenova.app.data.remote.PaymentTransactionResultDto> = error("unused")
            override suspend fun completeDemoPayment(
                request: com.villagenova.app.data.remote.PaymentStatusRequest
            ): ApiResponse<com.villagenova.app.data.remote.PaymentTransactionResultDto> = error("unused")
            override suspend fun failDemoPayment(
                request: com.villagenova.app.data.remote.PaymentStatusRequest
            ): ApiResponse<com.villagenova.app.data.remote.PaymentTransactionResultDto> = error("unused")
            override suspend fun getMyPaymentTransactions(): ApiResponse<com.villagenova.app.data.remote.PaymentTransactionsListDto> = error("unused")
            override suspend fun getSellerAnalyticsOverview(): ApiResponse<com.villagenova.app.data.remote.SellerAnalyticsOverviewDto> = error("unused")
            override suspend fun getSellerDemandForecast(): ApiResponse<com.villagenova.app.data.remote.SellerDemandForecastDto> = error("unused")
            override suspend fun getSellerStockRecommendations(): ApiResponse<com.villagenova.app.data.remote.SellerStockRecommendationsDto> = error("unused")
            override suspend fun getSellerAiRecommendations(): ApiResponse<com.villagenova.app.data.remote.SellerAiRecommendationsDto> = error("unused")
            override suspend fun getRiskFlags(
                risk: String?,
                status: String?
            ): ApiResponse<com.villagenova.app.data.remote.RiskFlagsDataDto> = error("unused")
            override suspend fun reviewRiskFlag(
                id: String,
                body: com.villagenova.app.data.remote.RiskFlagReviewRequest
            ): ApiResponse<com.villagenova.app.data.remote.RiskFlagWrapperDto> = error("unused")
            override suspend fun dismissRiskFlag(
                id: String,
                body: com.villagenova.app.data.remote.RiskFlagReviewRequest
            ): ApiResponse<com.villagenova.app.data.remote.RiskFlagWrapperDto> = error("unused")
            override suspend fun escalateRiskFlag(
                id: String,
                body: com.villagenova.app.data.remote.RiskFlagReviewRequest
            ): ApiResponse<com.villagenova.app.data.remote.RiskFlagWrapperDto> = error("unused")
            override suspend fun getAdminDashboard(range: String): ApiResponse<com.villagenova.app.data.remote.AdminDashboardOverviewDto> = error("unused")
            override suspend fun getAdminUsers(
                search: String?,
                role: String?,
                district: String?,
                status: String?,
                page: Int,
                limit: Int
            ): ApiResponse<com.villagenova.app.data.remote.AdminUsersListDto> = error("unused")
            override suspend fun getAdminUserDetails(userId: String): ApiResponse<com.villagenova.app.data.remote.AdminUserDetailDto> = error("unused")
            override suspend fun updateAdminUserStatus(
                userId: String,
                body: com.villagenova.app.data.remote.AdminUserStatusRequest
            ): ApiResponse<com.villagenova.app.data.remote.AdminUserWrapperDto> = error("unused")
            override suspend fun getAdminProducts(
                search: String?,
                category: String?,
                district: String?,
                moderationStatus: String?,
                reportedOnly: Boolean?,
                page: Int,
                limit: Int
            ): ApiResponse<com.villagenova.app.data.remote.AdminProductsListDto> = error("unused")
            override suspend fun approveAdminProduct(
                productId: String,
                body: com.villagenova.app.data.remote.AdminProductModerationRequest
            ): ApiResponse<com.villagenova.app.data.remote.AdminProductWrapperDto> = error("unused")
            override suspend fun rejectAdminProduct(
                productId: String,
                body: com.villagenova.app.data.remote.AdminProductModerationRequest
            ): ApiResponse<com.villagenova.app.data.remote.AdminProductWrapperDto> = error("unused")
            override suspend fun removeAdminProduct(
                productId: String,
                body: com.villagenova.app.data.remote.AdminProductModerationRequest
            ): ApiResponse<com.villagenova.app.data.remote.AdminProductWrapperDto> = error("unused")
            override suspend fun getAdminOrders(
                search: String?,
                orderStatus: String?,
                paymentStatus: String?,
                paymentMethod: String?,
                from: String?,
                to: String?,
                page: Int,
                limit: Int
            ): ApiResponse<com.villagenova.app.data.remote.AdminOrdersListDto> = error("unused")
            override suspend fun getAdminBarterRequests(
                search: String?,
                status: String?,
                disputedOnly: Boolean?,
                page: Int,
                limit: Int
            ): ApiResponse<com.villagenova.app.data.remote.AdminBarterListDto> = error("unused")
            override suspend fun addAdminBarterNote(
                requestId: String,
                body: com.villagenova.app.data.remote.AdminBarterNoteRequest
            ): ApiResponse<com.villagenova.app.data.remote.AdminBarterWrapperDto> = error("unused")
            override suspend fun resolveAdminBarterDispute(
                requestId: String,
                body: com.villagenova.app.data.remote.AdminBarterResolveRequest
            ): ApiResponse<com.villagenova.app.data.remote.AdminBarterWrapperDto> = error("unused")
            override suspend fun getAdminAnalytics(range: String): ApiResponse<com.villagenova.app.data.remote.AdminAnalyticsReportDto> = error("unused")
            override suspend fun exportAdminCsv(type: String, range: String): okhttp3.ResponseBody = error("unused")
            override suspend fun getAdminNotifications(): ApiResponse<NotificationsDataDto> = error("unused")
            override suspend fun getNotifications(): ApiResponse<NotificationsDataDto> = error("unused")
            override suspend fun markNotificationRead(notificationId: String): ApiResponse<NotificationWrapperDto> = error("unused")
            override suspend fun markAllNotificationsRead(): ApiResponse<Unit> = error("unused")
            override suspend fun generateProductDescription(request: AiDescriptionRequest): ApiResponse<AiDescriptionDataDto> = error("unused")
            override suspend fun chatWithAi(request: AiChatRequest): ApiResponse<AiChatDataDto> = error("unused")
            override suspend fun translateText(request: AiTranslateRequest): ApiResponse<AiTranslateDataDto> = error("unused")
            override suspend fun getAiRecommendations(
                location: String?,
                recentProductIds: String?,
                recentCategories: String?,
                searchQueries: String?
            ): ApiResponse<AiRecommendationsDataDto> = error("unused")
            override suspend fun analyzeProductImage(
                image: MultipartBody.Part,
                productName: RequestBody,
                category: RequestBody
            ): ApiResponse<AiImageAssessmentDataDto> = error("unused")
            override suspend fun getBarterProducts(
                category: String?,
                location: String?,
                search: String?,
                sort: String?,
                nearLocation: String?
            ): ApiResponse<BarterProductsDataDto> = error("unused")
            override suspend fun getMyBarterProducts(): ApiResponse<BarterProductsDataDto> = error("unused")
            override suspend fun createMyBarterProduct(body: CreateMyBarterProductBody): ApiResponse<ProductWrapperDto> = error("unused")
            override suspend fun createBarterRequest(
                fields: Map<String, RequestBody>,
                images: List<MultipartBody.Part>
            ): ApiResponse<BarterRequestWrapperDto> = error("unused")
            override suspend fun getSentBarterRequests(status: String?): ApiResponse<BarterRequestsListDataDto> = error("unused")
            override suspend fun getReceivedBarterRequests(status: String?): ApiResponse<BarterRequestsListDataDto> = error("unused")
            override suspend fun getBarterRequestById(requestId: String): ApiResponse<BarterRequestWrapperDto> = error("unused")
            override suspend fun acceptBarterRequest(requestId: String, body: AcceptBarterRequestBody): ApiResponse<BarterRequestWrapperDto> = error("unused")
            override suspend fun rejectBarterRequest(requestId: String, body: RejectBarterRequestBody): ApiResponse<BarterRequestWrapperDto> = error("unused")
            override suspend fun cancelBarterRequest(requestId: String, body: CancelBarterRequestBody): ApiResponse<BarterRequestWrapperDto> = error("unused")
            override suspend fun sendBarterCounterOffer(requestId: String, body: CounterOfferRequestBody): ApiResponse<BarterRequestWrapperDto> = error("unused")
            override suspend fun respondToBarterCounterOffer(requestId: String, body: RespondCounterOfferBody): ApiResponse<BarterRequestWrapperDto> = error("unused")
            override suspend fun updateBarterCoordination(requestId: String, body: CoordinateBarterRequestBody): ApiResponse<BarterRequestWrapperDto> = error("unused")
            override suspend fun completeBarterRequest(requestId: String): ApiResponse<BarterRequestWrapperDto> = error("unused")
            override suspend fun flagBarterRequest(requestId: String, body: FlagBarterRequestBody): ApiResponse<BarterRequestWrapperDto> = error("unused")
        }

        val repo = RemoteMarketplaceRepository(fakeApi)
        val result = repo.fetchPublishedProducts()
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrThrow().size)
        assertEquals("Handwoven Khadi Stole", repo.getFeaturedProducts().first().name)
    }
}
