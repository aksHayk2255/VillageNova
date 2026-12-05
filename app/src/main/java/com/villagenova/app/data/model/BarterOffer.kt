package com.villagenova.app.data.model

/**
 * Status of a community barter exchange listing.
 */
enum class BarterStatus {
    OPEN,
    NEGOTIATING,
    MATCHED
}

/**
 * Represents a peer-to-peer rural barter listing.
 */
data class BarterOffer(
    val id: String,
    val offeredItem: String,
    val offeredQuantity: String,
    val requestedItem: String,
    val traderName: String,
    val villageName: String,
    val estimatedValue: Double,
    val status: BarterStatus = BarterStatus.OPEN
)
