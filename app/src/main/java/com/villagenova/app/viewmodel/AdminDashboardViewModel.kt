package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.model.AdminAnalyticsReport
import com.villagenova.app.data.model.AdminDashboardOverview
import com.villagenova.app.data.model.AdminDateRange
import com.villagenova.app.data.model.AdminManagedBarter
import com.villagenova.app.data.model.AdminManagedProduct
import com.villagenova.app.data.model.AdminManagedUser
import com.villagenova.app.data.model.AdminSection
import com.villagenova.app.data.model.AdminUserDetail
import com.villagenova.app.data.model.AppNotification
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.RiskFlag
import com.villagenova.app.data.repository.AdminRepository
import com.villagenova.app.data.repository.AuthRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminDashboardUiState(
    val activeSection: AdminSection = AdminSection.OVERVIEW,
    val selectedRange: AdminDateRange = AdminDateRange.DAYS_30,
    val adminName: String = "Administrator",
    val adminUserId: String = "",
    val isLoading: Boolean = false,
    val isMutating: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val exportedCsvPayload: Pair<String, String>? = null,

    // Overview
    val overview: AdminDashboardOverview = AdminDashboardOverview(),

    // Users
    val users: List<AdminManagedUser> = emptyList(),
    val userDistricts: List<String> = emptyList(),
    val userSearch: String = "",
    val userRoleFilter: String? = null,
    val userDistrictFilter: String? = null,
    val userStatusFilter: String? = null,
    val selectedUserDetail: AdminUserDetail? = null,

    // Products
    val products: List<AdminManagedProduct> = emptyList(),
    val productCategories: List<String> = emptyList(),
    val productSearch: String = "",
    val productCategoryFilter: String? = null,
    val productDistrictFilter: String = "",
    val productModerationFilter: String? = null,
    val productReportedOnly: Boolean = false,

    // Orders
    val orders: List<Order> = emptyList(),
    val orderSearch: String = "",
    val orderStatusFilter: String? = null,
    val orderPaymentStatusFilter: String? = null,
    val orderPaymentMethodFilter: String? = null,
    val selectedOrder: Order? = null,

    // Barter
    val barterRequests: List<AdminManagedBarter> = emptyList(),
    val barterSearch: String = "",
    val barterStatusFilter: String? = null,
    val barterDisputedOnly: Boolean = false,

    // Risk Flags
    val riskFlags: List<RiskFlag> = emptyList(),
    val riskLevelFilter: String? = null,
    val riskStatusFilter: String? = "OPEN",

    // Notifications
    val notifications: List<AppNotification> = emptyList(),
    val unreadNotificationsCount: Int = 0,

    // Analytics
    val analytics: AdminAnalyticsReport = AdminAnalyticsReport()
)

class AdminDashboardViewModel(
    private val adminRepository: AdminRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AdminDashboardUiState(
            adminName = authRepository.currentUser.value?.fullName.orEmpty().ifBlank { "Administrator" },
            adminUserId = authRepository.currentUser.value?.id.orEmpty()
        )
    )
    val uiState: StateFlow<AdminDashboardUiState> = _uiState.asStateFlow()

    private var usersJob: Job? = null
    private var productsJob: Job? = null
    private var ordersJob: Job? = null
    private var barterJob: Job? = null

    init {
        refreshOverview()
        loadNotifications()
    }

    fun selectSection(section: AdminSection) {
        _uiState.update { it.copy(activeSection = section, errorMessage = null) }
        when (section) {
            AdminSection.OVERVIEW -> refreshOverview()
            AdminSection.USERS -> loadUsers()
            AdminSection.PRODUCTS -> loadProducts()
            AdminSection.ORDERS -> loadOrders()
            AdminSection.BARTER -> loadBarterRequests()
            AdminSection.RISKS -> loadRiskFlags()
            AdminSection.NOTIFICATIONS -> loadNotifications()
            AdminSection.ANALYTICS -> loadAnalytics()
        }
    }

    fun selectDateRange(range: AdminDateRange) {
        _uiState.update { it.copy(selectedRange = range) }
        when (_uiState.value.activeSection) {
            AdminSection.ANALYTICS -> loadAnalytics()
            else -> refreshOverview()
        }
    }

    fun refreshOverview() {
        val range = _uiState.value.selectedRange.apiValue
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            adminRepository.getDashboardOverview(range).fold(
                onSuccess = { data ->
                    _uiState.update { it.copy(isLoading = false, overview = data) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Failed to load overview.")
                    }
                }
            )
        }
    }

    // Users
    fun onUserSearchChange(v: String) {
        _uiState.update { it.copy(userSearch = v) }
        loadUsers(debounceMs = 250L)
    }

    fun onUserRoleFilter(role: String?) {
        val next = if (_uiState.value.userRoleFilter == role) null else role
        _uiState.update { it.copy(userRoleFilter = next) }
        loadUsers()
    }

    fun onUserDistrictFilter(district: String?) {
        val next = if (_uiState.value.userDistrictFilter == district) null else district
        _uiState.update { it.copy(userDistrictFilter = next) }
        loadUsers()
    }

    fun onUserStatusFilter(status: String?) {
        val next = if (_uiState.value.userStatusFilter == status) null else status
        _uiState.update { it.copy(userStatusFilter = next) }
        loadUsers()
    }

    fun loadUsers(debounceMs: Long = 0L) {
        usersJob?.cancel()
        usersJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val s = _uiState.value
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            adminRepository.getUsers(
                search = s.userSearch,
                role = s.userRoleFilter,
                district = s.userDistrictFilter,
                status = s.userStatusFilter
            ).fold(
                onSuccess = { (users, districts) ->
                    _uiState.update { it.copy(isLoading = false, users = users, userDistricts = districts) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Unable to load users.")
                    }
                }
            )
        }
    }

    fun openUserDetail(userId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            adminRepository.getUserDetail(userId).fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(isMutating = false, selectedUserDetail = detail) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isMutating = false, feedbackMessage = err.message ?: "Unable to load user profile.")
                    }
                }
            )
        }
    }

    fun closeUserDetail() {
        _uiState.update { it.copy(selectedUserDetail = null) }
    }

    fun toggleUserActiveStatus(userId: String, activate: Boolean, reason: String) {
        if (userId == _uiState.value.adminUserId && !activate) {
            _uiState.update { it.copy(feedbackMessage = "You cannot suspend your own admin account.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            adminRepository.setUserActiveStatus(userId, activate, reason).fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            selectedUserDetail = it.selectedUserDetail?.takeIf { d -> d.user.id == updated.id }?.copy(user = updated),
                            feedbackMessage = if (updated.isActive) {
                                "${updated.fullName} reactivated."
                            } else {
                                "${updated.fullName} suspended."
                            }
                        )
                    }
                    loadUsers()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isMutating = false, feedbackMessage = err.message ?: "Failed to update account.")
                    }
                }
            )
        }
    }

    // Products
    fun onProductSearchChange(v: String) {
        _uiState.update { it.copy(productSearch = v) }
        loadProducts(debounceMs = 250L)
    }

    fun onProductCategoryFilter(category: String?) {
        val next = if (_uiState.value.productCategoryFilter == category) null else category
        _uiState.update { it.copy(productCategoryFilter = next) }
        loadProducts()
    }

    fun onProductDistrictFilterChange(v: String) {
        _uiState.update { it.copy(productDistrictFilter = v) }
        loadProducts(debounceMs = 250L)
    }

    fun onProductModerationFilter(status: String?) {
        val next = if (_uiState.value.productModerationFilter == status) null else status
        _uiState.update { it.copy(productModerationFilter = next) }
        loadProducts()
    }

    fun onToggleReportedProductsOnly() {
        _uiState.update { it.copy(productReportedOnly = !it.productReportedOnly) }
        loadProducts()
    }

    fun loadProducts(debounceMs: Long = 0L) {
        productsJob?.cancel()
        productsJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val s = _uiState.value
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            adminRepository.getProducts(
                search = s.productSearch,
                category = s.productCategoryFilter,
                district = s.productDistrictFilter.ifBlank { null },
                moderationStatus = s.productModerationFilter,
                reportedOnly = s.productReportedOnly
            ).fold(
                onSuccess = { (products, categories) ->
                    _uiState.update {
                        it.copy(isLoading = false, products = products, productCategories = categories)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Unable to load products.")
                    }
                }
            )
        }
    }

    fun approveProduct(productId: String, note: String = "") {
        runMutation("Product listing approved.", onRefresh = ::loadProducts) {
            adminRepository.approveProduct(productId, note)
        }
    }

    fun rejectProduct(productId: String, reason: String) {
        runMutation("Product listing rejected.", onRefresh = ::loadProducts) {
            adminRepository.rejectProduct(productId, reason)
        }
    }

    fun removeProduct(productId: String, reason: String) {
        runMutation("Product listing removed.", onRefresh = ::loadProducts) {
            adminRepository.removeProduct(productId, reason)
        }
    }

    // Orders
    fun onOrderSearchChange(v: String) {
        _uiState.update { it.copy(orderSearch = v) }
        loadOrders(debounceMs = 250L)
    }

    fun onOrderStatusFilter(status: String?) {
        val next = if (_uiState.value.orderStatusFilter == status) null else status
        _uiState.update { it.copy(orderStatusFilter = next) }
        loadOrders()
    }

    fun onOrderPaymentStatusFilter(status: String?) {
        val next = if (_uiState.value.orderPaymentStatusFilter == status) null else status
        _uiState.update { it.copy(orderPaymentStatusFilter = next) }
        loadOrders()
    }

    fun onOrderPaymentMethodFilter(method: String?) {
        val next = if (_uiState.value.orderPaymentMethodFilter == method) null else method
        _uiState.update { it.copy(orderPaymentMethodFilter = next) }
        loadOrders()
    }

    fun selectOrder(order: Order?) {
        _uiState.update { it.copy(selectedOrder = order) }
    }

    fun loadOrders(debounceMs: Long = 0L) {
        ordersJob?.cancel()
        ordersJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val s = _uiState.value
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            adminRepository.getOrders(
                search = s.orderSearch,
                orderStatus = s.orderStatusFilter,
                paymentStatus = s.orderPaymentStatusFilter,
                paymentMethod = s.orderPaymentMethodFilter
            ).fold(
                onSuccess = { orders ->
                    _uiState.update { it.copy(isLoading = false, orders = orders) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Unable to load orders.")
                    }
                }
            )
        }
    }

    // Barter
    fun onBarterSearchChange(v: String) {
        _uiState.update { it.copy(barterSearch = v) }
        loadBarterRequests(debounceMs = 250L)
    }

    fun onBarterStatusFilter(status: String?) {
        val next = if (_uiState.value.barterStatusFilter == status) null else status
        _uiState.update { it.copy(barterStatusFilter = next) }
        loadBarterRequests()
    }

    fun onToggleBarterDisputedOnly() {
        _uiState.update { it.copy(barterDisputedOnly = !it.barterDisputedOnly) }
        loadBarterRequests()
    }

    fun loadBarterRequests(debounceMs: Long = 0L) {
        barterJob?.cancel()
        barterJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val s = _uiState.value
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            adminRepository.getBarterRequests(
                search = s.barterSearch,
                status = s.barterStatusFilter,
                disputedOnly = s.barterDisputedOnly
            ).fold(
                onSuccess = { list ->
                    _uiState.update { it.copy(isLoading = false, barterRequests = list) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Unable to load barter requests.")
                    }
                }
            )
        }
    }

    fun addBarterNote(requestId: String, note: String) {
        runMutation("Investigation note saved.", onRefresh = ::loadBarterRequests) {
            adminRepository.addBarterNote(requestId, note)
        }
    }

    fun resolveBarterDispute(requestId: String, resolution: String, clearFlag: Boolean) {
        runMutation("Barter dispute resolved.", onRefresh = ::loadBarterRequests) {
            adminRepository.resolveBarterDispute(requestId, resolution, clearFlag)
        }
    }

    // Risk Flags
    fun onRiskLevelFilter(level: String?) {
        val next = if (_uiState.value.riskLevelFilter == level) null else level
        _uiState.update { it.copy(riskLevelFilter = next) }
        loadRiskFlags()
    }

    fun onRiskStatusFilter(status: String?) {
        val next = if (_uiState.value.riskStatusFilter == status) null else status
        _uiState.update { it.copy(riskStatusFilter = next) }
        loadRiskFlags()
    }

    fun loadRiskFlags() {
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            adminRepository.getRiskFlags(risk = s.riskLevelFilter, status = s.riskStatusFilter).fold(
                onSuccess = { flags ->
                    _uiState.update { it.copy(isLoading = false, riskFlags = flags) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Unable to load risk flags.")
                    }
                }
            )
        }
    }

    fun reviewRiskFlag(id: String, note: String) {
        runMutation("Risk flag marked reviewed.", onRefresh = ::loadRiskFlags) {
            adminRepository.reviewRiskFlag(id, note)
        }
    }

    fun dismissRiskFlag(id: String, note: String) {
        runMutation("Risk flag dismissed.", onRefresh = ::loadRiskFlags) {
            adminRepository.dismissRiskFlag(id, note)
        }
    }

    fun escalateRiskFlag(id: String, note: String) {
        runMutation("Risk flag escalated for further review.", onRefresh = ::loadRiskFlags) {
            adminRepository.escalateRiskFlag(id, note)
        }
    }

    // Notifications
    fun loadNotifications() {
        viewModelScope.launch {
            adminRepository.getNotifications().onSuccess { (list, unread) ->
                _uiState.update {
                    it.copy(notifications = list, unreadNotificationsCount = unread)
                }
            }
        }
    }

    fun onNotificationClicked(notification: AppNotification) {
        viewModelScope.launch {
            if (!notification.isRead) {
                adminRepository.markNotificationRead(notification.id)
                _uiState.update { state ->
                    val updated = state.notifications.map {
                        if (it.id == notification.id) it.copy(isRead = true) else it
                    }
                    state.copy(
                        notifications = updated,
                        unreadNotificationsCount = updated.count { !it.isRead }
                    )
                }
            }
            val targetSection = when {
                notification.type.contains("SELLER") || notification.type.contains("USER") -> AdminSection.USERS
                notification.type.contains("PRODUCT") -> AdminSection.PRODUCTS
                notification.type.contains("BARTER") -> AdminSection.BARTER
                notification.type.contains("RISK") -> AdminSection.RISKS
                notification.type.contains("ORDER") -> AdminSection.ORDERS
                else -> AdminSection.OVERVIEW
            }
            selectSection(targetSection)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            adminRepository.markAllNotificationsRead().onSuccess {
                _uiState.update { state ->
                    state.copy(
                        notifications = state.notifications.map { it.copy(isRead = true) },
                        unreadNotificationsCount = 0
                    )
                }
            }
        }
    }

    // Analytics & CSV Export
    fun loadAnalytics() {
        val range = _uiState.value.selectedRange.apiValue
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            adminRepository.getAnalytics(range).fold(
                onSuccess = { report ->
                    _uiState.update { it.copy(isLoading = false, analytics = report) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Unable to load analytics.")
                    }
                }
            )
        }
    }

    fun exportCsv(type: String) {
        val range = _uiState.value.selectedRange.apiValue
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            adminRepository.exportCsv(type, range).fold(
                onSuccess = { csv ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            exportedCsvPayload = "villagenova-$type-$range.csv" to csv,
                            feedbackMessage = "CSV report ready ($type)."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isMutating = false, feedbackMessage = err.message ?: "Export failed.")
                    }
                }
            )
        }
    }

    fun consumeExportedCsv() {
        _uiState.update { it.copy(exportedCsvPayload = null) }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.signOut()
            onSignedOut()
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun runMutation(
        successMessage: String,
        onRefresh: () -> Unit,
        block: suspend () -> Result<Unit>
    ) {
        if (_uiState.value.isMutating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            block().fold(
                onSuccess = {
                    _uiState.update { it.copy(isMutating = false, feedbackMessage = successMessage) }
                    onRefresh()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isMutating = false, feedbackMessage = err.message ?: "Action failed.")
                    }
                }
            )
        }
    }
}
