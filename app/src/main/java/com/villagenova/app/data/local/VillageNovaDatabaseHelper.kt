package com.villagenova.app.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.google.gson.Gson
import com.villagenova.app.data.model.CartItem
import com.villagenova.app.data.model.CategoryIconKey
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.model.SellerOrder
import org.json.JSONArray

/**
 * Local SQLite database storing structured Seller product listings and demonstration orders.
 */
class VillageNovaDatabaseHelper(
    context: Context
) : SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_SELLER_PRODUCTS (
                $COL_ID TEXT PRIMARY KEY,
                $COL_SELLER_ID TEXT NOT NULL,
                $COL_SELLER_NAME TEXT NOT NULL,
                $COL_NAME TEXT NOT NULL,
                $COL_DESCRIPTION TEXT NOT NULL,
                $COL_CATEGORY TEXT NOT NULL,
                $COL_CATEGORY_ID TEXT NOT NULL,
                $COL_CATEGORY_ICON TEXT NOT NULL,
                $COL_PRICE REAL NOT NULL,
                $COL_QUANTITY INTEGER NOT NULL,
                $COL_UNIT TEXT NOT NULL,
                $COL_IMAGE_PATHS TEXT NOT NULL,
                $COL_LOCATION TEXT NOT NULL,
                $COL_BARTER_AVAILABLE INTEGER NOT NULL,
                $COL_BARTER_PREFS TEXT,
                $COL_LISTING_STATUS TEXT NOT NULL,
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SELLER_ORDERS (
                $COL_ORDER_ID TEXT PRIMARY KEY,
                $COL_ORDER_SELLER_ID TEXT NOT NULL,
                $COL_ORDER_PRODUCT_ID TEXT NOT NULL,
                $COL_ORDER_PRODUCT_NAME TEXT NOT NULL,
                $COL_ORDER_QUANTITY INTEGER NOT NULL,
                $COL_ORDER_TOTAL REAL NOT NULL,
                $COL_ORDER_CUSTOMER_NAME TEXT NOT NULL,
                $COL_ORDER_DATE INTEGER NOT NULL,
                $COL_ORDER_STATUS TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_CART_ITEMS (
                $COL_CART_USER_ID TEXT NOT NULL,
                $COL_CART_PRODUCT_ID TEXT NOT NULL,
                $COL_CART_PRODUCT_JSON TEXT NOT NULL,
                $COL_CART_QUANTITY INTEGER NOT NULL,
                $COL_CART_UPDATED_AT INTEGER NOT NULL,
                PRIMARY KEY ($COL_CART_USER_ID, $COL_CART_PRODUCT_ID)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_seller_products_seller ON $TABLE_SELLER_PRODUCTS ($COL_SELLER_ID, $COL_UPDATED_AT)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_seller_orders_seller ON $TABLE_SELLER_ORDERS ($COL_ORDER_SELLER_ID, $COL_ORDER_DATE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_cart_items_user ON $TABLE_CART_ITEMS ($COL_CART_USER_ID, $COL_CART_UPDATED_AT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_CART_ITEMS (
                    $COL_CART_USER_ID TEXT NOT NULL,
                    $COL_CART_PRODUCT_ID TEXT NOT NULL,
                    $COL_CART_PRODUCT_JSON TEXT NOT NULL,
                    $COL_CART_QUANTITY INTEGER NOT NULL,
                    $COL_CART_UPDATED_AT INTEGER NOT NULL,
                    PRIMARY KEY ($COL_CART_USER_ID, $COL_CART_PRODUCT_ID)
                )
                """.trimIndent()
            )
        }
        if (oldVersion < 3) {
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_seller_products_seller ON $TABLE_SELLER_PRODUCTS ($COL_SELLER_ID, $COL_UPDATED_AT)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_seller_orders_seller ON $TABLE_SELLER_ORDERS ($COL_ORDER_SELLER_ID, $COL_ORDER_DATE)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_cart_items_user ON $TABLE_CART_ITEMS ($COL_CART_USER_ID, $COL_CART_UPDATED_AT)")
        }
    }

    private val gson = Gson()

    fun getCartItems(userId: String): List<CartItem> {
        val list = mutableListOf<CartItem>()
        readableDatabase.query(
            TABLE_CART_ITEMS,
            null,
            "$COL_CART_USER_ID = ?",
            arrayOf(userId),
            null,
            null,
            "$COL_CART_UPDATED_AT ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val json = cursor.getString(cursor.getColumnIndexOrThrow(COL_CART_PRODUCT_JSON))
                val qty = cursor.getInt(cursor.getColumnIndexOrThrow(COL_CART_QUANTITY))
                val product = runCatching { gson.fromJson(json, Product::class.java) }.getOrNull()
                if (product != null && qty > 0) {
                    list += CartItem(product = product, quantity = qty)
                }
            }
        }
        return list
    }

    fun upsertCartItem(userId: String, item: CartItem) {
        val values = ContentValues().apply {
            put(COL_CART_USER_ID, userId)
            put(COL_CART_PRODUCT_ID, item.product.id)
            put(COL_CART_PRODUCT_JSON, gson.toJson(item.product))
            put(COL_CART_QUANTITY, item.quantity)
            put(COL_CART_UPDATED_AT, System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            TABLE_CART_ITEMS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteCartItem(userId: String, productId: String) {
        writableDatabase.delete(
            TABLE_CART_ITEMS,
            "$COL_CART_USER_ID = ? AND $COL_CART_PRODUCT_ID = ?",
            arrayOf(userId, productId)
        )
    }

    fun clearCartForUser(userId: String) {
        writableDatabase.delete(
            TABLE_CART_ITEMS,
            "$COL_CART_USER_ID = ?",
            arrayOf(userId)
        )
    }

    fun getProductsForSeller(sellerId: String): List<Product> {
        val db = readableDatabase
        val items = mutableListOf<Product>()
        db.query(
            TABLE_SELLER_PRODUCTS,
            null,
            "$COL_SELLER_ID = ?",
            arrayOf(sellerId),
            null,
            null,
            "$COL_UPDATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val categoryName = cursor.getString(cursor.getColumnIndexOrThrow(COL_CATEGORY))
                val iconRaw = cursor.getString(cursor.getColumnIndexOrThrow(COL_CATEGORY_ICON))
                val iconKey = CategoryIconKey.entries.firstOrNull { it.name == iconRaw }
                    ?: SellerCatalogOptions.categoryToIconKey(categoryName)
                val statusRaw = cursor.getString(cursor.getColumnIndexOrThrow(COL_LISTING_STATUS))
                val listingStatus = ListingStatus.entries.firstOrNull { it.name == statusRaw }
                    ?: ListingStatus.PUBLISHED
                val imagePathsJson = cursor.getString(cursor.getColumnIndexOrThrow(COL_IMAGE_PATHS))

                items += Product(
                    id = cursor.getString(cursor.getColumnIndexOrThrow(COL_ID)),
                    sellerId = cursor.getString(cursor.getColumnIndexOrThrow(COL_SELLER_ID)),
                    sellerName = cursor.getString(cursor.getColumnIndexOrThrow(COL_SELLER_NAME)),
                    name = cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
                    description = cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                    category = categoryName,
                    categoryId = cursor.getString(cursor.getColumnIndexOrThrow(COL_CATEGORY_ID)),
                    categoryIconKey = iconKey,
                    price = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_PRICE)),
                    stock = cursor.getInt(cursor.getColumnIndexOrThrow(COL_QUANTITY)),
                    unit = cursor.getString(cursor.getColumnIndexOrThrow(COL_UNIT)),
                    imagePaths = decodeStringList(imagePathsJson),
                    sellerLocation = cursor.getString(cursor.getColumnIndexOrThrow(COL_LOCATION)),
                    barterAvailable = cursor.getInt(cursor.getColumnIndexOrThrow(COL_BARTER_AVAILABLE)) == 1,
                    barterPreference = cursor.getString(cursor.getColumnIndexOrThrow(COL_BARTER_PREFS)),
                    listingStatus = listingStatus,
                    createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREATED_AT)),
                    updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UPDATED_AT))
                )
            }
        }
        return items
    }

    fun getProductById(productId: String): Product? {
        val db = readableDatabase
        db.query(
            TABLE_SELLER_PRODUCTS,
            null,
            "$COL_ID = ?",
            arrayOf(productId),
            null,
            null,
            null
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val categoryName = cursor.getString(cursor.getColumnIndexOrThrow(COL_CATEGORY))
            val iconRaw = cursor.getString(cursor.getColumnIndexOrThrow(COL_CATEGORY_ICON))
            val iconKey = CategoryIconKey.entries.firstOrNull { it.name == iconRaw }
                ?: SellerCatalogOptions.categoryToIconKey(categoryName)
            val statusRaw = cursor.getString(cursor.getColumnIndexOrThrow(COL_LISTING_STATUS))
            val listingStatus = ListingStatus.entries.firstOrNull { it.name == statusRaw }
                ?: ListingStatus.PUBLISHED
            return Product(
                id = cursor.getString(cursor.getColumnIndexOrThrow(COL_ID)),
                sellerId = cursor.getString(cursor.getColumnIndexOrThrow(COL_SELLER_ID)),
                sellerName = cursor.getString(cursor.getColumnIndexOrThrow(COL_SELLER_NAME)),
                name = cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
                description = cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                category = categoryName,
                categoryId = cursor.getString(cursor.getColumnIndexOrThrow(COL_CATEGORY_ID)),
                categoryIconKey = iconKey,
                price = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_PRICE)),
                stock = cursor.getInt(cursor.getColumnIndexOrThrow(COL_QUANTITY)),
                unit = cursor.getString(cursor.getColumnIndexOrThrow(COL_UNIT)),
                imagePaths = decodeStringList(cursor.getString(cursor.getColumnIndexOrThrow(COL_IMAGE_PATHS))),
                sellerLocation = cursor.getString(cursor.getColumnIndexOrThrow(COL_LOCATION)),
                barterAvailable = cursor.getInt(cursor.getColumnIndexOrThrow(COL_BARTER_AVAILABLE)) == 1,
                barterPreference = cursor.getString(cursor.getColumnIndexOrThrow(COL_BARTER_PREFS)),
                listingStatus = listingStatus,
                createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREATED_AT)),
                updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UPDATED_AT))
            )
        }
    }

    fun upsertProducts(products: List<Product>) {
        if (products.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            products.forEach { upsertProduct(it) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertProduct(product: Product) {
        val values = ContentValues().apply {
            put(COL_ID, product.id)
            put(COL_SELLER_ID, product.sellerId)
            put(COL_SELLER_NAME, product.sellerName)
            put(COL_NAME, product.name)
            put(COL_DESCRIPTION, product.description)
            put(COL_CATEGORY, product.category)
            put(COL_CATEGORY_ID, product.categoryId)
            put(COL_CATEGORY_ICON, product.categoryIconKey.name)
            put(COL_PRICE, product.price)
            put(COL_QUANTITY, product.stock)
            put(COL_UNIT, product.unit)
            put(COL_IMAGE_PATHS, encodeStringList(product.imagePaths))
            put(COL_LOCATION, product.sellerLocation)
            put(COL_BARTER_AVAILABLE, if (product.barterAvailable) 1 else 0)
            put(COL_BARTER_PREFS, product.barterPreference)
            put(COL_LISTING_STATUS, product.listingStatus.name)
            put(COL_CREATED_AT, product.createdAt)
            put(COL_UPDATED_AT, product.updatedAt)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_SELLER_PRODUCTS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteProduct(productId: String, sellerId: String): Int =
        writableDatabase.delete(
            TABLE_SELLER_PRODUCTS,
            "$COL_ID = ? AND $COL_SELLER_ID = ?",
            arrayOf(productId, sellerId)
        )

    fun getOrdersForSeller(sellerId: String): List<SellerOrder> {
        val db = readableDatabase
        val orders = mutableListOf<SellerOrder>()
        db.query(
            TABLE_SELLER_ORDERS,
            null,
            "$COL_ORDER_SELLER_ID = ?",
            arrayOf(sellerId),
            null,
            null,
            "$COL_ORDER_DATE DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val statusRaw = cursor.getString(cursor.getColumnIndexOrThrow(COL_ORDER_STATUS))
                val status = OrderStatus.entries.firstOrNull { it.name == statusRaw }
                    ?: OrderStatus.PENDING
                orders += SellerOrder(
                    id = cursor.getString(cursor.getColumnIndexOrThrow(COL_ORDER_ID)),
                    sellerId = cursor.getString(cursor.getColumnIndexOrThrow(COL_ORDER_SELLER_ID)),
                    productId = cursor.getString(cursor.getColumnIndexOrThrow(COL_ORDER_PRODUCT_ID)),
                    productName = cursor.getString(cursor.getColumnIndexOrThrow(COL_ORDER_PRODUCT_NAME)),
                    quantity = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ORDER_QUANTITY)),
                    totalAmount = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_ORDER_TOTAL)),
                    customerName = cursor.getString(cursor.getColumnIndexOrThrow(COL_ORDER_CUSTOMER_NAME)),
                    orderDate = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ORDER_DATE)),
                    orderStatus = status
                )
            }
        }
        return orders
    }

    fun upsertOrder(order: SellerOrder) {
        val values = ContentValues().apply {
            put(COL_ORDER_ID, order.id)
            put(COL_ORDER_SELLER_ID, order.sellerId)
            put(COL_ORDER_PRODUCT_ID, order.productId)
            put(COL_ORDER_PRODUCT_NAME, order.productName)
            put(COL_ORDER_QUANTITY, order.quantity)
            put(COL_ORDER_TOTAL, order.totalAmount)
            put(COL_ORDER_CUSTOMER_NAME, order.customerName)
            put(COL_ORDER_DATE, order.orderDate)
            put(COL_ORDER_STATUS, order.orderStatus.name)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_SELLER_ORDERS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun updateOrderStatus(orderId: String, sellerId: String, status: OrderStatus): Int {
        val values = ContentValues().apply {
            put(COL_ORDER_STATUS, status.name)
        }
        return writableDatabase.update(
            TABLE_SELLER_ORDERS,
            values,
            "$COL_ORDER_ID = ? AND $COL_ORDER_SELLER_ID = ?",
            arrayOf(orderId, sellerId)
        )
    }

    private fun encodeStringList(items: List<String>): String =
        JSONArray(items).toString()

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            List(array.length()) { idx -> array.optString(idx) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val DATABASE_NAME = "villagenova.db"
        const val DATABASE_VERSION = 3

        private const val TABLE_SELLER_PRODUCTS = "seller_products"
        private const val COL_ID = "id"
        private const val COL_SELLER_ID = "seller_id"
        private const val COL_SELLER_NAME = "seller_name"
        private const val COL_NAME = "name"
        private const val COL_DESCRIPTION = "description"
        private const val COL_CATEGORY = "category"
        private const val COL_CATEGORY_ID = "category_id"
        private const val COL_CATEGORY_ICON = "category_icon_key"
        private const val COL_PRICE = "price"
        private const val COL_QUANTITY = "quantity"
        private const val COL_UNIT = "unit"
        private const val COL_IMAGE_PATHS = "image_paths"
        private const val COL_LOCATION = "location"
        private const val COL_BARTER_AVAILABLE = "barter_available"
        private const val COL_BARTER_PREFS = "barter_preferences"
        private const val COL_LISTING_STATUS = "listing_status"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_UPDATED_AT = "updated_at"

        private const val TABLE_SELLER_ORDERS = "seller_orders"
        private const val COL_ORDER_ID = "id"
        private const val COL_ORDER_SELLER_ID = "seller_id"
        private const val COL_ORDER_PRODUCT_ID = "product_id"
        private const val COL_ORDER_PRODUCT_NAME = "product_name"
        private const val COL_ORDER_QUANTITY = "quantity"
        private const val COL_ORDER_TOTAL = "total_amount"
        private const val COL_ORDER_CUSTOMER_NAME = "customer_name"
        private const val COL_ORDER_DATE = "order_date"
        private const val COL_ORDER_STATUS = "order_status"

        private const val TABLE_CART_ITEMS = "cart_items"
        private const val COL_CART_USER_ID = "user_id"
        private const val COL_CART_PRODUCT_ID = "product_id"
        private const val COL_CART_PRODUCT_JSON = "product_json"
        private const val COL_CART_QUANTITY = "quantity"
        private const val COL_CART_UPDATED_AT = "updated_at"
    }
}
