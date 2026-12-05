package com.villagenova.app.data.remote

import com.villagenova.app.data.local.AuthPreferences
import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.utils.AuthValidator
import java.util.UUID

/**
 * Authentication service boundary designed for seamless drop-in replacement
 * with Firebase Authentication in a future phase.
 */
interface AuthService {
    suspend fun signIn(identifier: String, password: String): Result<UserProfile>
    suspend fun register(
        fullName: String,
        identifier: String,
        village: String,
        district: String,
        password: String,
        role: UserRole
    ): Result<UserProfile>
    suspend fun requestPasswordRecovery(identifier: String): Result<String>
    suspend fun signOut()
}

/**
 * Local demonstration implementation of [AuthService] backed by [AuthPreferences]
 * and seeded demo accounts. Not intended for production security.
 */
class LocalDemoAuthService(
    private val authPreferences: AuthPreferences
) : AuthService {

    override suspend fun signIn(identifier: String, password: String): Result<UserProfile> {
        val trimmedId = identifier.trim()

        // 1. Check locally registered accounts first
        val registered = authPreferences.findRegisteredAccount(trimmedId, password)
        if (registered != null) {
            return Result.success(registered)
        }

        // 2. Check built-in demonstration accounts (password: demo123)
        val demoMatch = when {
            (trimmedId.equals(SeedDataSource.defaultCustomerProfile.email, ignoreCase = true) ||
                trimmedId == SeedDataSource.defaultCustomerProfile.mobileNumber) &&
                password == DEMO_PASSWORD -> SeedDataSource.defaultCustomerProfile

            (trimmedId.equals(SeedDataSource.defaultSellerProfile.email, ignoreCase = true) ||
                trimmedId == SeedDataSource.defaultSellerProfile.mobileNumber) &&
                password == DEMO_PASSWORD -> SeedDataSource.defaultSellerProfile

            else -> null
        }

        return if (demoMatch != null) {
            Result.success(demoMatch)
        } else {
            Result.failure(
                IllegalArgumentException(
                    "Invalid credentials. Register a new account or select a demo account below."
                )
            )
        }
    }

    override suspend fun register(
        fullName: String,
        identifier: String,
        village: String,
        district: String,
        password: String,
        role: UserRole
    ): Result<UserProfile> {
        if (role == UserRole.ADMIN) {
            return Result.failure(
                IllegalArgumentException("Administrator accounts cannot be created via public registration.")
            )
        }

        val trimmedContact = identifier.trim()
        val isEmail = AuthValidator.isValidEmail(trimmedContact)
        val user = UserProfile(
            id = "vn_${UUID.randomUUID().toString().take(8)}",
            fullName = fullName.trim(),
            email = if (isEmail) trimmedContact else "",
            mobileNumber = if (isEmail) "" else trimmedContact,
            village = village.trim(),
            district = district.trim(),
            role = role,
            createdAt = System.currentTimeMillis()
        )
        authPreferences.saveRegisteredAccount(user, password)
        return Result.success(user)
    }

    override suspend fun requestPasswordRecovery(identifier: String): Result<String> {
        val trimmed = identifier.trim()
        val knownAccount = authPreferences.hasRegisteredAccount(trimmed) ||
            trimmed.equals(SeedDataSource.defaultCustomerProfile.email, ignoreCase = true) ||
            trimmed == SeedDataSource.defaultCustomerProfile.mobileNumber ||
            trimmed.equals(SeedDataSource.defaultSellerProfile.email, ignoreCase = true) ||
            trimmed == SeedDataSource.defaultSellerProfile.mobileNumber

        val message = if (knownAccount) {
            "Local Demo Mode: Account found for $trimmed. Real OTP and email reset links are not active yet and will use Firebase Authentication in a future release."
        } else {
            "Local Demo Mode: Recovery preview submitted for $trimmed. Real OTP/email verification is not implemented in this offline demo."
        }
        return Result.success(message)
    }

    override suspend fun signOut() {
        // Local session state is cleared by AuthRepository/AuthPreferences.
    }

    companion object {
        const val DEMO_PASSWORD = "demo123"
    }
}
