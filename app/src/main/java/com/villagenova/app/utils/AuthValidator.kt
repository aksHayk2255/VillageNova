package com.villagenova.app.utils

/**
 * Pure Kotlin form validation helpers for VillageNova authentication and registration flows.
 */
object AuthValidator {

    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val phoneAllowedCharsRegex = Regex("^\\+?[0-9\\s-]{10,16}$")

    fun isValidEmail(value: String): Boolean = emailRegex.matches(value.trim())

    fun isValidMobileNumber(value: String): Boolean {
        val trimmed = value.trim()
        if (!phoneAllowedCharsRegex.matches(trimmed)) return false
        val digitsOnly = trimmed.filter { it.isDigit() }
        return digitsOnly.length in 10..15
    }

    fun isValidEmailOrMobile(value: String): Boolean {
        val trimmed = value.trim()
        return isValidEmail(trimmed) || isValidMobileNumber(trimmed)
    }

    fun validateFullName(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Full name is required."
            trimmed.length < 2 -> "Enter at least 2 characters."
            else -> null
        }
    }

    fun validateContactIdentifier(identifier: String): String? {
        val trimmed = identifier.trim()
        return when {
            trimmed.isEmpty() -> "Mobile number or email is required."
            !isValidEmailOrMobile(trimmed) -> "Enter a valid 10-digit mobile number or email address."
            else -> null
        }
    }

    fun validateRequiredLocation(value: String, fieldName: String): String? {
        return if (value.trim().isEmpty()) "$fieldName is required." else null
    }

    fun validatePassword(password: String): String? {
        return when {
            password.isEmpty() -> "Password is required."
            password.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): String? {
        return when {
            confirmPassword.isEmpty() -> "Please confirm your password."
            password != confirmPassword -> "Passwords do not match."
            else -> null
        }
    }
}
