package com.villagenova.app.data.model

/**
 * Publication lifecycle status for a seller's product listing.
 */
enum class ListingStatus(val label: String) {
    DRAFT("Draft"),
    PUBLISHED("Published"),
    UNAVAILABLE("Unavailable")
}

/**
 * Stock level classification computed against the seller's configurable low-stock threshold.
 */
enum class StockStatus(val label: String) {
    IN_STOCK("In Stock"),
    LOW_STOCK("Low Stock"),
    OUT_OF_STOCK("Out of Stock")
}

/**
 * Fulfillment status for a local demonstration seller order.
 */
enum class OrderStatus(val label: String) {
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    PROCESSING("Processing"),
    SHIPPED("Shipped"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled"),
    REJECTED("Rejected")
}

/**
 * Supported product categories for Seller product management.
 */
object SellerCatalogOptions {
    val keralaDistricts: List<String> = listOf(
        "Thiruvananthapuram",
        "Kollam",
        "Pathanamthitta",
        "Alappuzha",
        "Kottayam",
        "Idukki",
        "Ernakulam",
        "Thrissur",
        "Palakkad",
        "Malappuram",
        "Kozhikode",
        "Wayanad",
        "Kannur",
        "Kasaragod"
    )

    val keralaCategories: List<String> = listOf(
        "Spices and Masala",
        "Rice and Grains",
        "Coconut Products",
        "Banana Products",
        "Vegetables",
        "Fruits",
        "Seafood and Dry Fish",
        "Traditional Snacks",
        "Handicrafts",
        "Handloom and Textiles",
        "Honey and Natural Products",
        "Dairy and Homemade Products"
    )

    val keralaCategoryObjects: List<Category> = listOf(
        Category("cat_spices", "Spices and Masala", "Pepper & cardamom", 5, CategoryIconKey.SPICES),
        Category("cat_rice_grains", "Rice and Grains", "Matta & Njavara", 5, CategoryIconKey.GRAINS),
        Category("cat_coconut", "Coconut Products", "Cold-pressed & copra", 5, CategoryIconKey.COCONUT),
        Category("cat_banana", "Banana Products", "Nendran & chips", 4, CategoryIconKey.BANANA),
        Category("cat_vegetables", "Vegetables", "Tapioca & yam", 5, CategoryIconKey.VEGETABLES),
        Category("cat_fruits", "Fruits", "Jackfruit & mango", 5, CategoryIconKey.FRUITS),
        Category("cat_seafood", "Seafood and Dry Fish", "Coastal harvests", 2, CategoryIconKey.SEAFOOD),
        Category("cat_snacks", "Traditional Snacks", "Halwa & unniyappam", 4, CategoryIconKey.SNACKS),
        Category("cat_handicrafts", "Handicrafts", "Coir & coconut craft", 5, CategoryIconKey.HANDICRAFTS),
        Category("cat_handloom", "Handloom and Textiles", "Kasavu & mundu", 4, CategoryIconKey.HANDLOOM),
        Category("cat_honey", "Honey and Natural Products", "Forest honey & herbs", 3, CategoryIconKey.HONEY),
        Category("cat_dairy_homemade", "Dairy and Homemade Products", "Pickles, jam & ghee", 4, CategoryIconKey.DAIRY)
    )

    val categories: List<String> = listOf(
        "Spices and Masala",
        "Rice and Grains",
        "Coconut Products",
        "Banana Products",
        "Vegetables",
        "Fruits",
        "Seafood and Dry Fish",
        "Traditional Snacks",
        "Handicrafts",
        "Handloom and Textiles",
        "Honey and Natural Products",
        "Dairy and Homemade Products",
        "Grains & Millets",
        "Fresh Produce",
        "Handloom",
        "Dairy Products",
        "Homemade Products",
        "Honey & Natural Products",
        "Other"
    )

    val keralaUnits: List<String> = listOf(
        "kg",
        "g",
        "litre",
        "ml",
        "piece",
        "packet",
        "dozen"
    )

    val units: List<String> = listOf(
        "kg",
        "g",
        "litre",
        "ml",
        "piece",
        "packet",
        "dozen",
        "Kilogram",
        "Gram",
        "Litre",
        "Millilitre",
        "Piece",
        "Pack",
        "Dozen"
    )

    fun categoryToIconKey(category: String): CategoryIconKey = when (category) {
        "Spices and Masala" -> CategoryIconKey.SPICES
        "Grains & Millets", "Rice and Grains" -> CategoryIconKey.GRAINS
        "Coconut Products" -> CategoryIconKey.COCONUT
        "Banana Products" -> CategoryIconKey.BANANA
        "Fresh Produce", "Vegetables" -> CategoryIconKey.VEGETABLES
        "Fruits" -> CategoryIconKey.FRUITS
        "Seafood and Dry Fish" -> CategoryIconKey.SEAFOOD
        "Traditional Snacks" -> CategoryIconKey.SNACKS
        "Handloom", "Handloom and Textiles" -> CategoryIconKey.HANDLOOM
        "Handicrafts" -> CategoryIconKey.HANDICRAFTS
        "Dairy Products", "Dairy and Homemade Products" -> CategoryIconKey.DAIRY
        "Homemade Products" -> CategoryIconKey.HOMEMADE
        "Honey & Natural Products", "Honey and Natural Products" -> CategoryIconKey.HONEY
        else -> CategoryIconKey.SPICES
    }

    fun categoryToId(category: String): String = when (category) {
        "Spices and Masala" -> "cat_spices"
        "Rice and Grains" -> "cat_rice_grains"
        "Grains & Millets" -> "cat_grains"
        "Coconut Products" -> "cat_coconut"
        "Banana Products" -> "cat_banana"
        "Vegetables" -> "cat_vegetables"
        "Fresh Produce" -> "cat_produce"
        "Fruits" -> "cat_fruits"
        "Seafood and Dry Fish" -> "cat_seafood"
        "Traditional Snacks" -> "cat_snacks"
        "Handloom and Textiles", "Handloom" -> "cat_handloom"
        "Handicrafts" -> "cat_handicrafts"
        "Dairy and Homemade Products" -> "cat_dairy_homemade"
        "Dairy Products" -> "cat_dairy"
        "Honey and Natural Products", "Honey & Natural Products" -> "cat_honey"
        "Homemade Products" -> "cat_homemade"
        else -> "cat_other"
    }
}

/**
 * Represents a local demonstration customer order shown in Seller Order Overview.
 */
data class SellerOrder(
    val id: String,
    val sellerId: String,
    val productId: String,
    val productName: String,
    val quantity: Int,
    val totalAmount: Double,
    val customerName: String,
    val orderDate: Long,
    val orderStatus: OrderStatus
)

/**
 * Computes [StockStatus] for a given quantity and low-stock threshold.
 */
fun computeStockStatus(quantity: Int, lowStockThreshold: Int): StockStatus = when {
    quantity <= 0 -> StockStatus.OUT_OF_STOCK
    quantity <= lowStockThreshold -> StockStatus.LOW_STOCK
    else -> StockStatus.IN_STOCK
}
