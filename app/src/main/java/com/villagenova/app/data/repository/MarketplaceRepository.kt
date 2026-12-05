package com.villagenova.app.data.repository

import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.BarterOffer
import com.villagenova.app.data.model.Category
import com.villagenova.app.data.model.OnboardingPage
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.remote.ApiErrorParser
import com.villagenova.app.data.remote.VillageNovaApiService
import com.villagenova.app.data.remote.VillageNovaRemoteDataSource

/**
 * Sorting options for marketplace product search and discovery.
 */
enum class ProductSortOption(val label: String, val apiValue: String) {
    POPULARITY("Popular", "popularity"),
    PRICE_LOW_TO_HIGH("Price: Low to High", "price_asc"),
    PRICE_HIGH_TO_LOW("Price: High to Low", "price_desc"),
    TOP_RATED("Top Rated", "rating")
}

/**
 * Repository contract for rural marketplace catalog and community barter listings.
 */
interface MarketplaceRepository {
    val isRemoteBacked: Boolean
        get() = false

    fun getOnboardingPages(): List<OnboardingPage>
    fun getCategories(): List<Category>
    fun getFeaturedProducts(): List<Product>
    fun getCommunityPicks(categoryId: String? = null): List<Product>
    fun getNearbyProducts(categoryId: String? = null): List<Product>
    fun getProductById(productId: String): Product?
    fun getAvailableLocations(): List<String>
    fun getSearchSuggestions(): List<String>
    fun searchProducts(query: String, categoryId: String? = null): List<Product>
    fun searchProducts(
        query: String,
        categoryId: String? = null,
        maxPrice: Double? = null,
        location: String? = null,
        sortBy: ProductSortOption = ProductSortOption.POPULARITY
    ): List<Product>
    fun getBarterOffers(): List<BarterOffer>
    fun getSellerProducts(sellerName: String? = null): List<Product>

    suspend fun fetchPublishedProducts(
        query: String = "",
        categoryId: String? = null,
        maxPrice: Double? = null,
        location: String? = null,
        sortBy: ProductSortOption = ProductSortOption.POPULARITY,
        barterAvailable: Boolean? = null,
        availableOnly: Boolean? = null
    ): Result<List<Product>> = Result.success(
        searchProducts(query, categoryId, maxPrice, location, sortBy).filter { product ->
            (barterAvailable != true || product.barterAvailable) &&
                (availableOnly != true || product.inStock)
        }
    )

    suspend fun fetchProductDetails(productId: String): Result<Product> {
        val found = getProductById(productId)
        return if (found != null) {
            Result.success(found)
        } else {
            Result.failure(NoSuchElementException("Product not found."))
        }
    }

    fun loadDevelopmentSampleFallback(): List<Product> = SeedDataSource.products
}

/**
 * API-backed [MarketplaceRepository] fetching published products from MongoDB via [VillageNovaApiService],
 * keeping [SeedDataSource] only as an explicit development fallback.
 */
class RemoteMarketplaceRepository(
    private val apiService: VillageNovaApiService
) : MarketplaceRepository {

    override val isRemoteBacked: Boolean = true

    @Volatile
    private var cachedProducts: List<Product> = emptyList()

    fun clearCache() {
        cachedProducts = emptyList()
    }

    override fun getOnboardingPages(): List<OnboardingPage> = SeedDataSource.onboardingPages

    override fun getCategories(): List<Category> = SellerCatalogOptions.keralaCategoryObjects

    override fun getFeaturedProducts(): List<Product> = cachedProducts

    override fun getCommunityPicks(categoryId: String?): List<Product> =
        cachedProducts.filter { product ->
            (product.isCommunityPick || product.rating >= 4.7) &&
                (categoryId == null || product.categoryId == categoryId)
        }

    override fun getNearbyProducts(categoryId: String?): List<Product> =
        cachedProducts
            .filter { product -> categoryId == null || product.categoryId == categoryId }
            .sortedBy { it.distanceKm }

    override fun getProductById(productId: String): Product? =
        cachedProducts.firstOrNull { it.id == productId }

    override fun getAvailableLocations(): List<String> {
        val dynamic = cachedProducts
            .flatMap { listOf(it.sellerDistrict, it.sellerLocation) }
            .filter { it.isNotBlank() }
        return (SellerCatalogOptions.keralaDistricts + dynamic).distinct()
    }

    override fun getSearchSuggestions(): List<String> =
        listOf(
            "Matta Rice",
            "Black Pepper",
            "Cardamom",
            "Coconut Oil",
            "Banana Chips",
            "Kasavu",
            "Wayanad",
            "Idukki"
        )

    override fun searchProducts(query: String, categoryId: String?): List<Product> =
        searchProducts(query, categoryId, null, null, ProductSortOption.POPULARITY)

    override fun searchProducts(
        query: String,
        categoryId: String?,
        maxPrice: Double?,
        location: String?,
        sortBy: ProductSortOption
    ): List<Product> = filterAndSort(cachedProducts, query, categoryId, maxPrice, location, sortBy)

    override suspend fun fetchPublishedProducts(
        query: String,
        categoryId: String?,
        maxPrice: Double?,
        location: String?,
        sortBy: ProductSortOption,
        barterAvailable: Boolean?,
        availableOnly: Boolean?
    ): Result<List<Product>> {
        val categoryName = categoryId?.let { id ->
            SellerCatalogOptions.keralaCategoryObjects.firstOrNull { it.id == id }?.name
                ?: SeedDataSource.categories.firstOrNull { it.id == id }?.name
        }
        val cleanLocation = location?.trim()?.takeIf { it.isNotBlank() }
        val isKeralaDistrict = cleanLocation != null &&
            SellerCatalogOptions.keralaDistricts.any { it.equals(cleanLocation, ignoreCase = true) }
        return try {
            val response = apiService.getPublishedProducts(
                page = 1,
                limit = 40,
                category = categoryName,
                search = query.trim().ifEmpty { null },
                location = if (!isKeralaDistrict) cleanLocation else null,
                district = if (isKeralaDistrict) cleanLocation else null,
                maxPrice = maxPrice,
                barterAvailable = barterAvailable,
                availableOnly = availableOnly,
                sort = sortBy.apiValue
            )
            val products = response.data?.products?.map { it.toProduct() }.orEmpty()
            if (query.isBlank() && categoryId == null && maxPrice == null && location == null && barterAvailable == null && availableOnly == null) {
                cachedProducts = products
            } else if (cachedProducts.isEmpty() && products.isNotEmpty()) {
                cachedProducts = products
            }
            Result.success(products)
        } catch (t: Throwable) {
            Result.failure(
                Exception(ApiErrorParser.extractMessage(t, "Unable to fetch marketplace products."))
            )
        }
    }

    override suspend fun fetchProductDetails(productId: String): Result<Product> {
        return try {
            val response = apiService.getProductById(productId)
            val product = response.data?.product?.toProduct()
                ?: return Result.failure(NoSuchElementException("Product not found."))
            Result.success(product)
        } catch (t: Throwable) {
            val cached = getProductById(productId)
            if (cached != null) {
                Result.success(cached)
            } else {
                Result.failure(
                    Exception(ApiErrorParser.extractMessage(t, "Unable to load product details."))
                )
            }
        }
    }

    override fun loadDevelopmentSampleFallback(): List<Product> {
        cachedProducts = SeedDataSource.keralaDemoProducts
        return cachedProducts
    }

    override fun getBarterOffers(): List<BarterOffer> = SeedDataSource.keralaDemoBarterOffers

    override fun getSellerProducts(sellerName: String?): List<Product> =
        cachedProducts.take(3)
}

/**
 * Local in-memory repository used in offline development and unit tests.
 */
class DefaultMarketplaceRepository(
    @Suppress("unused")
    private val remoteDataSource: VillageNovaRemoteDataSource
) : MarketplaceRepository {

    override fun getOnboardingPages(): List<OnboardingPage> = SeedDataSource.onboardingPages

    override fun getCategories(): List<Category> = SeedDataSource.categories

    override fun getFeaturedProducts(): List<Product> = SeedDataSource.products

    override fun getCommunityPicks(categoryId: String?): List<Product> =
        SeedDataSource.products.filter { product ->
            product.isCommunityPick && (categoryId == null || product.categoryId == categoryId)
        }

    override fun getNearbyProducts(categoryId: String?): List<Product> =
        SeedDataSource.products
            .filter { product -> categoryId == null || product.categoryId == categoryId }
            .sortedBy { it.distanceKm }

    override fun getProductById(productId: String): Product? =
        SeedDataSource.products.firstOrNull { it.id == productId }

    override fun getAvailableLocations(): List<String> =
        SeedDataSource.products.map { it.sellerLocation }.distinct()

    override fun getSearchSuggestions(): List<String> =
        listOf("Ragi", "Khadi", "Honey", "Ghee", "Sundarpur", "Kolaripur", "Bamboo")

    override fun searchProducts(query: String, categoryId: String?): List<Product> =
        searchProducts(
            query = query,
            categoryId = categoryId,
            maxPrice = null,
            location = null,
            sortBy = ProductSortOption.POPULARITY
        )

    override fun searchProducts(
        query: String,
        categoryId: String?,
        maxPrice: Double?,
        location: String?,
        sortBy: ProductSortOption
    ): List<Product> =
        filterAndSort(SeedDataSource.products, query, categoryId, maxPrice, location, sortBy)

    override fun getBarterOffers(): List<BarterOffer> = SeedDataSource.barterOffers

    override fun getSellerProducts(sellerName: String?): List<Product> {
        return if (sellerName.isNullOrBlank()) {
            SeedDataSource.products.take(3)
        } else {
            SeedDataSource.products.filter { it.sellerName.equals(sellerName, ignoreCase = true) }
        }
    }
}

private fun filterAndSort(
    source: List<Product>,
    query: String,
    categoryId: String?,
    maxPrice: Double?,
    location: String?,
    sortBy: ProductSortOption
): List<Product> {
    val trimmed = query.trim()
    val filtered = source.filter { product ->
        val matchesCategory = categoryId == null || product.categoryId == categoryId
        val matchesPrice = maxPrice == null || product.price <= maxPrice
        val matchesLocation = location.isNullOrBlank() ||
            product.sellerLocation.equals(location, ignoreCase = true) ||
            product.sellerDistrict.equals(location, ignoreCase = true)
        val matchesQuery = trimmed.isEmpty() ||
            product.name.contains(trimmed, ignoreCase = true) ||
            product.category.contains(trimmed, ignoreCase = true) ||
            product.sellerLocation.contains(trimmed, ignoreCase = true) ||
            product.sellerName.contains(trimmed, ignoreCase = true) ||
            product.description.contains(trimmed, ignoreCase = true)
        matchesCategory && matchesPrice && matchesLocation && matchesQuery
    }

    return when (sortBy) {
        ProductSortOption.POPULARITY -> filtered.sortedByDescending { it.reviewCount }
        ProductSortOption.PRICE_LOW_TO_HIGH -> filtered.sortedBy { it.price }
        ProductSortOption.PRICE_HIGH_TO_LOW -> filtered.sortedByDescending { it.price }
        ProductSortOption.TOP_RATED -> filtered.sortedByDescending { it.rating }
    }
}
