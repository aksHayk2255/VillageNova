package com.villagenova.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.villagenova.app.utils.Constants
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Persists onboarding completion state in [SharedPreferences] off the main thread.
 */
class OnboardingPreferences(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val preferences: SharedPreferences by lazy {
        context.applicationContext.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
    }

    suspend fun isOnboardingCompleted(): Boolean = withContext(ioDispatcher) {
        preferences.getBoolean(Constants.KEY_ONBOARDING_COMPLETED, false)
    }

    suspend fun setOnboardingCompleted(completed: Boolean) = withContext(ioDispatcher) {
        preferences.edit()
            .putBoolean(Constants.KEY_ONBOARDING_COMPLETED, completed)
            .commit()
    }
}
