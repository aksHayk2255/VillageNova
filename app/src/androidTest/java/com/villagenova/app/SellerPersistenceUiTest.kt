package com.villagenova.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.villagenova.app.data.local.SellerPreferences
import com.villagenova.app.data.local.VillageNovaDatabaseHelper
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.OrderStatus
import com.villagenova.app.data.repository.SqliteSellerRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SellerPersistenceUiTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(VillageNovaDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences(SellerPreferences.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun sqliteSellerProductsInventoryAndOrdersPersistAcrossRestarts() = runBlocking {
        val sellerId = "seller_persist_1"
        val repo1 = SqliteSellerRepository(
            VillageNovaDatabaseHelper(context),
            SellerPreferences(context)
        )
        repo1.loadSellerWorkspace(sellerId, "Meera Devi", "Sundarpur")

        val created = repo1.createProduct(
            sellerId = sellerId,
            sellerName = "Meera Devi",
            name = "Handmade Clay Diya Set",
            category = "Handicrafts",
            description = "Set of 12 kiln-fired terracotta diyas.",
            price = 120.0,
            quantity = 8,
            unit = "Dozen",
            imagePaths = listOf("sample://HANDICRAFTS"),
            location = "Sundarpur",
            barterAvailable = true,
            barterPreferences = "Mustard oil",
            listingStatus = ListingStatus.PUBLISHED
        ).getOrThrow()

        repo1.updateStock(created.id, sellerId, 3)
        repo1.updateLowStockThreshold(4, sellerId)
        val firstOrderId = repo1.orders.value.first().id
        repo1.updateOrderStatus(firstOrderId, sellerId, OrderStatus.CONFIRMED)

        // Simulate app restart with fresh database helper and preferences instances
        val repo2 = SqliteSellerRepository(
            VillageNovaDatabaseHelper(context),
            SellerPreferences(context)
        )
        repo2.loadSellerWorkspace(sellerId, "Meera Devi", "Sundarpur")

        val reloaded = repo2.getProductForSeller(created.id, sellerId)
        assertNotNull(reloaded)
        assertEquals("Handmade Clay Diya Set", reloaded?.name)
        assertEquals(3, reloaded?.stock)
        assertEquals(4, repo2.lowStockThreshold.value)
        assertTrue(repo2.orders.value.any { it.id == firstOrderId && it.orderStatus == OrderStatus.CONFIRMED })
    }
}
