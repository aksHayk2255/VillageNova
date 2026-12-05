package com.villagenova.app.data.remote

import com.villagenova.app.data.model.BarterOffer
import com.villagenova.app.data.model.Category
import com.villagenova.app.data.model.Product

/**
 * Contract for future remote marketplace API integration.
 * Network implementation is intentionally deferred to later phases.
 */
interface VillageNovaRemoteDataSource {
    suspend fun fetchCategories(): Result<List<Category>>
    suspend fun fetchFeaturedProducts(): Result<List<Product>>
    suspend fun fetchBarterOffers(): Result<List<BarterOffer>>
}

/**
 * Placeholder remote data source for architectural completeness before backend integration.
 */
class StubRemoteDataSource : VillageNovaRemoteDataSource {
    override suspend fun fetchCategories(): Result<List<Category>> =
        Result.success(emptyList())

    override suspend fun fetchFeaturedProducts(): Result<List<Product>> =
        Result.success(emptyList())

    override suspend fun fetchBarterOffers(): Result<List<BarterOffer>> =
        Result.success(emptyList())
}
