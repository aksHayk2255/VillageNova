package com.villagenova.app.utils

/**
 * Pure Kotlin validation helpers for Checkout shipping address fields.
 */
object CheckoutValidator {

    private val pinCodeRegex = Regex("^[1-9][0-9]{5}$")

    fun validateFullName(name: String): String? =
        if (name.trim().length < 2) "Recipient full name is required." else null

    fun validateMobileNumber(mobile: String): String? = when {
        mobile.trim().isEmpty() -> "Mobile number is required."
        !AuthValidator.isValidMobileNumber(mobile) -> "Enter a valid 10-digit mobile number."
        else -> null
    }

    fun validateHouseName(houseName: String): String? =
        if (houseName.trim().isEmpty()) "House name / street is required." else null

    fun validateVillage(village: String): String? =
        if (village.trim().isEmpty()) "Village / town is required." else null

    fun validateDistrict(district: String): String? =
        if (district.trim().isEmpty()) "District is required." else null

    fun validatePinCode(pinCode: String): String? = when {
        pinCode.trim().isEmpty() -> "PIN code is required."
        !pinCodeRegex.matches(pinCode.trim()) -> "Enter a valid 6-digit PIN code."
        else -> null
    }
}
