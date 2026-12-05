package com.villagenova.app.utils

/**
 * Pure Kotlin validation helpers for Seller product creation and editing forms.
 */
object ProductValidator {

    fun validateName(name: String): String? =
        if (name.trim().length < 2) "Product name must be at least 2 characters." else null

    fun validateCategory(category: String): String? =
        if (category.trim().isEmpty()) "Please select a category." else null

    fun validateDescription(description: String): String? =
        if (description.trim().length < 10) "Description must be at least 10 characters." else null

    fun validatePrice(priceInput: String): String? {
        val parsed = priceInput.trim().toDoubleOrNull()
        return when {
            priceInput.trim().isEmpty() -> "Price in INR is required."
            parsed == null || parsed <= 0.0 -> "Enter a valid positive price."
            else -> null
        }
    }

    fun validateQuantity(quantityInput: String): String? {
        val parsed = quantityInput.trim().toIntOrNull()
        return when {
            quantityInput.trim().isEmpty() -> "Available quantity is required."
            parsed == null || parsed <= 0 -> "Quantity must be a positive whole number."
            else -> null
        }
    }

    fun validateUnit(unit: String): String? =
        if (unit.trim().isEmpty()) "Please select a unit." else null

    fun validateLocation(location: String): String? =
        if (location.trim().isEmpty()) "Seller location is required." else null

    fun validateImages(imagePaths: List<String>): String? =
        if (imagePaths.isEmpty()) "Add at least one product image." else null
}
