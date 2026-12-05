package com.villagenova.app.data.model

/**
 * Icon keys used to render crisp vector category visuals without external image dependencies.
 */
enum class CategoryIconKey {
    GRAINS,
    VEGETABLES,
    HANDLOOM,
    HANDICRAFTS,
    DAIRY,
    HOMEMADE,
    POTTERY,
    SPICES,
    BAMBOO,
    HONEY,
    COCONUT,
    BANANA,
    FRUITS,
    SEAFOOD,
    SNACKS
}

/**
 * Represents a rural marketplace product category.
 */
data class Category(
    val id: String,
    val name: String,
    val subtitle: String,
    val itemCount: Int,
    val iconKey: CategoryIconKey
)
