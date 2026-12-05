package com.villagenova.app

import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.BarterOffer
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.repository.InMemoryCartRepository
import com.villagenova.app.data.repository.MarketplaceRepository
import com.villagenova.app.data.repository.ProductSortOption
import com.villagenova.app.utils.AppLanguage
import com.villagenova.app.utils.LocalizationCatalog
import com.villagenova.app.utils.UiState
import com.villagenova.app.viewmodel.HomeViewModel
import com.villagenova.app.viewmodel.SearchViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KeralaCustomizationTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun all12KeralaCategories14DistrictsAndRealisticUnitsAreConfiguredConsistently() {
        val expectedCategories = listOf(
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
        assertEquals(12, SellerCatalogOptions.keralaCategories.size)
        assertEquals(expectedCategories, SellerCatalogOptions.keralaCategories)
        assertEquals(12, SellerCatalogOptions.keralaCategoryObjects.size)
        assertEquals(expectedCategories, SellerCatalogOptions.keralaCategoryObjects.map { it.name })
        assertEquals(12, SellerCatalogOptions.keralaCategoryObjects.map { it.id }.distinct().size)

        val expectedDistricts = listOf(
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
        assertEquals(14, SellerCatalogOptions.keralaDistricts.size)
        assertEquals(expectedDistricts, SellerCatalogOptions.keralaDistricts)

        assertEquals(
            listOf("kg", "g", "litre", "ml", "piece", "packet", "dozen"),
            SellerCatalogOptions.keralaUnits
        )
        // Legacy test unit remains backward compatible
        assertTrue(SellerCatalogOptions.units.contains("Kilogram"))
    }

    @Test
    fun keralaDemonstrationCatalogueCoversEveryCategoryAndUsesRealisticUnitsAndDistricts() {
        val demoProducts = SeedDataSource.keralaDemoProducts
        assertTrue(demoProducts.size >= 12)

        val representedCategories = demoProducts.map { it.category }.toSet()
        SellerCatalogOptions.keralaCategories.forEach { cat ->
            assertTrue("Missing Kerala demo product in $cat", cat in representedCategories)
        }

        demoProducts.forEach { product ->
            assertTrue(
                "Unexpected district ${product.sellerDistrict}",
                product.sellerDistrict in SellerCatalogOptions.keralaDistricts
            )
            assertTrue(
                "Unexpected unit ${product.unit}",
                product.unit in SellerCatalogOptions.keralaUnits
            )
            assertTrue(
                "Missing demo disclosure on ${product.name}",
                product.description.contains("demo", ignoreCase = true) ||
                    product.sellerName.contains("Demo", ignoreCase = true)
            )
        }

        assertTrue(SeedDataSource.keralaDemoBarterOffers.size >= 3)
    }

    @Test
    fun malayalamLocalizationIncludesRequiredMarketplaceTermsAndCategories() {
        val ml = LocalizationCatalog.stringsFor(AppLanguage.MALAYALAM)
        assertEquals("ഹോം", ml.navHome)
        assertEquals("കൈമാറ്റം", ml.navBarter)
        assertEquals("സുഗന്ധവ്യഞ്ജനങ്ങൾ", ml.translateCategory("Spices"))
        assertEquals("സുഗന്ധവ്യഞ്ജനങ്ങൾ", ml.translateCategory("Spices and Masala"))
        assertEquals("അരി", ml.translateCategory("Rice"))
        assertEquals("പച്ചക്കറികൾ", ml.translateCategory("Vegetables"))
        assertEquals("പഴവർഗങ്ങൾ", ml.translateCategory("Fruits"))
        assertEquals("കരകൗശല ഉൽപ്പന്നങ്ങൾ", ml.translateCategory("Handicrafts"))
    }

    @Test
    fun remoteBackedHomeAndSearchViewModelsExposeKeralaSectionsAndFilters() = runTest(testDispatcher) {
        val keralaRepo = object : MarketplaceRepository {
            override val isRemoteBacked: Boolean = true
            override fun getOnboardingPages() = SeedDataSource.onboardingPages
            override fun getCategories() = SellerCatalogOptions.keralaCategoryObjects
            override fun getFeaturedProducts() = SeedDataSource.keralaDemoProducts
            override fun getCommunityPicks(categoryId: String?): List<Product> {
                val base = SeedDataSource.keralaDemoProducts
                return if (categoryId == null) base else base.filter { it.categoryId == categoryId }
            }
            override fun getNearbyProducts(categoryId: String?): List<Product> = getCommunityPicks(categoryId)
            override fun getProductById(productId: String) =
                SeedDataSource.keralaDemoProducts.firstOrNull { it.id == productId }
            override fun getAvailableLocations() = SellerCatalogOptions.keralaDistricts
            override fun getSearchSuggestions() = listOf("Wayanadan Black Pepper", "Palakkadan Matta Rice")
            override fun searchProducts(query: String, categoryId: String?) =
                searchProducts(query, categoryId, null, null, ProductSortOption.POPULARITY)
            override fun searchProducts(
                query: String,
                categoryId: String?,
                maxPrice: Double?,
                location: String?,
                sortBy: ProductSortOption
            ): List<Product> {
                return SeedDataSource.keralaDemoProducts.filter { p ->
                    (query.isBlank() || p.name.contains(query, ignoreCase = true) ||
                        p.category.contains(query, ignoreCase = true)) &&
                        (categoryId == null || p.categoryId == categoryId) &&
                        (maxPrice == null || p.price <= maxPrice) &&
                        (location == null || p.sellerDistrict.equals(location, ignoreCase = true))
                }
            }
            override fun getBarterOffers(): List<BarterOffer> = SeedDataSource.keralaDemoBarterOffers
            override fun getSellerProducts(sellerName: String?): List<Product> = SeedDataSource.keralaDemoProducts
            override suspend fun fetchPublishedProducts(
                query: String,
                categoryId: String?,
                maxPrice: Double?,
                location: String?,
                sortBy: ProductSortOption,
                barterAvailable: Boolean?,
                availableOnly: Boolean?
            ): Result<List<Product>> {
                return Result.success(
                    searchProducts(query, categoryId, maxPrice, location, sortBy).filter { product ->
                        (barterAvailable != true || product.barterAvailable) &&
                            (availableOnly != true || product.inStock)
                    }
                )
            }
        }

        val homeVm = HomeViewModel(keralaRepo, InMemoryCartRepository())
        advanceUntilIdle()
        val homeState = homeVm.uiState.value
        assertEquals("Kerala", homeState.currentLocation)
        assertEquals(12, homeState.categories.size)
        assertTrue(homeState.nadanProducts.isNotEmpty())
        assertTrue(homeState.tasteOfKerala.isNotEmpty())
        assertTrue(homeState.handmadeInKerala.isNotEmpty())
        assertTrue(homeState.exchangeCorner.all { it.barterAvailable })

        val searchVm = SearchViewModel(keralaRepo, InMemoryCartRepository())
        advanceUntilIdle()
        searchVm.onLocationSelected("Wayanad")
        searchVm.onBarterOnlyToggled()
        searchVm.onInStockOnlyToggled()
        advanceUntilIdle()

        val resultsState = searchVm.uiState.value.resultsState as UiState.Success<List<Product>>
        assertFalse(resultsState.data.isEmpty())
        assertTrue(resultsState.data.all { it.sellerDistrict == "Wayanad" && it.barterAvailable && it.inStock })
    }
}
