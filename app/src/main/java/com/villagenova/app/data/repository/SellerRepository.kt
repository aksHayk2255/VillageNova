package com.villagenova.app.data.repository

import com.villagenova.app.data.local.SellerPreferences
import com.villagenova.app.data.local.VillageNovaDatabaseHelper
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.model.SellerOrder
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Repository contract for seller-owned products, inventory management, and demonstration orders.
 */
interface SellerRepository {
    val products: StateFlow<List<Product>>
    val orders: StateFlow<List<SellerOrder>>
    val lowStockThreshold: StateFlow<Int>

    suspend fun loadSellerWorkspace(sellerId: String, sellerName: String, sellerLocation: String)
    suspend fun getProductForSeller(productId: String, sellerId: String): Product?
    suspend fun createProduct(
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
        barterPreferredCategories: List<String> = emptyList(),
        barterPreferredItems: String? = null,
        barterPartialCashAllowed: Boolean = true
    ): Result<Product>

    suspend fun updateProduct(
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
        barterPreferredCategories: List<String> = emptyList(),
        barterPreferredItems: String? = null,
        barterPartialCashAllowed: Boolean = true
    ): Result<Product>

    suspend fun deleteProduct(productId: String, sellerId: String): Result<Unit>
    suspend fun toggleAvailability(productId: String, sellerId: String): Result<Product>
    suspend fun updateStock(productId: String, sellerId: String, newQuantity: Int): Result<Product>
    suspend fun updateLowStockThreshold(threshold: Int, sellerId: String)
    suspend fun updateOrderStatus(orderId: String, sellerId: String, newStatus: OrderStatus): Result<Unit>
}

/**
 * SQLite-backed implementation of [SellerRepository] enforcing seller ownership checks
 * and persisting products, inventory, and demo orders across app restarts.
 */
class SqliteSellerRepository(
    private val dbHelper: VillageNovaDatabaseHelper,
    private val sellerPreferences: SellerPreferences,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : SellerRepository {

    private val _products = MutableStateFlow<List<Product>>(emptyList())
    override val products: StateFlow<List<Product>> = _products.asStateFlow()

    private val _orders = MutableStateFlow<List<SellerOrder>>(emptyList())
    override val orders: StateFlow<List<SellerOrder>> = _orders.asStateFlow()

    private val _lowStockThreshold = MutableStateFlow(SellerPreferences.DEFAULT_LOW_STOCK_THRESHOLD)
    override val lowStockThreshold: StateFlow<Int> = _lowStockThreshold.asStateFlow()

    override suspend fun loadSellerWorkspace(
        sellerId: String,
        sellerName: String,
        sellerLocation: String
    ) = withContext(ioDispatcher) {
        if (!sellerPreferences.isSellerSeeded(sellerId)) {
            seedInitialSellerWorkspace(sellerId, sellerName, sellerLocation)
            sellerPreferences.markSellerSeeded(sellerId)
        }
        _lowStockThreshold.value = sellerPreferences.getLowStockThreshold()
        _products.value = dbHelper.getProductsForSeller(sellerId)
        _orders.value = dbHelper.getOrdersForSeller(sellerId)
    }

    override suspend fun getProductForSeller(productId: String, sellerId: String): Product? =
        withContext(ioDispatcher) {
            val found = dbHelper.getProductById(productId)
            if (found != null && found.sellerId == sellerId) found else null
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
    ): Result<Product> = withContext(ioDispatcher) {
        val now = System.currentTimeMillis()
        val product = Product(
            id = "sp_${UUID.randomUUID().toString().take(8)}",
            sellerId = sellerId,
            sellerName = sellerName,
            name = name.trim(),
            description = description.trim(),
            category = category.trim(),
            categoryId = SellerCatalogOptions.categoryToId(category),
            categoryIconKey = SellerCatalogOptions.categoryToIconKey(category),
            price = price,
            stock = quantity,
            unit = unit.trim(),
            imagePaths = imagePaths,
            sellerLocation = location.trim(),
            barterAvailable = barterAvailable,
            barterPreference = if (barterAvailable) barterPreferences?.trim()?.ifEmpty { null } else null,
            barterPreferredCategories = if (barterAvailable) barterPreferredCategories else emptyList(),
            barterPreferredItems = if (barterAvailable) barterPreferredItems?.trim()?.ifEmpty { null } else null,
            barterPartialCashAllowed = if (barterAvailable) barterPartialCashAllowed else false,
            badge = if (listingStatus == ListingStatus.DRAFT) "Draft" else null,
            listingStatus = listingStatus,
            createdAt = now,
            updatedAt = now
        )
        dbHelper.upsertProduct(product)
        _products.value = dbHelper.getProductsForSeller(sellerId)
        Result.success(product)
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
    ): Result<Product> = withContext(ioDispatcher) {
        val existing = dbHelper.getProductById(productId)
            ?: return@withContext Result.failure(NoSuchElementException("Listing not found."))
        if (existing.sellerId != sellerId) {
            return@withContext Result.failure(
                SecurityException("Unauthorized: You can only edit your own listings.")
            )
        }

        val updated = existing.copy(
            name = name.trim(),
            description = description.trim(),
            category = category.trim(),
            categoryId = SellerCatalogOptions.categoryToId(category),
            categoryIconKey = SellerCatalogOptions.categoryToIconKey(category),
            price = price,
            stock = quantity,
            unit = unit.trim(),
            imagePaths = imagePaths,
            sellerLocation = location.trim(),
            barterAvailable = barterAvailable,
            barterPreference = if (barterAvailable) barterPreferences?.trim()?.ifEmpty { null } else null,
            barterPreferredCategories = if (barterAvailable) barterPreferredCategories else emptyList(),
            barterPreferredItems = if (barterAvailable) barterPreferredItems?.trim()?.ifEmpty { null } else null,
            barterPartialCashAllowed = if (barterAvailable) barterPartialCashAllowed else false,
            listingStatus = listingStatus,
            updatedAt = System.currentTimeMillis()
        )
        dbHelper.upsertProduct(updated)
        _products.value = dbHelper.getProductsForSeller(sellerId)
        Result.success(updated)
    }

    override suspend fun deleteProduct(productId: String, sellerId: String): Result<Unit> =
        withContext(ioDispatcher) {
            val existing = dbHelper.getProductById(productId)
                ?: return@withContext Result.failure(NoSuchElementException("Listing not found."))
            if (existing.sellerId != sellerId) {
                return@withContext Result.failure(
                    SecurityException("Unauthorized: You can only delete your own listings.")
                )
            }
            dbHelper.deleteProduct(productId, sellerId)
            _products.value = dbHelper.getProductsForSeller(sellerId)
            Result.success(Unit)
        }

    override suspend fun toggleAvailability(productId: String, sellerId: String): Result<Product> =
        withContext(ioDispatcher) {
            val existing = dbHelper.getProductById(productId)
                ?: return@withContext Result.failure(NoSuchElementException("Listing not found."))
            if (existing.sellerId != sellerId) {
                return@withContext Result.failure(
                    SecurityException("Unauthorized: You can only update your own listings.")
                )
            }
            val nextStatus = if (existing.listingStatus == ListingStatus.PUBLISHED) {
                ListingStatus.UNAVAILABLE
            } else {
                ListingStatus.PUBLISHED
            }
            val updated = existing.copy(
                listingStatus = nextStatus,
                updatedAt = System.currentTimeMillis()
            )
            dbHelper.upsertProduct(updated)
            _products.value = dbHelper.getProductsForSeller(sellerId)
            Result.success(updated)
        }

    override suspend fun updateStock(
        productId: String,
        sellerId: String,
        newQuantity: Int
    ): Result<Product> = withContext(ioDispatcher) {
        val existing = dbHelper.getProductById(productId)
            ?: return@withContext Result.failure(NoSuchElementException("Listing not found."))
        if (existing.sellerId != sellerId) {
            return@withContext Result.failure(
                SecurityException("Unauthorized: You can only update inventory for your own listings.")
            )
        }
        val clampedQuantity = newQuantity.coerceAtLeast(0)
        val updated = existing.copy(
            stock = clampedQuantity,
            updatedAt = System.currentTimeMillis()
        )
        dbHelper.upsertProduct(updated)
        _products.value = dbHelper.getProductsForSeller(sellerId)
        Result.success(updated)
    }

    override suspend fun updateLowStockThreshold(threshold: Int, sellerId: String) {
        withContext(ioDispatcher) {
            sellerPreferences.setLowStockThreshold(threshold)
            _lowStockThreshold.value = sellerPreferences.getLowStockThreshold()
        }
    }

    override suspend fun updateOrderStatus(
        orderId: String,
        sellerId: String,
        newStatus: OrderStatus
    ): Result<Unit> = withContext(ioDispatcher) {
        val updatedRows = dbHelper.updateOrderStatus(orderId, sellerId, newStatus)
        if (updatedRows == 0) {
            return@withContext Result.failure(
                SecurityException("Order not found or does not belong to this seller.")
            )
        }
        _orders.value = dbHelper.getOrdersForSeller(sellerId)
        Result.success(Unit)
    }

    private fun seedInitialSellerWorkspace(
        sellerId: String,
        sellerName: String,
        sellerLocation: String
    ) {
        val now = System.currentTimeMillis()
        val safeLocation = sellerLocation.ifBlank { "Kolaripur" }
        val safeSeller = sellerName.ifBlank { "Village Producer" }

        val seedProducts = listOf(
            Product(
                id = "sp_${sellerId}_1",
                sellerId = sellerId,
                sellerName = safeSeller,
                name = "Organic Finger Millet (Ragi)",
                description = "Stone-cleaned heirloom finger millet grown without synthetic fertilizers.",
                category = "Grains & Millets",
                categoryId = SellerCatalogOptions.categoryToId("Grains & Millets"),
                categoryIconKey = SellerCatalogOptions.categoryToIconKey("Grains & Millets"),
                price = 180.0,
                stock = 24,
                unit = "Kilogram",
                imagePaths = listOf("sample://GRAINS"),
                sellerLocation = safeLocation,
                barterAvailable = true,
                barterPreference = "Turmeric or Pulses",
                listingStatus = ListingStatus.PUBLISHED,
                createdAt = now - 86_400_000L * 4,
                updatedAt = now - 86_400_000L * 2
            ),
            Product(
                id = "sp_${sellerId}_2",
                sellerId = sellerId,
                sellerName = safeSeller,
                name = "Pure Raw Forest Honey",
                description = "Unfiltered multiflora honey harvested cleanly in small seasonal batches.",
                category = "Honey & Natural Products",
                categoryId = SellerCatalogOptions.categoryToId("Honey & Natural Products"),
                categoryIconKey = SellerCatalogOptions.categoryToIconKey("Honey & Natural Products"),
                price = 320.0,
                stock = 4,
                unit = "Gram",
                imagePaths = listOf("sample://HONEY"),
                sellerLocation = safeLocation,
                barterAvailable = false,
                barterPreference = null,
                listingStatus = ListingStatus.PUBLISHED,
                createdAt = now - 86_400_000L * 3,
                updatedAt = now - 86_400_000L
            ),
            Product(
                id = "sp_${sellerId}_3",
                sellerId = sellerId,
                sellerName = safeSeller,
                name = "Sun-Dried Village Spice Mix",
                description = "Hand-pounded masala blend prepared for traditional rural kitchens.",
                category = "Homemade Products",
                categoryId = SellerCatalogOptions.categoryToId("Homemade Products"),
                categoryIconKey = SellerCatalogOptions.categoryToIconKey("Homemade Products"),
                price = 150.0,
                stock = 0,
                unit = "Pack",
                imagePaths = listOf("sample://HOMEMADE"),
                sellerLocation = safeLocation,
                barterAvailable = true,
                barterPreference = "Cold-pressed mustard oil",
                listingStatus = ListingStatus.DRAFT,
                createdAt = now - 86_400_000L * 2,
                updatedAt = now - 43_200_000L
            )
        )
        seedProducts.forEach { dbHelper.upsertProduct(it) }

        val seedOrders = listOf(
            SellerOrder(
                id = "ORD-1041",
                sellerId = sellerId,
                productId = "sp_${sellerId}_1",
                productName = "Organic Finger Millet (Ragi)",
                quantity = 3,
                totalAmount = 540.0,
                customerName = "Aarav Verma",
                orderDate = now - 3_600_000L * 5,
                orderStatus = OrderStatus.PENDING
            ),
            SellerOrder(
                id = "ORD-1040",
                sellerId = sellerId,
                productId = "sp_${sellerId}_2",
                productName = "Pure Raw Forest Honey",
                quantity = 2,
                totalAmount = 640.0,
                customerName = "Priya Sharma",
                orderDate = now - 86_400_000L,
                orderStatus = OrderStatus.CONFIRMED
            ),
            SellerOrder(
                id = "ORD-1039",
                sellerId = sellerId,
                productId = "sp_${sellerId}_1",
                productName = "Organic Finger Millet (Ragi)",
                quantity = 5,
                totalAmount = 900.0,
                customerName = "Ramesh Patel",
                orderDate = now - 86_400_000L * 2,
                orderStatus = OrderStatus.SHIPPED
            ),
            SellerOrder(
                id = "ORD-1038",
                sellerId = sellerId,
                productId = "sp_${sellerId}_2",
                productName = "Pure Raw Forest Honey",
                quantity = 1,
                totalAmount = 320.0,
                customerName = "Sunita Rao",
                orderDate = now - 86_400_000L * 4,
                orderStatus = OrderStatus.DELIVERED
            )
        )
        seedOrders.forEach { dbHelper.upsertOrder(it) }
    }
}
