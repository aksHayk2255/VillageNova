package com.villagenova.app.data.repository

import com.villagenova.app.data.model.AdminAnalyticsReport
import com.villagenova.app.data.model.AdminBarterNote
import com.villagenova.app.data.model.AdminCategoryMetric
import com.villagenova.app.data.model.AdminChartPoint
import com.villagenova.app.data.model.AdminDashboardOverview
import com.villagenova.app.data.model.AdminDistrictMetric
import com.villagenova.app.data.model.AdminManagedBarter
import com.villagenova.app.data.model.AdminManagedProduct
import com.villagenova.app.data.model.AdminManagedUser
import com.villagenova.app.data.model.AdminModerationEntry
import com.villagenova.app.data.model.AdminMonthlyActivityPoint
import com.villagenova.app.data.model.AdminProductReport
import com.villagenova.app.data.model.AdminTopProductMetric
import com.villagenova.app.data.model.AdminUserDetail
import com.villagenova.app.data.model.AppNotification
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.RiskFlag
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.remote.AdminBarterNoteRequest
import com.villagenova.app.data.remote.AdminBarterResolveRequest
import com.villagenova.app.data.remote.AdminProductModerationRequest
import com.villagenova.app.data.remote.AdminUserItemDto
import com.villagenova.app.data.remote.AdminUserStatusRequest
import com.villagenova.app.data.remote.ApiErrorParser
import com.villagenova.app.data.remote.RiskFlagDto
import com.villagenova.app.data.remote.RiskFlagReviewRequest
import com.villagenova.app.data.remote.VillageNovaApiService

interface AdminRepository {
    suspend fun getDashboardOverview(range: String = "30d"): Result<AdminDashboardOverview>

    suspend fun getUsers(
        search: String = "",
        role: String? = null,
        district: String? = null,
        status: String? = null,
        page: Int = 1
    ): Result<Pair<List<AdminManagedUser>, List<String>>>

    suspend fun getUserDetail(userId: String): Result<AdminUserDetail>
    suspend fun setUserActiveStatus(userId: String, isActive: Boolean, reason: String = ""): Result<AdminManagedUser>

    suspend fun getProducts(
        search: String = "",
        category: String? = null,
        district: String? = null,
        moderationStatus: String? = null,
        reportedOnly: Boolean = false,
        page: Int = 1
    ): Result<Pair<List<AdminManagedProduct>, List<String>>>

    suspend fun approveProduct(productId: String, note: String = ""): Result<Unit>
    suspend fun rejectProduct(productId: String, reason: String): Result<Unit>
    suspend fun removeProduct(productId: String, reason: String): Result<Unit>

    suspend fun getOrders(
        search: String = "",
        orderStatus: String? = null,
        paymentStatus: String? = null,
        paymentMethod: String? = null,
        from: String? = null,
        to: String? = null,
        page: Int = 1
    ): Result<List<Order>>

    suspend fun getBarterRequests(
        search: String = "",
        status: String? = null,
        disputedOnly: Boolean = false,
        page: Int = 1
    ): Result<List<AdminManagedBarter>>

    suspend fun addBarterNote(requestId: String, note: String): Result<Unit>
    suspend fun resolveBarterDispute(requestId: String, resolution: String, clearFlag: Boolean = false): Result<Unit>

    suspend fun getRiskFlags(risk: String? = null, status: String? = null): Result<List<RiskFlag>>
    suspend fun reviewRiskFlag(id: String, note: String): Result<Unit>
    suspend fun dismissRiskFlag(id: String, note: String): Result<Unit>
    suspend fun escalateRiskFlag(id: String, note: String): Result<Unit>

    suspend fun getNotifications(): Result<Pair<List<AppNotification>, Int>>
    suspend fun markNotificationRead(id: String): Result<Unit>
    suspend fun markAllNotificationsRead(): Result<Unit>

    suspend fun getAnalytics(range: String = "30d"): Result<AdminAnalyticsReport>
    suspend fun exportCsv(type: String, range: String = "30d"): Result<String>
}

class RemoteAdminRepository(
    private val apiService: VillageNovaApiService
) : AdminRepository {

    private suspend fun <T> safeCall(fallback: String, block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, fallback)))
        }

    override suspend fun getDashboardOverview(range: String): Result<AdminDashboardOverview> =
        safeCall("Unable to load admin dashboard.") {
            val dto = apiService.getAdminDashboard(range).data
                ?: throw IllegalStateException("Admin dashboard response was empty.")
            AdminDashboardOverview(
                range = dto.range,
                totalUsers = dto.users.totalUsers,
                totalCustomers = dto.users.totalCustomers,
                totalSellers = dto.users.totalSellers,
                activeUsers = dto.users.activeUsers,
                suspendedUsers = dto.users.suspendedUsers,
                recentlyRegisteredUsers = dto.users.recentlyRegisteredUsers,
                totalProducts = dto.products.totalProducts,
                activeProducts = dto.products.activeProducts,
                pendingProducts = dto.products.pendingProducts,
                rejectedProducts = dto.products.rejectedProducts,
                outOfStockProducts = dto.products.outOfStockProducts,
                reportedProducts = dto.products.reportedProducts,
                totalOrders = dto.orders.totalOrders,
                pendingOrders = dto.orders.pendingOrders,
                processingOrders = dto.orders.processingOrders,
                shippedOrders = dto.orders.shippedOrders,
                deliveredOrders = dto.orders.deliveredOrders,
                cancelledOrders = dto.orders.cancelledOrders,
                totalOrderValue = dto.orders.totalOrderValue,
                totalBarterRequests = dto.barter.totalRequests,
                pendingBarterRequests = dto.barter.pendingRequests,
                acceptedBarterRequests = dto.barter.acceptedRequests,
                completedBarterExchanges = dto.barter.completedExchanges,
                rejectedBarterRequests = dto.barter.rejectedRequests,
                disputedBarterExchanges = dto.barter.disputedExchanges,
                demoPaymentLabel = dto.payments.demoLabel,
                totalSimulatedTransactions = dto.payments.totalSimulatedTransactions,
                successfulDemoPayments = dto.payments.successfulDemoPayments,
                failedDemoPayments = dto.payments.failedDemoPayments,
                codOrders = dto.payments.codOrders,
                pendingCodPayments = dto.payments.pendingCodPayments,
                openRiskFlags = dto.risks.openFlags,
                escalatedRiskFlags = dto.risks.escalatedFlags,
                highRiskFlags = dto.risks.highRiskFlags,
                userRegistrationsChart = dto.charts.userRegistrations.map { AdminChartPoint(it.label, it.count) },
                orderActivityChart = dto.charts.orderActivity.map { AdminChartPoint(it.label, it.count) },
                categoryDistributionChart = dto.charts.productCategoryDistribution.map { AdminChartPoint(it.label, it.count) },
                monthlyActivityChart = dto.charts.monthlyMarketplaceActivity.map {
                    AdminMonthlyActivityPoint(it.month, it.users, it.orders, it.barters, it.products)
                },
                barterOverviewChart = dto.charts.barterActivityOverview.map { AdminChartPoint(it.label, it.count) }
            )
        }

    override suspend fun getUsers(
        search: String,
        role: String?,
        district: String?,
        status: String?,
        page: Int
    ): Result<Pair<List<AdminManagedUser>, List<String>>> =
        safeCall("Unable to load users.") {
            val dto = apiService.getAdminUsers(
                search = search.trim().ifBlank { null },
                role = role?.takeIf { it.isNotBlank() },
                district = district?.takeIf { it.isNotBlank() },
                status = status?.takeIf { it.isNotBlank() },
                page = page,
                limit = 50
            ).data ?: throw IllegalStateException("Users list was empty.")
            dto.users.map { it.toManagedUser() } to dto.districts
        }

    override suspend fun getUserDetail(userId: String): Result<AdminUserDetail> =
        safeCall("Unable to load user profile.") {
            val dto = apiService.getAdminUserDetails(userId).data
                ?: throw IllegalStateException("User detail was empty.")
            AdminUserDetail(
                user = dto.user.toManagedUser(),
                sellerListings = dto.sellerListings.map { it.toProduct() },
                customerOrders = dto.customerOrders.map { it.toOrder() },
                sellerOrders = dto.sellerOrders.map { it.toOrder() },
                riskFlags = dto.riskFlags.map { it.toRiskFlag() }
            )
        }

    override suspend fun setUserActiveStatus(
        userId: String,
        isActive: Boolean,
        reason: String
    ): Result<AdminManagedUser> =
        safeCall("Unable to update user status.") {
            val dto = apiService.updateAdminUserStatus(
                userId,
                AdminUserStatusRequest(isActive = isActive, reason = reason.trim())
            ).data?.user ?: throw IllegalStateException("User status update returned empty.")
            dto.toManagedUser()
        }

    override suspend fun getProducts(
        search: String,
        category: String?,
        district: String?,
        moderationStatus: String?,
        reportedOnly: Boolean,
        page: Int
    ): Result<Pair<List<AdminManagedProduct>, List<String>>> =
        safeCall("Unable to load products.") {
            val dto = apiService.getAdminProducts(
                search = search.trim().ifBlank { null },
                category = category?.takeIf { it.isNotBlank() },
                district = district?.takeIf { it.isNotBlank() },
                moderationStatus = moderationStatus?.takeIf { it.isNotBlank() },
                reportedOnly = if (reportedOnly) true else null,
                page = page,
                limit = 50
            ).data ?: throw IllegalStateException("Products list was empty.")
            val list = dto.products.map { item ->
                AdminManagedProduct(
                    id = item.id,
                    name = item.name,
                    description = item.description,
                    category = item.category,
                    sellerId = item.sellerId,
                    sellerName = item.sellerName,
                    sellerDistrict = item.sellerDistrict,
                    price = item.price,
                    stock = item.quantity,
                    unit = item.unit,
                    images = item.images,
                    listingStatus = item.listingStatus,
                    moderationStatus = item.moderationStatus,
                    moderationReason = item.moderationReason,
                    createdAt = item.createdAt.orEmpty(),
                    reportCount = item.reportCount,
                    reports = item.reports.map { r ->
                        AdminProductReport(r.id, r.reason, r.reporterName, r.createdAt.orEmpty())
                    },
                    moderationHistory = item.moderationHistory.map { h ->
                        AdminModerationEntry(h.actorName, h.action, h.reason, h.timestamp.orEmpty())
                    }
                )
            }
            list to dto.categories
        }

    override suspend fun approveProduct(productId: String, note: String): Result<Unit> =
        safeCall("Unable to approve listing.") {
            val response = apiService.approveAdminProduct(
                productId,
                AdminProductModerationRequest(reason = note, note = note)
            )
            if (!response.success) error(response.message ?: "Approval failed.")
        }

    override suspend fun rejectProduct(productId: String, reason: String): Result<Unit> =
        safeCall("Unable to reject listing.") {
            val response = apiService.rejectAdminProduct(
                productId,
                AdminProductModerationRequest(reason = reason.trim())
            )
            if (!response.success) error(response.message ?: "Rejection failed.")
        }

    override suspend fun removeProduct(productId: String, reason: String): Result<Unit> =
        safeCall("Unable to remove listing.") {
            val response = apiService.removeAdminProduct(
                productId,
                AdminProductModerationRequest(reason = reason.trim())
            )
            if (!response.success) error(response.message ?: "Removal failed.")
        }

    override suspend fun getOrders(
        search: String,
        orderStatus: String?,
        paymentStatus: String?,
        paymentMethod: String?,
        from: String?,
        to: String?,
        page: Int
    ): Result<List<Order>> =
        safeCall("Unable to load orders.") {
            val dto = apiService.getAdminOrders(
                search = search.trim().ifBlank { null },
                orderStatus = orderStatus?.takeIf { it.isNotBlank() },
                paymentStatus = paymentStatus?.takeIf { it.isNotBlank() },
                paymentMethod = paymentMethod?.takeIf { it.isNotBlank() },
                from = from?.takeIf { it.isNotBlank() },
                to = to?.takeIf { it.isNotBlank() },
                page = page,
                limit = 50
            ).data ?: throw IllegalStateException("Orders list was empty.")
            dto.orders.map { it.toOrder() }
        }

    override suspend fun getBarterRequests(
        search: String,
        status: String?,
        disputedOnly: Boolean,
        page: Int
    ): Result<List<AdminManagedBarter>> =
        safeCall("Unable to load barter requests.") {
            val dto = apiService.getAdminBarterRequests(
                search = search.trim().ifBlank { null },
                status = status?.takeIf { it.isNotBlank() },
                disputedOnly = if (disputedOnly) true else null,
                page = page,
                limit = 50
            ).data ?: throw IllegalStateException("Barter list was empty.")
            dto.requests.map { b ->
                AdminManagedBarter(
                    id = b.id,
                    requesterName = b.requester?.fullName ?: "Member",
                    receiverName = b.receiver?.fullName ?: "Member",
                    offeredProductName = b.offeredProduct?.name ?: "Offered Item",
                    offeredQuantity = b.offeredQuantity,
                    requestedProductName = b.requestedProduct?.name ?: "Requested Item",
                    requestedQuantity = b.requestedQuantity,
                    cashAdjustmentAmount = b.cashAdjustment?.amount ?: 0.0,
                    cashAdjustmentDirection = b.cashAdjustment?.direction ?: "NONE",
                    status = b.status,
                    flaggedForReview = b.flaggedForReview,
                    flagReason = b.flagReason,
                    disputeStatus = b.disputeStatus,
                    disputeResolution = b.disputeResolution,
                    createdAt = b.createdAt.orEmpty(),
                    adminNotes = b.adminNotes.map { n ->
                        AdminBarterNote(n.adminName, n.note, n.timestamp.orEmpty())
                    }
                )
            }
        }

    override suspend fun addBarterNote(requestId: String, note: String): Result<Unit> =
        safeCall("Unable to save admin note.") {
            val response = apiService.addAdminBarterNote(requestId, AdminBarterNoteRequest(note.trim()))
            if (!response.success) error(response.message ?: "Failed to add note.")
        }

    override suspend fun resolveBarterDispute(
        requestId: String,
        resolution: String,
        clearFlag: Boolean
    ): Result<Unit> =
        safeCall("Unable to resolve dispute.") {
            val response = apiService.resolveAdminBarterDispute(
                requestId,
                AdminBarterResolveRequest(resolution = resolution.trim(), clearFlag = clearFlag)
            )
            if (!response.success) error(response.message ?: "Failed to resolve dispute.")
        }

    override suspend fun getRiskFlags(risk: String?, status: String?): Result<List<RiskFlag>> =
        safeCall("Unable to load risk flags.") {
            val flags = apiService.getRiskFlags(risk = risk, status = status).data?.flags
                ?: throw IllegalStateException("Risk flags unavailable.")
            flags.map { it.toRiskFlag() }
        }

    override suspend fun reviewRiskFlag(id: String, note: String): Result<Unit> =
        safeCall("Unable to mark risk flag reviewed.") {
            val res = apiService.reviewRiskFlag(id, RiskFlagReviewRequest(note.trim()))
            if (!res.success) error(res.message ?: "Review failed.")
        }

    override suspend fun dismissRiskFlag(id: String, note: String): Result<Unit> =
        safeCall("Unable to dismiss risk flag.") {
            val res = apiService.dismissRiskFlag(id, RiskFlagReviewRequest(note.trim()))
            if (!res.success) error(res.message ?: "Dismiss failed.")
        }

    override suspend fun escalateRiskFlag(id: String, note: String): Result<Unit> =
        safeCall("Unable to escalate risk flag.") {
            val res = apiService.escalateRiskFlag(id, RiskFlagReviewRequest(note.trim()))
            if (!res.success) error(res.message ?: "Escalation failed.")
        }

    override suspend fun getNotifications(): Result<Pair<List<AppNotification>, Int>> =
        safeCall("Unable to load admin notifications.") {
            val data = apiService.getAdminNotifications().data
            val list = data?.notifications?.map { it.toNotification() }.orEmpty()
            val unread = data?.unreadCount ?: list.count { !it.isRead }
            list to unread
        }

    override suspend fun markNotificationRead(id: String): Result<Unit> =
        safeCall("Unable to update notification.") {
            apiService.markNotificationRead(id)
            Unit
        }

    override suspend fun markAllNotificationsRead(): Result<Unit> =
        safeCall("Unable to mark all notifications read.") {
            apiService.markAllNotificationsRead()
            Unit
        }

    override suspend fun getAnalytics(range: String): Result<AdminAnalyticsReport> =
        safeCall("Unable to load admin analytics.") {
            val dto = apiService.getAdminAnalytics(range).data
                ?: throw IllegalStateException("Analytics response was empty.")
            AdminAnalyticsReport(
                range = dto.range,
                monthlyRegistrations = dto.monthlyRegistrations.map {
                    AdminMonthlyActivityPoint(
                        month = it.month,
                        users = it.total,
                        orders = 0,
                        barters = 0,
                        products = 0
                    )
                },
                districtUsers = dto.districtUserDistribution.map { AdminDistrictMetric(it.district, it.count) },
                districtSellers = dto.districtSellerDistribution.map { AdminDistrictMetric(it.district, it.count) },
                popularCategories = dto.popularCategories.map {
                    AdminCategoryMetric(it.category, it.listedCount, it.unitsSold)
                },
                bestSellingProducts = dto.bestSellingProducts.map {
                    AdminTopProductMetric(it.productId, it.productName, it.category, it.unitsSold, it.revenue)
                },
                totalOrderTrendCount = dto.orderTrends.sumOf { it.orders },
                totalBarterTrendCount = dto.barterCompletionTrends.sumOf { it.total }
            )
        }

    override suspend fun exportCsv(type: String, range: String): Result<String> =
        safeCall("Unable to export CSV report.") {
            apiService.exportAdminCsv(type = type, range = range).string()
        }

    private fun AdminUserItemDto.toManagedUser(): AdminManagedUser {
        val parsedRole = UserRole.entries.firstOrNull {
            it.name.equals(role, ignoreCase = true)
        } ?: UserRole.CUSTOMER
        return AdminManagedUser(
            id = id,
            fullName = fullName,
            email = email,
            mobileNumber = mobileNumber,
            village = village,
            district = district,
            role = parsedRole,
            isActive = isActive,
            suspensionReason = suspensionReason,
            createdAt = createdAt.orEmpty(),
            openRiskFlagsCount = openRiskFlagsCount
        )
    }

    private fun RiskFlagDto.toRiskFlag(): RiskFlag = RiskFlag(
        id = id,
        type = type,
        score = score,
        risk = risk,
        reason = reason,
        userName = userId?.fullName.orEmpty(),
        productName = productId?.name.orEmpty(),
        orderNumber = orderId?.orderNumber.orEmpty(),
        status = status,
        createdAt = createdAt.orEmpty(),
        auditNotes = auditTrail.mapNotNull { it.note.takeIf(String::isNotBlank) }
    )
}
