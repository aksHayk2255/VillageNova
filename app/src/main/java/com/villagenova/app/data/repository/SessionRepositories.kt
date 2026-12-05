package com.villagenova.app.data.repository

import com.villagenova.app.data.local.AuthPreferences
import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.local.TokenStorage
import com.villagenova.app.data.local.VillageNovaDatabaseHelper
import com.villagenova.app.data.model.CartItem
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.remote.ApiErrorParser
import com.villagenova.app.data.remote.AuthService
import com.villagenova.app.data.remote.LoginRequest
import com.villagenova.app.data.remote.RegisterRequest
import com.villagenova.app.data.remote.VillageNovaApiService
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

/**
 * Repository contract for user session, role persistence, and authentication flows.
 */
interface AuthRepository {
    val currentUser: StateFlow<UserProfile?>
    suspend fun restoreSession(): UserProfile?
    suspend fun getRememberedIdentifier(): String
    suspend fun isRememberMeEnabled(): Boolean
    suspend fun signIn(identifier: String, password: String, rememberMe: Boolean): Result<UserProfile>
    suspend fun register(
        fullName: String,
        identifier: String,
        village: String,
        district: String,
        password: String,
        role: UserRole
    ): Result<UserProfile>
    suspend fun requestPasswordRecovery(identifier: String): Result<String>
    suspend fun signOut()
}

/**
 * Backend API implementation of [AuthRepository] using Retrofit + JWT [TokenStorage]
 * and [AuthPreferences] for Remember Me & offline session metadata.
 */
class RemoteAuthRepository(
    private val apiService: VillageNovaApiService,
    private val tokenStorage: TokenStorage,
    private val authPreferences: AuthPreferences,
    private val onSignOutCleanup: (() -> Unit)? = null
) : AuthRepository {

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun handleSessionExpired() {
        tokenStorage.clearToken()
        _currentUser.value = null
        onSignOutCleanup?.invoke()
        cleanupScope.launch {
            authPreferences.clearSession()
        }
    }

    override suspend fun restoreSession(): UserProfile? {
        val token = tokenStorage.getToken()
        if (token.isNullOrBlank()) {
            authPreferences.clearSession()
            _currentUser.value = null
            return null
        }

        return try {
            val response = apiService.getMe()
            val user = response.data?.user?.toUserProfile()
            if (response.success && user != null) {
                authPreferences.saveSession(user, authPreferences.isRememberMeEnabled())
                _currentUser.value = user
                user
            } else {
                tokenStorage.clearToken()
                authPreferences.clearSession()
                _currentUser.value = null
                null
            }
        } catch (http: HttpException) {
            if (http.code() == 401 || http.code() == 403) {
                tokenStorage.clearToken()
                authPreferences.clearSession()
                _currentUser.value = null
                null
            } else {
                authPreferences.loadPersistedSession()?.also { _currentUser.value = it }
            }
        } catch (_io: IOException) {
            // Keep persisted session if device is temporarily offline and Remember Me was active
            authPreferences.loadPersistedSession()?.also { _currentUser.value = it }
        }
    }

    override suspend fun getRememberedIdentifier(): String =
        authPreferences.getRememberedIdentifier()

    override suspend fun isRememberMeEnabled(): Boolean =
        authPreferences.isRememberMeEnabled()

    override suspend fun signIn(
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<UserProfile> {
        return try {
            val response = apiService.login(
                LoginRequest(
                    identifier = identifier.trim(),
                    password = password
                )
            )
            val payload = response.data
                ?: return Result.failure(IllegalStateException(response.message ?: "Login failed."))
            val user = payload.user.toUserProfile()
            tokenStorage.saveToken(payload.token)
            authPreferences.saveSession(user, rememberMe)
            _currentUser.value = user
            Result.success(user)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, "Unable to sign in.")))
        }
    }

    override suspend fun register(
        fullName: String,
        identifier: String,
        village: String,
        district: String,
        password: String,
        role: UserRole
    ): Result<UserProfile> {
        if (role == UserRole.ADMIN) {
            return Result.failure(
                IllegalArgumentException("Administrator accounts cannot be created via public registration.")
            )
        }
        return try {
            val response = apiService.register(
                RegisterRequest(
                    fullName = fullName.trim(),
                    identifier = identifier.trim(),
                    village = village.trim(),
                    district = district.trim(),
                    password = password,
                    role = role.name
                )
            )
            val payload = response.data
                ?: return Result.failure(
                    IllegalStateException(response.message ?: "Registration failed.")
                )
            val user = payload.user.toUserProfile()
            tokenStorage.saveToken(payload.token)
            authPreferences.saveSession(user, rememberMe = true)
            _currentUser.value = user
            Result.success(user)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, "Registration failed.")))
        }
    }

    override suspend fun requestPasswordRecovery(identifier: String): Result<String> =
        Result.success(
            "Password recovery preview submitted for ${identifier.trim()}. Real email/SMS verification is not implemented in this phase."
        )

    override suspend fun signOut() {
        // Clear local credentials, cached user state, and activity trackers immediately
        tokenStorage.clearToken()
        authPreferences.clearSession()
        onSignOutCleanup?.invoke()
        _currentUser.value = null
        cleanupScope.launch {
            runCatching { apiService.logout() }
        }
    }
}

/**
 * Local demonstration implementation kept for unit tests and explicit offline development mode.
 */
class LocalAuthRepository(
    private val authService: AuthService,
    private val authPreferences: AuthPreferences
) : AuthRepository {

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    override suspend fun restoreSession(): UserProfile? {
        val restored = authPreferences.loadPersistedSession()
        _currentUser.value = restored
        return restored
    }

    override suspend fun getRememberedIdentifier(): String =
        authPreferences.getRememberedIdentifier()

    override suspend fun isRememberMeEnabled(): Boolean =
        authPreferences.isRememberMeEnabled()

    override suspend fun signIn(
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<UserProfile> {
        val result = authService.signIn(identifier, password)
        result.onSuccess { user ->
            authPreferences.saveSession(user, rememberMe)
            _currentUser.value = user
        }
        return result
    }

    override suspend fun register(
        fullName: String,
        identifier: String,
        village: String,
        district: String,
        password: String,
        role: UserRole
    ): Result<UserProfile> {
        val result = authService.register(
            fullName = fullName,
            identifier = identifier,
            village = village,
            district = district,
            password = password,
            role = role
        )
        result.onSuccess { user ->
            authPreferences.saveSession(user, rememberMe = true)
            _currentUser.value = user
        }
        return result
    }

    override suspend fun requestPasswordRecovery(identifier: String): Result<String> =
        authService.requestPasswordRecovery(identifier)

    override suspend fun signOut() {
        authService.signOut()
        authPreferences.clearSession()
        _currentUser.value = null
    }
}

/**
 * Repository contract for managing shopping cart items with stock & availability validation.
 */
interface CartRepository {
    val cartItems: StateFlow<List<CartItem>>
    fun addProduct(product: Product, quantity: Int = 1): Result<Unit>
    fun updateQuantity(productId: String, quantity: Int): Result<Unit>
    fun removeProduct(productId: String)
    fun clearCart()
}

private fun validateCartAddition(
    currentItems: List<CartItem>,
    product: Product,
    quantityToAdd: Int
): Result<Int> {
    if (quantityToAdd <= 0) {
        return Result.failure(IllegalArgumentException("Quantity must be greater than zero."))
    }
    if (!product.inStock) {
        return Result.failure(
            IllegalStateException("${product.name} is currently unavailable or out of stock.")
        )
    }
    val existingQty = currentItems.firstOrNull { it.product.id == product.id }?.quantity ?: 0
    val nextQty = existingQty + quantityToAdd
    if (nextQty > product.stock) {
        return Result.failure(
            IllegalStateException("Only ${product.stock} unit(s) of ${product.name} available in stock.")
        )
    }
    return Result.success(nextQty)
}

/**
 * SQLite-backed cart repository persisting items per authenticated user.
 */
class PersistentCartRepository(
    private val dbHelper: VillageNovaDatabaseHelper,
    private val authRepository: AuthRepository
) : CartRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    override val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    init {
        scope.launch {
            authRepository.currentUser.collect { user ->
                _cartItems.value = if (user != null) {
                    dbHelper.getCartItems(user.id)
                } else {
                    emptyList()
                }
            }
        }
    }

    override fun addProduct(product: Product, quantity: Int): Result<Unit> {
        val validation = validateCartAddition(_cartItems.value, product, quantity)
        if (validation.isFailure) {
            return Result.failure(validation.exceptionOrNull()!!)
        }
        val nextQty = validation.getOrThrow()
        val updatedItem = CartItem(product = product, quantity = nextQty)

        _cartItems.update { current ->
            val exists = current.any { it.product.id == product.id }
            if (exists) {
                current.map { if (it.product.id == product.id) updatedItem else it }
            } else {
                current + updatedItem
            }
        }

        val userId = authRepository.currentUser.value?.id
        if (userId != null) {
            scope.launch { dbHelper.upsertCartItem(userId, updatedItem) }
        }
        return Result.success(Unit)
    }

    override fun updateQuantity(productId: String, quantity: Int): Result<Unit> {
        if (quantity <= 0) {
            removeProduct(productId)
            return Result.success(Unit)
        }
        val existing = _cartItems.value.firstOrNull { it.product.id == productId }
            ?: return Result.failure(NoSuchElementException("Item not found in cart."))

        if (!existing.product.inStock) {
            return Result.failure(
                IllegalStateException("${existing.product.name} is currently unavailable.")
            )
        }
        if (quantity > existing.product.stock) {
            return Result.failure(
                IllegalStateException(
                    "Only ${existing.product.stock} unit(s) of ${existing.product.name} in stock."
                )
            )
        }

        val updated = existing.copy(quantity = quantity)
        _cartItems.update { current ->
            current.map { if (it.product.id == productId) updated else it }
        }

        val userId = authRepository.currentUser.value?.id
        if (userId != null) {
            scope.launch { dbHelper.upsertCartItem(userId, updated) }
        }
        return Result.success(Unit)
    }

    override fun removeProduct(productId: String) {
        _cartItems.update { current -> current.filterNot { it.product.id == productId } }
        val userId = authRepository.currentUser.value?.id
        if (userId != null) {
            scope.launch { dbHelper.deleteCartItem(userId, productId) }
        }
    }

    override fun clearCart() {
        _cartItems.value = emptyList()
        val userId = authRepository.currentUser.value?.id
        if (userId != null) {
            scope.launch { dbHelper.clearCartForUser(userId) }
        }
    }
}

/**
 * In-memory cart repository used in JVM unit tests.
 */
class InMemoryCartRepository : CartRepository {
    private val _cartItems = MutableStateFlow(
        listOf(
            CartItem(product = SeedDataSource.products.first(), quantity = 1),
            CartItem(product = SeedDataSource.products[2], quantity = 1)
        )
    )
    override val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    override fun addProduct(product: Product, quantity: Int): Result<Unit> {
        val validation = validateCartAddition(_cartItems.value, product, quantity)
        if (validation.isFailure) {
            return Result.failure(validation.exceptionOrNull()!!)
        }
        val nextQty = validation.getOrThrow()
        _cartItems.update { current ->
            val existing = current.find { it.product.id == product.id }
            if (existing != null) {
                current.map { item ->
                    if (item.product.id == product.id) item.copy(quantity = nextQty) else item
                }
            } else {
                current + CartItem(product = product, quantity = nextQty)
            }
        }
        return Result.success(Unit)
    }

    override fun updateQuantity(productId: String, quantity: Int): Result<Unit> {
        if (quantity <= 0) {
            removeProduct(productId)
            return Result.success(Unit)
        }
        val existing = _cartItems.value.firstOrNull { it.product.id == productId }
            ?: return Result.failure(NoSuchElementException("Item not found in cart."))
        if (!existing.product.inStock) {
            return Result.failure(IllegalStateException("${existing.product.name} is unavailable."))
        }
        if (quantity > existing.product.stock) {
            return Result.failure(
                IllegalStateException("Only ${existing.product.stock} unit(s) available in stock.")
            )
        }
        _cartItems.update { current ->
            current.map { item ->
                if (item.product.id == productId) item.copy(quantity = quantity) else item
            }
        }
        return Result.success(Unit)
    }

    override fun removeProduct(productId: String) {
        _cartItems.update { current -> current.filterNot { it.product.id == productId } }
    }

    override fun clearCart() {
        _cartItems.value = emptyList()
    }
}
