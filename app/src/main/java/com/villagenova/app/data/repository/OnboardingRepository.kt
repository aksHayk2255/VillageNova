package com.villagenova.app.data.repository

import com.villagenova.app.data.local.OnboardingPreferences
import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.OnboardingPage

/**
 * Repository contract for onboarding slides and persistent completion status.
 */
interface OnboardingRepository {
    fun getOnboardingPages(): List<OnboardingPage>
    suspend fun isOnboardingCompleted(): Boolean
    suspend fun markOnboardingCompleted()
}

/**
 * Local implementation backed by [OnboardingPreferences] and [SeedDataSource].
 */
class LocalOnboardingRepository(
    private val onboardingPreferences: OnboardingPreferences
) : OnboardingRepository {

    override fun getOnboardingPages(): List<OnboardingPage> = SeedDataSource.onboardingPages

    override suspend fun isOnboardingCompleted(): Boolean =
        onboardingPreferences.isOnboardingCompleted()

    override suspend fun markOnboardingCompleted() {
        onboardingPreferences.setOnboardingCompleted(true)
    }
}
