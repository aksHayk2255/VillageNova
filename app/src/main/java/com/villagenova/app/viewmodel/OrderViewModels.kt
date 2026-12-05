package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.model.AppNotification
import com.villagenova.app.data.model.CartItem
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.PaymentMethod
import com.villagenova.app.data.model.PaymentStatus
import com.villagenova.app.data.model.PaymentTransaction
import com.villagenova.app.data.model.ShippingAddress
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.CartRepository
import com.villagenova.app.data.repository.OrderRepository
import com.villagenova.app.utils.CheckoutValidator
import com.villagenova.app.utils.DeliveryLocationUtils
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the Checkout screen.
 */
data class CheckoutUiState(
    val items: List<CartItem> = emptyList(),
    val fullName: String = "",
    val mobileNumber: String = "",
    val houseName: String = "",
    val village: String = "",
    val district: String = "",
    val pinCode: String = "",
    val latitude: String = "",
    val longitude: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.COD,
    val fullNameError: String? = null,
    val mobileError: String? = null,
    val houseNameError: String? = null,
    val villageError: String? = null,
    val districtError: String? = null,
    val pinCodeError: String? = null,
    val errorMessage: String? = null,
    val isPlacingOrder: Boolean = false,
    val placedOrders: List<Order> = emptyList()
) {
    val subtotal: Double
        get() = items.sumOf { it.subtotal }

    val sellerShipmentCount: Int
        get() = items.groupBy { it.product.sellerId.ifBlank { it.product.sellerName } }.size

    val deliveryCharge: Double
        get() = items
            .groupBy { it.product.sellerId.ifBlank { it.product.sellerName } }
            .values
            .sumOf { sellerItems ->
                val sellerSubtotal = sellerItems.sumOf { it.subtotal }
                if (sellerSubtotal >= 500.0) 0.0 else 30.0
            }

    val totalAmount: Double
        get() = if (items.isEmpty()) 0.0 else subtotal + deliveryCharge
}

class CheckoutViewModel(
    private val cartRepository: CartRepository,
    private val orderRepository: OrderRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private var idempotencyKey: String = UUID.randomUUID().toString()

    private val _uiState = MutableStateFlow(
        CheckoutUiState(
            items = cartRepository.cartItems.value,
            fullName = authRepository.currentUser.value?.fullName.orEmpty(),
            mobileNumber = authRepository.currentUser.value?.mobileNumber.orEmpty(),
            village = authRepository.currentUser.value?.village.orEmpty(),
            district = authRepository.currentUser.value?.district.orEmpty()
        )
    )
    val uiState: StateFlow<CheckoutUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            cartRepository.cartItems.collect { items ->
                _uiState.update { it.copy(items = items) }
            }
        }
    }

    fun onFullNameChange(v: String) = _uiState.update { it.copy(fullName = v, fullNameError = null, errorMessage = null) }
    fun onMobileChange(v: String) = _uiState.update { it.copy(mobileNumber = v, mobileError = null, errorMessage = null) }
    fun onHouseNameChange(v: String) = _uiState.update { it.copy(houseName = v, houseNameError = null, errorMessage = null) }
    fun onVillageChange(v: String) = _uiState.update { it.copy(village = v, villageError = null, errorMessage = null) }
    fun onDistrictChange(v: String) = _uiState.update { it.copy(district = v, districtError = null, errorMessage = null) }
    fun onPinCodeChange(v: String) = _uiState.update { it.copy(pinCode = v, pinCodeError = null, errorMessage = null) }
    fun onLatitudeChange(v: String) = _uiState.update { it.copy(latitude = v, errorMessage = null) }
    fun onLongitudeChange(v: String) = _uiState.update { it.copy(longitude = v, errorMessage = null) }
    fun onLocationSelected(latitude: Double, longitude: Double) = _uiState.update {
        it.copy(latitude = latitude.toString(), longitude = longitude.toString(), errorMessage = null)
    }
    fun onPaymentMethodSelected(method: PaymentMethod) = _uiState.update { it.copy(paymentMethod = method, errorMessage = null) }

    fun placeOrder() {
        val state = _uiState.value
        if (state.isPlacingOrder) return

        if (state.items.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Your cart is empty.") }
            return
        }

        val nameErr = CheckoutValidator.validateFullName(state.fullName)
        val mobileErr = CheckoutValidator.validateMobileNumber(state.mobileNumber)
        val houseErr = CheckoutValidator.validateHouseName(state.houseName)
        val villageErr = CheckoutValidator.validateVillage(state.village)
        val districtErr = CheckoutValidator.validateDistrict(state.district)
        val pinErr = CheckoutValidator.validatePinCode(state.pinCode)
        val locationErr = DeliveryLocationUtils.validate(state.latitude, state.longitude)

        if (listOf(nameErr, mobileErr, houseErr, villageErr, districtErr, pinErr, locationErr).any { it != null }) {
            _uiState.update {
                it.copy(
                    fullNameError = nameErr,
                    mobileError = mobileErr,
                    houseNameError = houseErr,
                    villageError = villageErr,
                    districtError = districtErr,
                    pinCodeError = pinErr,
                    errorMessage = locationErr ?: "Please fix the highlighted delivery address fields."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isPlacingOrder = true, errorMessage = null) }
            val address = ShippingAddress(
                fullName = state.fullName.trim(),
                mobileNumber = state.mobileNumber.trim(),
                houseName = state.houseName.trim(),
                village = state.village.trim(),
                district = state.district.trim(),
                pinCode = state.pinCode.trim(),
                latitude = DeliveryLocationUtils.parse(state.latitude, state.longitude)?.latitude,
                longitude = DeliveryLocationUtils.parse(state.latitude, state.longitude)?.longitude
            )
            orderRepository.placeOrder(
                items = state.items,
                shippingAddress = address,
                paymentMethod = state.paymentMethod,
                idempotencyKey = idempotencyKey
            ).fold(
                onSuccess = { orders ->
                    cartRepository.clearCart()
                    idempotencyKey = UUID.randomUUID().toString()
                    _uiState.update {
                        it.copy(isPlacingOrder = false, placedOrders = orders)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isPlacingOrder = false,
                            errorMessage = err.message ?: "Unable to place order."
                        )
                    }
                }
            )
        }
    }

    fun consumePlacedOrders() {
        _uiState.update { it.copy(placedOrders = emptyList()) }
    }
}

data class DemoPaymentUiState(
    val isLoading: Boolean = true,
    val isProcessing: Boolean = false,
    val transaction: PaymentTransaction? = null,
    val orders: List<Order> = emptyList(),
    val showSimulationActions: Boolean = false,
    val result: PaymentTransaction? = null,
    val errorMessage: String? = null
)

class DemoPaymentViewModel(
    private val orderRepository: OrderRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(DemoPaymentUiState())
    val uiState: StateFlow<DemoPaymentUiState> = _uiState.asStateFlow()
    private var currentOrderIds: List<String> = emptyList()

    fun load(orderIds: List<String>) {
        if (orderIds.isEmpty()) {
            _uiState.update {
                it.copy(isLoading = false, errorMessage = "No orders were provided for payment.")
            }
            return
        }
        if (currentOrderIds == orderIds && _uiState.value.isLoading) return
        currentOrderIds = orderIds
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val orders = mutableListOf<Order>()
            for (id in orderIds) {
                val result = orderRepository.getOrderById(id)
                result.fold(
                    onSuccess = orders::add,
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.message ?: "Unable to load payment orders."
                            )
                        }
                        return@launch
                    }
                )
            }
            _uiState.update { it.copy(orders = orders) }
            createAttempt()
        }
    }

    private suspend fun createAttempt() {
        _uiState.update {
            it.copy(
                isLoading = true,
                isProcessing = false,
                transaction = null,
                result = null,
                showSimulationActions = false,
                errorMessage = null
            )
        }
        orderRepository.createDemoPayment(currentOrderIds, UUID.randomUUID().toString()).fold(
            onSuccess = { transaction ->
                _uiState.update {
                    it.copy(isLoading = false, transaction = transaction, errorMessage = null)
                }
            },
            onFailure = { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to prepare demo payment."
                    )
                }
            }
        )
    }

    fun startDemoPayment() {
        if (_uiState.value.transaction?.status != PaymentStatus.PENDING) return
        _uiState.update { it.copy(showSimulationActions = true) }
    }

    fun simulateSuccess() = simulatePayment(success = true)

    fun simulateFailure() = simulatePayment(success = false)

    private fun simulatePayment(success: Boolean) {
        val transaction = _uiState.value.transaction ?: return
        if (_uiState.value.isProcessing || transaction.status != PaymentStatus.PENDING) return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, errorMessage = null) }
            val result = if (success) {
                orderRepository.completeDemoPayment(transaction.id)
            } else {
                orderRepository.failDemoPayment(transaction.id)
            }
            result.fold(
                onSuccess = { completed ->
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            transaction = completed,
                            result = completed,
                            showSimulationActions = false
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            errorMessage = error.message ?: "Unable to update demo payment."
                        )
                    }
                }
            )
        }
    }

    fun retryPayment() {
        if (_uiState.value.transaction?.status != PaymentStatus.FAILED) return
        viewModelScope.launch { createAttempt() }
    }

    fun retryLoading() {
        if (currentOrderIds.isNotEmpty()) load(currentOrderIds)
    }
}

data class PaymentHistoryUiState(
    val isLoading: Boolean = true,
    val transactions: List<PaymentTransaction> = emptyList(),
    val errorMessage: String? = null
)

class PaymentHistoryViewModel(
    private val orderRepository: OrderRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(PaymentHistoryUiState())
    val uiState: StateFlow<PaymentHistoryUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            orderRepository.getMyPaymentTransactions().fold(
                onSuccess = { transactions ->
                    _uiState.update { it.copy(isLoading = false, transactions = transactions) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to load payment history."
                        )
                    }
                }
            )
        }
    }
}

/**
 * UI state for Customer Order History screen.
 */
data class OrderHistoryUiState(
    val isLoading: Boolean = true,
    val selectedFilter: OrderStatus? = null,
    val orders: List<Order> = emptyList(),
    val errorMessage: String? = null
)

class OrderHistoryViewModel(
    private val orderRepository: OrderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrderHistoryUiState())
    val uiState: StateFlow<OrderHistoryUiState> = _uiState.asStateFlow()

    private var skipNextComposeRefresh = true

    init {
        loadOrders()
    }

    fun onScreenEntered() {
        if (skipNextComposeRefresh) {
            skipNextComposeRefresh = false
            return
        }
        loadOrders()
    }

    fun selectFilter(status: OrderStatus?) {
        val next = if (_uiState.value.selectedFilter == status) null else status
        _uiState.update { it.copy(selectedFilter = next) }
        loadOrders(next)
    }

    fun loadOrders(status: OrderStatus? = _uiState.value.selectedFilter) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            orderRepository.getMyOrders(status).fold(
                onSuccess = { orders ->
                    _uiState.update {
                        it.copy(isLoading = false, orders = orders, errorMessage = null)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load order history."
                        )
                    }
                }
            )
        }
    }
}

/**
 * UI state for Customer Order Details & Tracking Timeline screen.
 */
data class OrderDetailsUiState(
    val isLoading: Boolean = true,
    val isCancelling: Boolean = false,
    val order: Order? = null,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

class OrderDetailsViewModel(
    private val orderRepository: OrderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrderDetailsUiState())
    val uiState: StateFlow<OrderDetailsUiState> = _uiState.asStateFlow()

    fun loadOrder(orderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            orderRepository.getOrderById(orderId).fold(
                onSuccess = { order ->
                    _uiState.update { it.copy(isLoading = false, order = order) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load order."
                        )
                    }
                }
            )
        }
    }

    fun cancelOrder(reason: String = "Cancelled by customer") {
        val order = _uiState.value.order ?: return
        if (_uiState.value.isCancelling || !order.isCancellableByCustomer) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCancelling = true) }
            orderRepository.cancelOrder(order.id, reason).fold(
                onSuccess = { cancelled ->
                    _uiState.update {
                        it.copy(
                            isCancelling = false,
                            order = cancelled,
                            feedbackMessage = "Order ${cancelled.orderNumber} cancelled and stock restored."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isCancelling = false,
                            feedbackMessage = err.message ?: "Unable to cancel order."
                        )
                    }
                }
            )
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

/**
 * UI state for In-App Order Notifications screen.
 */
data class NotificationsUiState(
    val isLoading: Boolean = true,
    val notifications: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val errorMessage: String? = null
)

class NotificationsViewModel(
    private val orderRepository: OrderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    private var skipNextComposeRefresh = true

    init {
        refresh()
    }

    fun onScreenEntered() {
        if (skipNextComposeRefresh) {
            skipNextComposeRefresh = false
            return
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            orderRepository.getNotifications().fold(
                onSuccess = { (list, unread) ->
                    _uiState.update {
                        it.copy(isLoading = false, notifications = list, unreadCount = unread)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load notifications."
                        )
                    }
                }
            )
        }
    }

    fun markRead(notificationId: String) {
        viewModelScope.launch {
            orderRepository.markNotificationRead(notificationId).onSuccess {
                _uiState.update { state ->
                    val updated = state.notifications.map { n ->
                        if (n.id == notificationId) n.copy(isRead = true) else n
                    }
                    state.copy(
                        notifications = updated,
                        unreadCount = updated.count { !it.isRead }
                    )
                }
            }
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            orderRepository.markAllNotificationsRead().onSuccess {
                _uiState.update { state ->
                    state.copy(
                        notifications = state.notifications.map { it.copy(isRead = true) },
                        unreadCount = 0
                    )
                }
            }
        }
    }
}
