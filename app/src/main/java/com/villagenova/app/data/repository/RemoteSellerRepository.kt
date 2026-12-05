package com.villagenova.app.data.repository

import com.villagenova.app.data.local.SellerPreferences
import com.villagenova.app.data.local.VillageNovaDatabaseHelper
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerOrder
import com.villagenova.app.data.remote.ApiErrorParser
import com.villagenova.app.data.remote.AvailabilityRequest
import com.villagenova.app.data.remote.StockRequest
import com.villagenova.app.data.remote.VillageNovaApiService
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray

/**
 * Backend-integrated [SellerRepository] that persists Seller products in MongoDB + Cloudinary
 * via [VillageNovaApiService], caching listings and local demo orders in SQLite.
 */
class RemoteSellerRepository(
    private val apiService: VillageNovaApiService,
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

    fun clearCache() {
        _products.value = emptyList()
        _orders.value = emptyList()
    }

    override suspend fun loadSellerWorkspace(
        sellerId: String,
        sellerName: String,
        sellerLocation: String
    ) = withContext(ioDispatcher) {
        _lowStockThreshold.value = sellerPreferences.getLowStockThreshold()

        if (!sellerPreferences.isSellerSeeded(sellerId)) {
            seedDemoOrdersOnly(sellerId)
            sellerPreferences.markSellerSeeded(sellerId)
        }
        _orders.value = dbHelper.getOrdersForSeller(sellerId)

        runCatching {
            val response = apiService.getSellerProducts()
            val remoteProducts = response.data?.products?.map { it.toProduct() }.orEmpty()
            dbHelper.upsertProducts(remoteProducts)
            _products.value = remoteProducts
        }.onFailure {
            _products.value = dbHelper.getProductsForSeller(sellerId)
        }
        Unit
    }

    override suspend fun getProductForSeller(productId: String, sellerId: String): Product? =
        withContext(ioDispatcher) {
            val remote = runCatching {
                apiService.getProductById(productId).data?.product?.toProduct()
            }.getOrNull()
            if (remote != null && remote.sellerId == sellerId) {
                dbHelper.upsertProduct(remote)
                return@withContext remote
            }
            val local = dbHelper.getProductById(productId)
            if (local != null && local.sellerId == sellerId) local else null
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
        try {
            val fields = buildProductFieldsMap(
                name = name,
                category = category,
                description = description,
                price = price,
                quantity = quantity,
                unit = unit,
                location = location,
                barterAvailable = barterAvailable,
                barterPreferences = barterPreferences,
                barterPreferredCategories = barterPreferredCategories,
                barterPreferredItems = barterPreferredItems,
                barterPartialCashAllowed = barterPartialCashAllowed,
                listingStatus = listingStatus,
                existingUrls = imagePaths.filter { it.startsWith("http") || it.startsWith("sample://") }
            )
            val imageParts = buildMultipartImageParts(imagePaths)
            val response = apiService.createProduct(fields, imageParts)
            val created = response.data?.product?.toProduct()
                ?: return@withContext Result.failure(
                    IllegalStateException(response.message ?: "Failed to create product.")
                )
            dbHelper.upsertProduct(created)
            _products.value = listOf(created) + _products.value.filterNot { it.id == created.id }
            Result.success(created)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, "Unable to publish product.")))
        }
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
        try {
            val existingUrls = imagePaths.filter { it.startsWith("http") || it.startsWith("sample://") }
            val fields = buildProductFieldsMap(
                name = name,
                category = category,
                description = description,
                price = price,
                quantity = quantity,
                unit = unit,
                location = location,
                barterAvailable = barterAvailable,
                barterPreferences = barterPreferences,
                barterPreferredCategories = barterPreferredCategories,
                barterPreferredItems = barterPreferredItems,
                barterPartialCashAllowed = barterPartialCashAllowed,
                listingStatus = listingStatus,
                existingUrls = existingUrls
            )
            val imageParts = buildMultipartImageParts(imagePaths)
            val response = apiService.updateProduct(productId, fields, imageParts)
            val updated = response.data?.product?.toProduct()
                ?: return@withContext Result.failure(
                    IllegalStateException(response.message ?: "Failed to update product.")
                )
            dbHelper.upsertProduct(updated)
            _products.value = _products.value.map { if (it.id == updated.id) updated else it }
            Result.success(updated)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, "Unable to update product.")))
        }
    }

    override suspend fun deleteProduct(productId: String, sellerId: String): Result<Unit> =
        withContext(ioDispatcher) {
            try {
                apiService.deleteProduct(productId)
                dbHelper.deleteProduct(productId, sellerId)
                _products.value = _products.value.filterNot { it.id == productId }
                Result.success(Unit)
            } catch (t: Throwable) {
                Result.failure(Exception(ApiErrorParser.extractMessage(t, "Unable to delete product.")))
            }
        }

    override suspend fun toggleAvailability(productId: String, sellerId: String): Result<Product> =
        withContext(ioDispatcher) {
            try {
                val current = _products.value.firstOrNull { it.id == productId }
                val targetStatus = if (current?.listingStatus == ListingStatus.PUBLISHED) {
                    ListingStatus.UNAVAILABLE
                } else {
                    ListingStatus.PUBLISHED
                }
                val response = apiService.updateProductAvailability(
                    productId,
                    AvailabilityRequest(targetStatus.name)
                )
                val updated = response.data?.product?.toProduct()
                    ?: return@withContext Result.failure(IllegalStateException("Availability update failed."))
                dbHelper.upsertProduct(updated)
                _products.value = _products.value.map { if (it.id == updated.id) updated else it }
                Result.success(updated)
            } catch (t: Throwable) {
                Result.failure(
                    Exception(ApiErrorParser.extractMessage(t, "Unable to update availability."))
                )
            }
        }

    override suspend fun updateStock(
        productId: String,
        sellerId: String,
        newQuantity: Int
    ): Result<Product> = withContext(ioDispatcher) {
        try {
            val response = apiService.updateProductStock(
                productId,
                StockRequest(newQuantity.coerceAtLeast(0))
            )
            val updated = response.data?.product?.toProduct()
                ?: return@withContext Result.failure(IllegalStateException("Stock update failed."))
            dbHelper.upsertProduct(updated)
            _products.value = _products.value.map { if (it.id == updated.id) updated else it }
            Result.success(updated)
        } catch (t: Throwable) {
            Result.failure(Exception(ApiErrorParser.extractMessage(t, "Unable to update stock.")))
        }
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
            return@withContext Result.failure(SecurityException("Order not found for this seller."))
        }
        _orders.value = dbHelper.getOrdersForSeller(sellerId)
        Result.success(Unit)
    }

    private fun buildProductFieldsMap(
        name: String,
        category: String,
        description: String,
        price: Double,
        quantity: Int,
        unit: String,
        location: String,
        barterAvailable: Boolean,
        barterPreferences: String?,
        barterPreferredCategories: List<String>,
        barterPreferredItems: String?,
        barterPartialCashAllowed: Boolean,
        listingStatus: ListingStatus,
        existingUrls: List<String>
    ): Map<String, RequestBody> {
        val textMedia = "text/plain".toMediaType()
        return buildMap {
            put("name", name.trim().toRequestBody(textMedia))
            put("category", category.trim().toRequestBody(textMedia))
            put("description", description.trim().toRequestBody(textMedia))
            put("price", price.toString().toRequestBody(textMedia))
            put("quantity", quantity.toString().toRequestBody(textMedia))
            put("unit", unit.trim().toRequestBody(textMedia))
            put("location", location.trim().toRequestBody(textMedia))
            put("barterAvailable", barterAvailable.toString().toRequestBody(textMedia))
            put(
                "barterPreferences",
                (if (barterAvailable) barterPreferences.orEmpty().trim() else "").toRequestBody(textMedia)
            )
            put(
                "barterPreferredCategories",
                JSONArray(if (barterAvailable) barterPreferredCategories else emptyList<String>())
                    .toString()
                    .toRequestBody(textMedia)
            )
            put(
                "barterPreferredItems",
                (if (barterAvailable) barterPreferredItems.orEmpty().trim() else "").toRequestBody(textMedia)
            )
            put(
                "barterPartialCashAllowed",
                (barterAvailable && barterPartialCashAllowed).toString().toRequestBody(textMedia)
            )
            put("listingStatus", listingStatus.name.toRequestBody(textMedia))
            put("existingImages", JSONArray(existingUrls).toString().toRequestBody(textMedia))
        }
    }

    private fun buildMultipartImageParts(imagePaths: List<String>): List<MultipartBody.Part> {
        return imagePaths
            .filterNot { it.startsWith("http") || it.startsWith("sample://") }
            .mapNotNull { path ->
                val file = File(path)
                if (!file.exists() || file.length() == 0L) return@mapNotNull null
                val requestFile = file.asRequestBody("image/jpeg".toMediaTypeOrNull())
                MultipartBody.Part.createFormData("images", file.name, requestFile)
            }
    }

    private fun seedDemoOrdersOnly(sellerId: String) {
        val now = System.currentTimeMillis()
        listOf(
            SellerOrder(
                id = "$sellerId-ORD-1041",
                sellerId = sellerId,
                productId = "demo_p1",
                productName = "Organic Finger Millet (Ragi)",
                quantity = 3,
                totalAmount = 540.0,
                customerName = "Aarav Verma",
                orderDate = now - 3_600_000L * 5,
                orderStatus = OrderStatus.PENDING
            ),
            SellerOrder(
                id = "$sellerId-ORD-1040",
                sellerId = sellerId,
                productId = "demo_p2",
                productName = "Pure Raw Forest Honey",
                quantity = 2,
                totalAmount = 640.0,
                customerName = "Priya Sharma",
                orderDate = now - 86_400_000L,
                orderStatus = OrderStatus.CONFIRMED
            )
        ).forEach { dbHelper.upsertOrder(it) }
    }
}
