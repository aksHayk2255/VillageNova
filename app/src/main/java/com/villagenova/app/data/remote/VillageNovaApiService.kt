package com.villagenova.app.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit service contract for the VillageNova Node.js/Express backend API.
 */
interface VillageNovaApiService {

    @GET("health")
    suspend fun getHealth(): HealthResponseDto

    // Authentication
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): ApiResponse<AuthPayloadDto>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): ApiResponse<AuthPayloadDto>

    @GET("auth/me")
    suspend fun getMe(): ApiResponse<UserWrapperDto>

    @POST("auth/logout")
    suspend fun logout(): ApiResponse<Unit>

    // Customer Products
    @GET("products")
    suspend fun getPublishedProducts(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 30,
        @Query("category") category: String? = null,
        @Query("search") search: String? = null,
        @Query("location") location: String? = null,
        @Query("district") district: String? = null,
        @Query("minPrice") minPrice: Double? = null,
        @Query("maxPrice") maxPrice: Double? = null,
        @Query("barterAvailable") barterAvailable: Boolean? = null,
        @Query("availableOnly") availableOnly: Boolean? = null,
        @Query("sort") sort: String? = null
    ): ApiResponse<ProductListDataDto>

    @GET("products/{id}")
    suspend fun getProductById(@Path("id") productId: String): ApiResponse<ProductWrapperDto>

    // Seller Products
    @GET("products/seller/my-products")
    suspend fun getSellerProducts(
        @Query("status") status: String? = null
    ): ApiResponse<SellerProductsDataDto>

    @Multipart
    @POST("products")
    suspend fun createProduct(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part images: List<MultipartBody.Part>
    ): ApiResponse<ProductWrapperDto>

    @Multipart
    @PUT("products/{id}")
    suspend fun updateProduct(
        @Path("id") productId: String,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part images: List<MultipartBody.Part>
    ): ApiResponse<ProductWrapperDto>

    @DELETE("products/{id}")
    suspend fun deleteProduct(@Path("id") productId: String): ApiResponse<Map<String, String>>

    @PATCH("products/{id}/availability")
    suspend fun updateProductAvailability(
        @Path("id") productId: String,
        @Body body: AvailabilityRequest
    ): ApiResponse<ProductWrapperDto>

    @PATCH("products/{id}/stock")
    suspend fun updateProductStock(
        @Path("id") productId: String,
        @Body body: StockRequest
    ): ApiResponse<ProductWrapperDto>

    // Orders
    @POST("orders")
    suspend fun placeOrder(@Body request: CreateOrderRequest): ApiResponse<CreateOrdersDataDto>

    @GET("orders/my-orders")
    suspend fun getMyOrders(@Query("status") status: String? = null): ApiResponse<OrdersListDataDto>

    @GET("orders/seller/orders")
    suspend fun getSellerOrders(
        @Query("status") status: String? = null
    ): ApiResponse<OrdersListDataDto>

    // Seller analytics
    @GET("analytics/seller/overview")
    suspend fun getSellerAnalyticsOverview(): ApiResponse<SellerAnalyticsOverviewDto>

    @GET("analytics/seller/demand-forecast")
    suspend fun getSellerDemandForecast(): ApiResponse<SellerDemandForecastDto>

    @GET("analytics/seller/stock-recommendations")
    suspend fun getSellerStockRecommendations(): ApiResponse<SellerStockRecommendationsDto>

    @GET("analytics/seller/ai-recommendations")
    suspend fun getSellerAiRecommendations(): ApiResponse<SellerAiRecommendationsDto>

    // Admin risk review & marketplace management (Phase 11 + Phase 13)
    @GET("admin/risk-flags")
    suspend fun getRiskFlags(
        @Query("risk") risk: String? = null,
        @Query("status") status: String? = null
    ): ApiResponse<RiskFlagsDataDto>

    @PATCH("admin/risk-flags/{id}/review")
    suspend fun reviewRiskFlag(
        @Path("id") id: String,
        @Body body: RiskFlagReviewRequest
    ): ApiResponse<RiskFlagWrapperDto>

    @PATCH("admin/risk-flags/{id}/dismiss")
    suspend fun dismissRiskFlag(
        @Path("id") id: String,
        @Body body: RiskFlagReviewRequest
    ): ApiResponse<RiskFlagWrapperDto>

    @PATCH("admin/risk-flags/{id}/escalate")
    suspend fun escalateRiskFlag(
        @Path("id") id: String,
        @Body body: RiskFlagReviewRequest
    ): ApiResponse<RiskFlagWrapperDto>

    @GET("admin/dashboard")
    suspend fun getAdminDashboard(
        @Query("range") range: String = "30d"
    ): ApiResponse<AdminDashboardOverviewDto>

    @GET("admin/users")
    suspend fun getAdminUsers(
        @Query("search") search: String? = null,
        @Query("role") role: String? = null,
        @Query("district") district: String? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 30
    ): ApiResponse<AdminUsersListDto>

    @GET("admin/users/{id}")
    suspend fun getAdminUserDetails(
        @Path("id") userId: String
    ): ApiResponse<AdminUserDetailDto>

    @PATCH("admin/users/{id}/status")
    suspend fun updateAdminUserStatus(
        @Path("id") userId: String,
        @Body body: AdminUserStatusRequest
    ): ApiResponse<AdminUserWrapperDto>

    @GET("admin/products")
    suspend fun getAdminProducts(
        @Query("search") search: String? = null,
        @Query("category") category: String? = null,
        @Query("district") district: String? = null,
        @Query("moderationStatus") moderationStatus: String? = null,
        @Query("reportedOnly") reportedOnly: Boolean? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 30
    ): ApiResponse<AdminProductsListDto>

    @PATCH("admin/products/{id}/approve")
    suspend fun approveAdminProduct(
        @Path("id") productId: String,
        @Body body: AdminProductModerationRequest = AdminProductModerationRequest()
    ): ApiResponse<AdminProductWrapperDto>

    @PATCH("admin/products/{id}/reject")
    suspend fun rejectAdminProduct(
        @Path("id") productId: String,
        @Body body: AdminProductModerationRequest
    ): ApiResponse<AdminProductWrapperDto>

    @PATCH("admin/products/{id}/remove")
    suspend fun removeAdminProduct(
        @Path("id") productId: String,
        @Body body: AdminProductModerationRequest
    ): ApiResponse<AdminProductWrapperDto>

    @GET("admin/orders")
    suspend fun getAdminOrders(
        @Query("search") search: String? = null,
        @Query("orderStatus") orderStatus: String? = null,
        @Query("paymentStatus") paymentStatus: String? = null,
        @Query("paymentMethod") paymentMethod: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 30
    ): ApiResponse<AdminOrdersListDto>

    @GET("admin/barter")
    suspend fun getAdminBarterRequests(
        @Query("search") search: String? = null,
        @Query("status") status: String? = null,
        @Query("disputedOnly") disputedOnly: Boolean? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 30
    ): ApiResponse<AdminBarterListDto>

    @POST("admin/barter/{id}/notes")
    suspend fun addAdminBarterNote(
        @Path("id") requestId: String,
        @Body body: AdminBarterNoteRequest
    ): ApiResponse<AdminBarterWrapperDto>

    @PATCH("admin/barter/{id}/resolve")
    suspend fun resolveAdminBarterDispute(
        @Path("id") requestId: String,
        @Body body: AdminBarterResolveRequest
    ): ApiResponse<AdminBarterWrapperDto>

    @GET("admin/analytics")
    suspend fun getAdminAnalytics(
        @Query("range") range: String = "30d"
    ): ApiResponse<AdminAnalyticsReportDto>

    @GET("admin/reports/export")
    suspend fun exportAdminCsv(
        @Query("type") type: String = "analytics",
        @Query("range") range: String = "30d"
    ): ResponseBody

    @GET("admin/notifications")
    suspend fun getAdminNotifications(): ApiResponse<NotificationsDataDto>

    @GET("orders/{id}")
    suspend fun getOrderById(@Path("id") orderId: String): ApiResponse<OrderWrapperDto>

    @PATCH("orders/{id}/status")
    suspend fun updateOrderStatus(
        @Path("id") orderId: String,
        @Body body: UpdateOrderStatusRequest
    ): ApiResponse<OrderWrapperDto>

    @PATCH("orders/{id}/cancel")
    suspend fun cancelOrder(
        @Path("id") orderId: String,
        @Body body: CancelOrderRequest
    ): ApiResponse<OrderWrapperDto>

    @PATCH("orders/{id}/cod-collected")
    suspend fun markCodCollected(@Path("id") orderId: String): ApiResponse<CodCollectedDataDto>

    @POST("payments/demo/create")
    suspend fun createDemoPayment(
        @Body request: PaymentTransactionRequest
    ): ApiResponse<PaymentTransactionResultDto>

    @POST("payments/demo/complete")
    suspend fun completeDemoPayment(
        @Body request: PaymentStatusRequest
    ): ApiResponse<PaymentTransactionResultDto>

    @POST("payments/demo/fail")
    suspend fun failDemoPayment(
        @Body request: PaymentStatusRequest
    ): ApiResponse<PaymentTransactionResultDto>

    @GET("payments/my-transactions")
    suspend fun getMyPaymentTransactions(): ApiResponse<PaymentTransactionsListDto>

    // Notifications
    @GET("notifications")
    suspend fun getNotifications(): ApiResponse<NotificationsDataDto>

    @PATCH("notifications/{id}/read")
    suspend fun markNotificationRead(
        @Path("id") notificationId: String
    ): ApiResponse<NotificationWrapperDto>

    @PATCH("notifications/read-all")
    suspend fun markAllNotificationsRead(): ApiResponse<Unit>

    // AI Integration (Phase 8)
    @POST("ai/generate-description")
    suspend fun generateProductDescription(
        @Body request: AiDescriptionRequest
    ): ApiResponse<AiDescriptionDataDto>

    @POST("ai/chat")
    suspend fun chatWithAi(
        @Body request: AiChatRequest
    ): ApiResponse<AiChatDataDto>

    @POST("ai/translate")
    suspend fun translateText(
        @Body request: AiTranslateRequest
    ): ApiResponse<AiTranslateDataDto>

    @GET("ai/recommendations")
    suspend fun getAiRecommendations(
        @Query("location") location: String? = null,
        @Query("recentProductIds") recentProductIds: String? = null,
        @Query("recentCategories") recentCategories: String? = null,
        @Query("searchQueries") searchQueries: String? = null
    ): ApiResponse<AiRecommendationsDataDto>

    @Multipart
    @POST("ai/analyze-product-image")
    suspend fun analyzeProductImage(
        @Part image: MultipartBody.Part,
        @Part("productName") productName: RequestBody,
        @Part("category") category: RequestBody
    ): ApiResponse<AiImageAssessmentDataDto>

    // Barter & Goods Exchange (Phase 9)
    @GET("barter/products")
    suspend fun getBarterProducts(
        @Query("category") category: String? = null,
        @Query("location") location: String? = null,
        @Query("search") search: String? = null,
        @Query("sort") sort: String? = "recent",
        @Query("nearLocation") nearLocation: String? = null
    ): ApiResponse<BarterProductsDataDto>

    @GET("barter/my-products")
    suspend fun getMyBarterProducts(): ApiResponse<BarterProductsDataDto>

    @POST("barter/my-products")
    suspend fun createMyBarterProduct(
        @Body body: CreateMyBarterProductBody
    ): ApiResponse<ProductWrapperDto>

    @Multipart
    @POST("barter/requests")
    suspend fun createBarterRequest(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part images: List<MultipartBody.Part>
    ): ApiResponse<BarterRequestWrapperDto>

    @GET("barter/requests/sent")
    suspend fun getSentBarterRequests(
        @Query("status") status: String? = null
    ): ApiResponse<BarterRequestsListDataDto>

    @GET("barter/requests/received")
    suspend fun getReceivedBarterRequests(
        @Query("status") status: String? = null
    ): ApiResponse<BarterRequestsListDataDto>

    @GET("barter/requests/{id}")
    suspend fun getBarterRequestById(
        @Path("id") requestId: String
    ): ApiResponse<BarterRequestWrapperDto>

    @PATCH("barter/requests/{id}/accept")
    suspend fun acceptBarterRequest(
        @Path("id") requestId: String,
        @Body body: AcceptBarterRequestBody
    ): ApiResponse<BarterRequestWrapperDto>

    @PATCH("barter/requests/{id}/reject")
    suspend fun rejectBarterRequest(
        @Path("id") requestId: String,
        @Body body: RejectBarterRequestBody
    ): ApiResponse<BarterRequestWrapperDto>

    @PATCH("barter/requests/{id}/cancel")
    suspend fun cancelBarterRequest(
        @Path("id") requestId: String,
        @Body body: CancelBarterRequestBody
    ): ApiResponse<BarterRequestWrapperDto>

    @POST("barter/requests/{id}/counter-offer")
    suspend fun sendBarterCounterOffer(
        @Path("id") requestId: String,
        @Body body: CounterOfferRequestBody
    ): ApiResponse<BarterRequestWrapperDto>

    @PATCH("barter/requests/{id}/respond-counter")
    suspend fun respondToBarterCounterOffer(
        @Path("id") requestId: String,
        @Body body: RespondCounterOfferBody
    ): ApiResponse<BarterRequestWrapperDto>

    @PATCH("barter/requests/{id}/coordinate")
    suspend fun updateBarterCoordination(
        @Path("id") requestId: String,
        @Body body: CoordinateBarterRequestBody
    ): ApiResponse<BarterRequestWrapperDto>

    @PATCH("barter/requests/{id}/complete")
    suspend fun completeBarterRequest(
        @Path("id") requestId: String
    ): ApiResponse<BarterRequestWrapperDto>

    @PATCH("barter/requests/{id}/flag")
    suspend fun flagBarterRequest(
        @Path("id") requestId: String,
        @Body body: FlagBarterRequestBody
    ): ApiResponse<BarterRequestWrapperDto>
}
