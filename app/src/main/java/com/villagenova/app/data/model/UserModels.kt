package com.villagenova.app.data.model

/**
 * Account roles supported across the VillageNova platform.
 * [ADMIN] is reserved for future administrative authentication and is not publicly selectable.
 */
enum class UserRole(val displayName: String) {
    CUSTOMER("Customer"),
    SELLER("Seller"),
    ADMIN("Administrator");

    companion object {
        val publicRegistrationRoles: List<UserRole> = listOf(CUSTOMER, SELLER)

        fun fromRouteArg(raw: String?): UserRole {
            val parsed = entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            return if (parsed == SELLER) SELLER else CUSTOMER
        }
    }
}

/**
 * Represents a VillageNova community member account profile.
 */
data class UserProfile(
    val id: String,
    val fullName: String,
    val email: String,
    val mobileNumber: String,
    val village: String,
    val district: String,
    val role: UserRole,
    val createdAt: Long
) {
    val primaryContact: String
        get() = mobileNumber.ifBlank { email }
}

/**
 * Identifies which custom illustration to render for an onboarding slide.
 */
enum class OnboardingIllustrationType {
    LOCAL_MARKETPLACE,
    EMPOWER_SELLERS,
    BARTER_EXCHANGE
}

/**
 * Represents a single slide on the onboarding flow.
 */
data class OnboardingPage(
    val title: String,
    val description: String,
    val highlightTag: String,
    val illustrationType: OnboardingIllustrationType
)
