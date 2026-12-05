package com.villagenova.app

import com.villagenova.app.data.remote.StubRemoteDataSource
import com.villagenova.app.data.repository.DefaultMarketplaceRepository
import com.villagenova.app.data.repository.InMemoryCartRepository
import com.villagenova.app.utils.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketplaceRepositoryTest {

    private val repository = DefaultMarketplaceRepository(StubRemoteDataSource())

    @Test
    fun categoriesAndProductsArePopulated() {
        assertTrue(repository.getCategories().isNotEmpty())
        assertTrue(repository.getFeaturedProducts().isNotEmpty())
        assertTrue(repository.getBarterOffers().isNotEmpty())
    }

    @Test
    fun searchFiltersByVillageAndCategory() {
        val matches = repository.searchProducts(query = "Majuli", categoryId = null)
        assertEquals(1, matches.size)
        assertEquals("prod_6", matches.first().id)
    }

    @Test
    fun cartUpdatesQuantitiesCorrectly() {
        val cart = InMemoryCartRepository()
        val initialCount = cart.cartItems.value.size
        val sampleProduct = repository.getFeaturedProducts()[1]
        cart.addProduct(sampleProduct)
        assertEquals(initialCount + 1, cart.cartItems.value.size)

        cart.updateQuantity(sampleProduct.id, 3)
        assertEquals(3, cart.cartItems.value.first { it.product.id == sampleProduct.id }.quantity)
    }

    @Test
    fun currencyFormatterFormatsRupees() {
        assertEquals("₹180", Formatters.formatCurrency(180.0))
        assertEquals("₹180.50", Formatters.formatCurrency(180.5))
    }
}
