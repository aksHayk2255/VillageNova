package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.model.OnboardingPage
import com.villagenova.app.data.repository.OnboardingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the three-page Onboarding experience.
 */
data class OnboardingUiState(
    val pages: List<OnboardingPage> = emptyList(),
    val isSaving: Boolean = false,
    val navigateToLogin: Boolean = false,
    val hasNavigated: Boolean = false
)

/**
 * Manages onboarding slides and persistent completion via [OnboardingRepository].
 */
class OnboardingViewModel(
    private val onboardingRepository: OnboardingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(pages = onboardingRepository.getOnboardingPages())
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    /**
     * Persists onboarding completion (used by both Skip and Get Started) and triggers login routing once.
     */
    fun completeOnboarding() {
        val current = _uiState.value
        if (current.isSaving || current.navigateToLogin || current.hasNavigated) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            onboardingRepository.markOnboardingCompleted()
            _uiState.update {
                it.copy(
                    isSaving = false,
                    navigateToLogin = true
                )
            }
        }
    }

    fun onNavigated() {
        _uiState.update {
            it.copy(
                navigateToLogin = false,
                hasNavigated = true
            )
        }
    }
}
