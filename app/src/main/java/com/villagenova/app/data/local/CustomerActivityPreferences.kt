package com.villagenova.app.data.local

import android.content.Context
import android.content.SharedPreferences

/**
 * Snapshot of local customer browsing & search signals sent to the recommendations API.
 */
data class CustomerBrowsingSignals(
    val recentProductIds: List<String> = emptyList(),
    val recentCategories: List<String> = emptyList(),
    val recentSearchQueries: List<String> = emptyList()
)

interface CustomerActivityTracker {
    fun recordProductView(productId: String, category: String)
    fun recordSearchQuery(query: String)
    fun getSignals(): CustomerBrowsingSignals
    fun clear()
}

/**
 * SharedPreferences-backed tracker for customer product views and search history.
 */
class CustomerActivityPreferences(context: Context) : CustomerActivityTracker {
    private val preferences: SharedPreferences by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun recordProductView(productId: String, category: String) {
        if (productId.isBlank()) return
        val ids = readCsv(KEY_RECENT_IDS).toMutableList()
        ids.remove(productId)
        ids.add(0, productId)

        val cats = readCsv(KEY_RECENT_CATEGORIES).toMutableList()
        if (category.isNotBlank()) {
            cats.remove(category)
            cats.add(0, category)
        }

        preferences.edit()
            .putString(KEY_RECENT_IDS, ids.take(MAX_ITEMS).joinToString(SEP))
            .putString(KEY_RECENT_CATEGORIES, cats.take(MAX_CATEGORIES).joinToString(SEP))
            .apply()
    }

    override fun recordSearchQuery(query: String) {
        val clean = query.trim().replace(SEP, " ")
        if (clean.length < 2) return
        val queries = readCsv(KEY_SEARCH_QUERIES).toMutableList()
        queries.removeAll { it.equals(clean, ignoreCase = true) }
        queries.add(0, clean)

        preferences.edit()
            .putString(KEY_SEARCH_QUERIES, queries.take(MAX_QUERIES).joinToString(SEP))
            .apply()
    }

    override fun getSignals(): CustomerBrowsingSignals {
        return CustomerBrowsingSignals(
            recentProductIds = readCsv(KEY_RECENT_IDS),
            recentCategories = readCsv(KEY_RECENT_CATEGORIES),
            recentSearchQueries = readCsv(KEY_SEARCH_QUERIES)
        )
    }

    override fun clear() {
        preferences.edit().clear().apply()
    }

    private fun readCsv(key: String): List<String> {
        val raw = preferences.getString(key, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(SEP).map { it.trim() }.filter { it.isNotBlank() }
    }

    companion object {
        private const val PREFS_NAME = "villagenova_customer_activity"
        private const val KEY_RECENT_IDS = "recent_product_ids"
        private const val KEY_RECENT_CATEGORIES = "recent_categories"
        private const val KEY_SEARCH_QUERIES = "recent_search_queries"
        private const val SEP = "||"
        private const val MAX_ITEMS = 12
        private const val MAX_CATEGORIES = 6
        private const val MAX_QUERIES = 6
    }
}

/**
 * In-memory implementation used in JVM unit tests.
 */
class InMemoryCustomerActivityTracker : CustomerActivityTracker {
    private val recentIds = mutableListOf<String>()
    private val recentCategories = mutableListOf<String>()
    private val searchQueries = mutableListOf<String>()

    override fun recordProductView(productId: String, category: String) {
        if (productId.isBlank()) return
        recentIds.remove(productId)
        recentIds.add(0, productId)
        if (category.isNotBlank()) {
            recentCategories.remove(category)
            recentCategories.add(0, category)
        }
    }

    override fun recordSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        searchQueries.removeAll { it.equals(clean, ignoreCase = true) }
        searchQueries.add(0, clean)
    }

    override fun getSignals(): CustomerBrowsingSignals = CustomerBrowsingSignals(
        recentProductIds = recentIds.take(12),
        recentCategories = recentCategories.take(6),
        recentSearchQueries = searchQueries.take(6)
    )

    override fun clear() {
        recentIds.clear()
        recentCategories.clear()
        searchQueries.clear()
    }
}
