package com.villagenova.app

import com.villagenova.app.data.remote.StubRemoteDataSource
import com.villagenova.app.data.repository.DefaultMarketplaceRepository
import com.villagenova.app.data.repository.InMemoryCartRepository
import com.villagenova.app.data.repository.ProductSortOption
import com.villagenova.app.utils.UiState
import com.villagenova.app.viewmodel.HomeViewModel
import com.villagenova.app.viewmodel.ProductDetailsViewModel
import com.villagenova.app.viewmodel.SearchViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductDiscoveryTest {

    private val repository = DefaultMarketplaceRepository(StubRemoteDataSource())

    @Test
    fun homeCategoriesAndCommunityPicksMatchPhase4Catalog() {
        val cart = InMemoryCartRepository()
        val homeVm = HomeViewModel(repository, cart)
        val state = homeVm.uiState.value

        assertEquals("Sundarpur Cluster", state.currentLocation)
        assertEquals(6, state.categories.size)
        assertEquals(
            listOf("Grains & Millets", "Fresh Produce", "Handloom", "Handicrafts", "Dairy", "Homemade"),
            state.categories.map { it.name }
        )

        assertEquals(3, state.communityPicks.size)
        val ragi = state.communityPicks[0]
        assertEquals("Organic Finger Millet (Ragi)", ragi.name)
        assertEquals(180.0, ragi.price, 0.01)
        assertEquals("Kolaripur", ragi.sellerLocation)
        assertTrue(ragi.barterAvailable)

        val khadi = state.communityPicks[1]
        assertEquals("Handwoven Khadi Cotton Stole", khadi.name)
        assertEquals(650.0, khadi.price, 0.01)
        assertTrue(khadi.barterAvailable)

        val honey = state.communityPicks[2]
        assertEquals("Pure Raw Forest Honey", honey.name)
        assertEquals(320.0, honey.price, 0.01)
        assertEquals("Sundarpur", honey.sellerLocation)
        assertFalse(honey.barterAvailable)
    }

    @Test
    fun homeCategorySelectionFiltersCommunityAndNearbyProducts() {
        val cart = InMemoryCartRepository()
        val homeVm = HomeViewModel(repository, cart)

        homeVm.selectCategory("cat_grains")
        val filtered = homeVm.uiState.value
        assertEquals("cat_grains", filtered.selectedCategoryId)
        assertTrue(filtered.communityPicks.all { it.categoryId == "cat_grains" })
        assertTrue(filtered.nearbyProducts.all { it.categoryId == "cat_grains" })

        // Tapping again clears filter
        homeVm.selectCategory("cat_grains")
        assertEquals(null, homeVm.uiState.value.selectedCategoryId)
        assertEquals(3, homeVm.uiState.value.communityPicks.size)
    }

    @Test
    fun searchSupportsQuerySuggestionsPriceLocationAndSorting() {
        val cart = InMemoryCartRepository()
        val searchVm = SearchViewModel(repository, cart)

        assertTrue(searchVm.uiState.value.suggestions.isNotEmpty())

        // Filter by location Sundarpur + maxPrice 350 + Sort by price low to high
        searchVm.onLocationSelected("Sundarpur")
        searchVm.onMaxPriceSelected(350.0)
        searchVm.onSortSelected(ProductSortOption.PRICE_LOW_TO_HIGH)

        val results = (searchVm.uiState.value.resultsState as UiState.Success).data
        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.sellerLocation == "Sundarpur" && it.price <= 350.0 })
        assertEquals(results.sortedBy { it.price }, results)

        // Suggestion query search
        searchVm.clearFilters()
        searchVm.onSuggestionSelected("Honey")
        val honeyResults = (searchVm.uiState.value.resultsState as UiState.Success).data
        assertEquals(1, honeyResults.size)
        assertEquals("Pure Raw Forest Honey", honeyResults.first().name)
    }

    @Test
    fun productDetailsLoadsProductAdjustsQuantityAndUpdatesCart() {
        val cart = InMemoryCartRepository()
        cart.clearCart()
        val detailsVm = ProductDetailsViewModel(repository, cart)

        detailsVm.loadProduct("prod_1")
        assertNotNull(detailsVm.uiState.value.product)
        assertEquals(1, detailsVm.uiState.value.quantity)

        detailsVm.incrementQuantity()
        detailsVm.incrementQuantity()
        assertEquals(3, detailsVm.uiState.value.quantity)

        detailsVm.addToCart()
        assertEquals(1, cart.cartItems.value.size)
        assertEquals(3, cart.cartItems.value.first().quantity)
        assertTrue(detailsVm.uiState.value.feedbackMessage?.contains("3 ×") == true)
    }
}
