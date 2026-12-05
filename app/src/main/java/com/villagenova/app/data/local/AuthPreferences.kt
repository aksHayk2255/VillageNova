package com.villagenova.app.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.utils.Constants
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Local [SharedPreferences] storage for demonstration authentication session,
 * persisted user role, and Remember Me preferences.
 */
class AuthPreferences(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val preferences: SharedPreferences by lazy {
        context.applicationContext.getSharedPreferences(Constants.AUTH_PREFS_NAME, Context.MODE_PRIVATE)
    }

    suspend fun saveSession(user: UserProfile, rememberMe: Boolean) = withContext(ioDispatcher) {
        preferences.edit()
            .putBoolean(KEY_REMEMBER_ME, rememberMe)
            .putString(KEY_REMEMBERED_IDENTIFIER, if (rememberMe) user.primaryContact else "")
            .putBoolean(KEY_HAS_SESSION, rememberMe)
            .putString(KEY_USER_ID, user.id)
            .putString(KEY_FULL_NAME, user.fullName)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_MOBILE, user.mobileNumber)
            .putString(KEY_VILLAGE, user.village)
            .putString(KEY_DISTRICT, user.district)
            .putString(KEY_ROLE, user.role.name)
            .putLong(KEY_CREATED_AT, user.createdAt)
            .commit()
    }

    suspend fun saveRegisteredAccount(user: UserProfile, password: String) = withContext(ioDispatcher) {
        val normalizedContact = user.primaryContact.lowercase()
        val salt = generateSalt()
        val hash = hashPassword(password, salt)
        preferences.edit()
            .putString("${PREFIX_ACCOUNT_NAME}$normalizedContact", user.fullName)
            .putString("${PREFIX_ACCOUNT_EMAIL}$normalizedContact", user.email)
            .putString("${PREFIX_ACCOUNT_MOBILE}$normalizedContact", user.mobileNumber)
            .putString("${PREFIX_ACCOUNT_VILLAGE}$normalizedContact", user.village)
            .putString("${PREFIX_ACCOUNT_DISTRICT}$normalizedContact", user.district)
            .putString("${PREFIX_ACCOUNT_ROLE}$normalizedContact", user.role.name)
            .putString("${PREFIX_ACCOUNT_SALT}$normalizedContact", salt)
            .putString("${PREFIX_ACCOUNT_HASH}$normalizedContact", hash)
            .remove("${PREFIX_ACCOUNT_PASSWORD}$normalizedContact")
            .putLong("${PREFIX_ACCOUNT_CREATED}$normalizedContact", user.createdAt)
            .putString("${PREFIX_ACCOUNT_ID}$normalizedContact", user.id)
            .commit()
    }

    suspend fun findRegisteredAccount(identifier: String, password: String): UserProfile? =
        withContext(ioDispatcher) {
            val key = identifier.trim().lowercase()
            val salt = preferences.getString("${PREFIX_ACCOUNT_SALT}$key", null)
            val storedHash = preferences.getString("${PREFIX_ACCOUNT_HASH}$key", null)
            val legacyPwd = preferences.getString("${PREFIX_ACCOUNT_PASSWORD}$key", null)

            val valid = when {
                !salt.isNullOrBlank() && !storedHash.isNullOrBlank() -> {
                    val candidateHash = hashPassword(password, salt)
                    MessageDigest.isEqual(
                        storedHash.toByteArray(Charsets.UTF_8),
                        candidateHash.toByteArray(Charsets.UTF_8)
                    )
                }
                legacyPwd != null -> {
                    // Purge legacy plaintext credential once checked
                    val matched = legacyPwd == password
                    if (matched) {
                        val migratedSalt = generateSalt()
                        preferences.edit()
                            .putString("${PREFIX_ACCOUNT_SALT}$key", migratedSalt)
                            .putString("${PREFIX_ACCOUNT_HASH}$key", hashPassword(password, migratedSalt))
                            .remove("${PREFIX_ACCOUNT_PASSWORD}$key")
                            .apply()
                    }
                    matched
                }
                else -> false
            }
            if (!valid) return@withContext null

            val roleName = preferences.getString("${PREFIX_ACCOUNT_ROLE}$key", UserRole.CUSTOMER.name)
            val parsedRole = UserRole.entries.firstOrNull { it.name == roleName } ?: UserRole.CUSTOMER
            UserProfile(
                id = preferences.getString("${PREFIX_ACCOUNT_ID}$key", "user_local") ?: "user_local",
                fullName = preferences.getString("${PREFIX_ACCOUNT_NAME}$key", "") ?: "",
                email = preferences.getString("${PREFIX_ACCOUNT_EMAIL}$key", "") ?: "",
                mobileNumber = preferences.getString("${PREFIX_ACCOUNT_MOBILE}$key", "") ?: "",
                village = preferences.getString("${PREFIX_ACCOUNT_VILLAGE}$key", "") ?: "",
                district = preferences.getString("${PREFIX_ACCOUNT_DISTRICT}$key", "") ?: "",
                role = parsedRole,
                createdAt = preferences.getLong("${PREFIX_ACCOUNT_CREATED}$key", 0L)
            )
        }

    suspend fun hasRegisteredAccount(identifier: String): Boolean = withContext(ioDispatcher) {
        val key = identifier.trim().lowercase()
        preferences.contains("${PREFIX_ACCOUNT_ID}$key")
    }

    suspend fun loadPersistedSession(): UserProfile? = withContext(ioDispatcher) {
        if (!preferences.getBoolean(KEY_HAS_SESSION, false)) return@withContext null
        val id = preferences.getString(KEY_USER_ID, null) ?: return@withContext null
        val fullName = preferences.getString(KEY_FULL_NAME, null) ?: return@withContext null
        val roleName = preferences.getString(KEY_ROLE, UserRole.CUSTOMER.name)
        val role = UserRole.entries.firstOrNull { it.name == roleName } ?: UserRole.CUSTOMER

        UserProfile(
            id = id,
            fullName = fullName,
            email = preferences.getString(KEY_EMAIL, "") ?: "",
            mobileNumber = preferences.getString(KEY_MOBILE, "") ?: "",
            village = preferences.getString(KEY_VILLAGE, "") ?: "",
            district = preferences.getString(KEY_DISTRICT, "") ?: "",
            role = role,
            createdAt = preferences.getLong(KEY_CREATED_AT, 0L)
        )
    }

    suspend fun getRememberedIdentifier(): String = withContext(ioDispatcher) {
        if (preferences.getBoolean(KEY_REMEMBER_ME, false)) {
            preferences.getString(KEY_REMEMBERED_IDENTIFIER, "") ?: ""
        } else {
            ""
        }
    }

    suspend fun isRememberMeEnabled(): Boolean = withContext(ioDispatcher) {
        preferences.getBoolean(KEY_REMEMBER_ME, false)
    }

    suspend fun clearSession() = withContext(ioDispatcher) {
        preferences.edit()
            .putBoolean(KEY_HAS_SESSION, false)
            .remove(KEY_USER_ID)
            .remove(KEY_FULL_NAME)
            .remove(KEY_EMAIL)
            .remove(KEY_MOBILE)
            .remove(KEY_VILLAGE)
            .remove(KEY_DISTRICT)
            .remove(KEY_ROLE)
            .remove(KEY_CREATED_AT)
            .commit()
    }

    private companion object {
        const val KEY_HAS_SESSION = "has_active_session"
        const val KEY_REMEMBER_ME = "remember_me"
        const val KEY_REMEMBERED_IDENTIFIER = "remembered_identifier"
        const val KEY_USER_ID = "user_id"
        const val KEY_FULL_NAME = "full_name"
        const val KEY_EMAIL = "email"
        const val KEY_MOBILE = "mobile_number"
        const val KEY_VILLAGE = "village"
        const val KEY_DISTRICT = "district"
        const val KEY_ROLE = "user_role"
        const val KEY_CREATED_AT = "created_at"

        const val PREFIX_ACCOUNT_ID = "acct_id_"
        const val PREFIX_ACCOUNT_NAME = "acct_name_"
        const val PREFIX_ACCOUNT_EMAIL = "acct_email_"
        const val PREFIX_ACCOUNT_MOBILE = "acct_mobile_"
        const val PREFIX_ACCOUNT_VILLAGE = "acct_village_"
        const val PREFIX_ACCOUNT_DISTRICT = "acct_district_"
        const val PREFIX_ACCOUNT_ROLE = "acct_role_"
        const val PREFIX_ACCOUNT_SALT = "acct_salt_"
        const val PREFIX_ACCOUNT_HASH = "acct_hash_"
        const val PREFIX_ACCOUNT_PASSWORD = "acct_pwd_"
        const val PREFIX_ACCOUNT_CREATED = "acct_created_"

        private fun generateSalt(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            return Base64.encodeToString(bytes, Base64.NO_WRAP)
        }

        private fun hashPassword(password: String, salt: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(salt.toByteArray(Charsets.UTF_8))
            val hashed = digest.digest(password.toByteArray(Charsets.UTF_8))
            return Base64.encodeToString(hashed, Base64.NO_WRAP)
        }
    }
}
