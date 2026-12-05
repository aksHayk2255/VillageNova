package com.villagenova.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.villagenova.app.data.local.OnboardingPreferences
import com.villagenova.app.data.repository.LocalOnboardingRepository
import com.villagenova.app.ui.screens.onboarding.OnboardingScreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Constants
import com.villagenova.app.viewmodel.OnboardingViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var preferences: OnboardingPreferences
    private lateinit var repository: LocalOnboardingRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        preferences = OnboardingPreferences(context)
        repository = LocalOnboardingRepository(preferences)
    }

    @Test
    fun onboardingPagesAdvanceAndGetStartedPersistsCompletion() {
        var navigatedToLogin = false
        val viewModel = OnboardingViewModel(repository)

        composeRule.setContent {
            VillageNovaTheme {
                OnboardingScreen(
                    viewModel = viewModel,
                    onNavigateToLogin = { navigatedToLogin = true }
                )
            }
        }

        composeRule.onNodeWithText("Discover Your Local Marketplace").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Empowering Rural Entrepreneurs").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Trade, Share and Exchange").assertIsDisplayed()
        composeRule.onNodeWithText("Get Started").assertIsDisplayed().performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) { navigatedToLogin }
        val persisted = runBlocking { preferences.isOnboardingCompleted() }
        assertTrue(persisted)
    }

    @Test
    fun skipButtonPersistsCompletionAndNavigatesToLogin() {
        var navigatedToLogin = false
        val viewModel = OnboardingViewModel(repository)

        composeRule.setContent {
            VillageNovaTheme {
                OnboardingScreen(
                    viewModel = viewModel,
                    onNavigateToLogin = { navigatedToLogin = true }
                )
            }
        }

        composeRule.onNodeWithText("Skip").performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) { navigatedToLogin }
        val persisted = runBlocking { preferences.isOnboardingCompleted() }
        assertTrue(persisted)
    }
}
