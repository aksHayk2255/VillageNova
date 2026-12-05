package com.villagenova.app.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stores lightweight seller configuration preferences such as the low-stock alert threshold.
 */
class SellerPreferences(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val preferences: SharedPreferences by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    suspend fun getLowStockThreshold(): Int = withContext(ioDispatcher) {
        preferences.getInt(KEY_LOW_STOCK_THRESHOLD, DEFAULT_LOW_STOCK_THRESHOLD)
    }

    suspend fun setLowStockThreshold(threshold: Int) = withContext(ioDispatcher) {
        val clamped = threshold.coerceIn(1, 100)
        preferences.edit().putInt(KEY_LOW_STOCK_THRESHOLD, clamped).commit()
    }

    suspend fun isSellerSeeded(sellerId: String): Boolean = withContext(ioDispatcher) {
        preferences.getBoolean("${PREFIX_SEEDED}$sellerId", false)
    }

    suspend fun markSellerSeeded(sellerId: String) = withContext(ioDispatcher) {
        preferences.edit().putBoolean("${PREFIX_SEEDED}$sellerId", true).commit()
    }

    companion object {
        const val PREFS_NAME = "villagenova_seller_prefs"
        const val KEY_LOW_STOCK_THRESHOLD = "low_stock_threshold"
        const val PREFIX_SEEDED = "seller_seeded_"
        const val DEFAULT_LOW_STOCK_THRESHOLD = 5
    }
}
