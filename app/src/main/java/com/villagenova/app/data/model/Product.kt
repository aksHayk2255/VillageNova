package com.villagenova.app.data.model

/**
 * Represents a marketplace product listed by a village producer or artisan.
 * Shared across Customer Discovery and Seller Product Management.
 */
data class Product(
    val id: String,
    val sellerId: String = "demo_seller_1",
    val name: String,
    val description: String,
    val price: Double,
    val unit: String,
    val imageUrl: String? = null,
    val imagePaths: List<String> = emptyList(),
    val categoryId: String,
    val category: String,
    val categoryIconKey: CategoryIconKey,
    val sellerName: String,
    val sellerLocation: String,
    val sellerDistrict: String = sellerLocation,
    val distanceKm: Double = 2.5,
    val rating: Double = 4.8,
    val reviewCount: Int = 0,
    val stock: Int = 20,
    val barterAvailable: Boolean = false,
    val barterPreference: String? = null,
    val barterPreferredCategories: List<String> = emptyList(),
    val barterPreferredItems: String? = null,
    val barterPartialCashAllowed: Boolean = true,
    val badge: String? = null,
    val isCommunityPick: Boolean = false,
    val listingStatus: ListingStatus = ListingStatus.PUBLISHED,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val villageName: String
        get() = sellerLocation

    val location: String
        get() = sellerLocation

    val quantity: Int
        get() = stock

    val barterPreferences: String?
        get() = barterPreference

    val isBarterEligible: Boolean
        get() = barterAvailable

    val badgeText: String?
        get() = badge

    val inStock: Boolean
        get() = stock > 0 && listingStatus == ListingStatus.PUBLISHED
}
