package com.villagenova.app.data.model

/**
 * Represents an item currently in the user's shopping cart.
 */
data class CartItem(
    val product: Product,
    val quantity: Int
) {
    val subtotal: Double
        get() = product.price * quantity
}
