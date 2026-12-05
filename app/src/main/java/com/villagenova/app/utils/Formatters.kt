package com.villagenova.app.utils

import java.text.NumberFormat
import java.util.Locale

/**
 * Formatting helpers for currency, ratings, and rural marketplace labels.
 */
object Formatters {

    private val indiaLocale: Locale = Locale.Builder()
        .setLanguage("en")
        .setRegion("IN")
        .build()

    /**
     * Formats an integer or decimal rupee price cleanly (e.g., ₹240 or ₹240.50).
     */
    fun formatCurrency(amount: Double): String {
        val formatter = NumberFormat.getNumberInstance(indiaLocale).apply {
            minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            maximumFractionDigits = 2
        }
        return "${Constants.CURRENCY_SYMBOL}${formatter.format(amount)}"
    }

    /**
     * Formats a product rating to one decimal place (e.g., "4.8").
     */
    fun formatRating(rating: Double): String = String.format(Locale.US, "%.1f", rating)
}
