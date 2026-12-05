package com.villagenova.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.villagenova.app.data.remote.StubRemoteDataSource
import com.villagenova.app.data.repository.DefaultMarketplaceRepository
import com.villagenova.app.data.repository.InMemoryCartRepository
import com.villagenova.app.ui.screens.home.HomeScreen
import com.villagenova.app.ui.screens.home.ProductDetailsScreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.viewmodel.HomeViewModel
import com.villagenova.app.viewmodel.ProductDetailsViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProductDiscoveryUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val repository = DefaultMarketplaceRepository(StubRemoteDataSource())

    @Test
    fun homeScreenDisplaysBannerCategoriesAndCommunityPicks() {
        val cart = InMemoryCartRepository()
        val homeVm = HomeViewModel(repository, cart)
        var clickedProductId: String? = null

        composeRule.setContent {
            VillageNovaTheme(darkTheme = true) {
                HomeScreen(
                    viewModel = homeVm,
                    onOpenSearch = {},
                    onOpenBarter = {},
                    onProductClick = { clickedProductId = it },
                    onOpenSellerDashboard = {}
                )
            }
        }

        composeRule.onNodeWithText("Sundarpur Cluster").assertIsDisplayed()
        composeRule.onNodeWithText("Connecting Villages, Empowering Communities.").assertIsDisplayed()
        composeRule.onNodeWithText("Village Categories").assertIsDisplayed()
        composeRule.onNodeWithText("Community Picks").assertIsDisplayed()
        composeRule.onNodeWithText("Organic Finger Millet (Ragi)").assertIsDisplayed().performClick()

        assertTrue(clickedProductId == "prod_1")
    }

    @Test
    fun productDetailsShowsBarterOnlyWhenEligibleAndAddsToCart() {
        val cart = InMemoryCartRepository()
        cart.clearCart()
        val detailsVm = ProductDetailsViewModel(repository, cart)

        composeRule.setContent {
            VillageNovaTheme(darkTheme = true) {
                ProductDetailsScreen(
                    productId = "prod_1",
                    viewModel = detailsVm,
                    onNavigateBack = {},
                    onNavigateToCart = {},
                    onRequestBarter = {}
                )
            }
        }

        composeRule.onNodeWithText("Organic Finger Millet (Ragi)").assertIsDisplayed()
        composeRule.onNodeWithText("Lakshmi Devi Farms").assertIsDisplayed()
        composeRule.onNodeWithText("Request Barter (Turmeric or Pulses)").assertIsDisplayed()
        composeRule.onNodeWithText("Add to Cart • ₹180").performClick()

        assertTrue(cart.cartItems.value.firstOrNull()?.product?.id == "prod_1")
    }
}
