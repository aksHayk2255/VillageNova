package com.villagenova.app

import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.OnboardingPage
import com.villagenova.app.data.repository.OnboardingRepository
import com.villagenova.app.viewmodel.OnboardingViewModel
import com.villagenova.app.viewmodel.SplashDestination
import com.villagenova.app.viewmodel.SplashViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingFlowViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeOnboardingRepository(
        var completed: Boolean = false
    ) : OnboardingRepository {
        var markCount = 0

        override fun getOnboardingPages(): List<OnboardingPage> = SeedDataSource.onboardingPages

        override suspend fun isOnboardingCompleted(): Boolean = completed

        override suspend fun markOnboardingCompleted() {
            completed = true
            markCount++
        }
    }

    @Test
    fun splashNavigatesToOnboardingAfterDelayWhenFirstLaunch() = runTest {
        val repository = FakeOnboardingRepository(completed = false)
        val viewModel = SplashViewModel(repository, splashDelayMs = 2000L)

        // Before 2 seconds pass, destination is still pending
        advanceTimeBy(1500L)
        assertNull(viewModel.uiState.value.destination)
        assertTrue(viewModel.uiState.value.isLoading)

        // After 2 seconds, destination resolves to ONBOARDING
        advanceTimeBy(600L)
        assertEquals(SplashDestination.ONBOARDING, viewModel.uiState.value.destination)
        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.hasNavigated)

        viewModel.onNavigated()
        assertTrue(viewModel.uiState.value.hasNavigated)
    }

    @Test
    fun splashNavigatesToLoginWhenOnboardingAlreadyCompleted() = runTest {
        val repository = FakeOnboardingRepository(completed = true)
        val viewModel = SplashViewModel(repository, splashDelayMs = 2000L)

        advanceUntilIdle()
        assertEquals(SplashDestination.LOGIN, viewModel.uiState.value.destination)
    }

    @Test
    fun onboardingPagesMatchExpectedContent() {
        val repository = FakeOnboardingRepository()
        val viewModel = OnboardingViewModel(repository)
        val pages = viewModel.uiState.value.pages

        assertEquals(3, pages.size)
        assertEquals("Discover Your Local Marketplace", pages[0].title)
        assertEquals("Empowering Rural Entrepreneurs", pages[1].title)
        assertEquals("Trade, Share and Exchange", pages[2].title)
    }

    @Test
    fun completeOnboardingPersistsOnceAndPreventsDuplicateNavigation() = runTest {
        val repository = FakeOnboardingRepository(completed = false)
        val viewModel = OnboardingViewModel(repository)

        viewModel.completeOnboarding()
        advanceUntilIdle()

        assertTrue(repository.completed)
        assertEquals(1, repository.markCount)
        assertTrue(viewModel.uiState.value.navigateToLogin)

        // Calling again before/after onNavigated should not re-trigger
        viewModel.onNavigated()
        viewModel.completeOnboarding()
        advanceUntilIdle()

        assertEquals(1, repository.markCount)
        assertFalse(viewModel.uiState.value.navigateToLogin)
        assertTrue(viewModel.uiState.value.hasNavigated)
    }
}
