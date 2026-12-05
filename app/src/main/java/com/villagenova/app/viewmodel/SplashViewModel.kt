package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.OnboardingRepository
import com.villagenova.app.utils.Constants
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Target destination after the Splash screen completes its startup sequence.
 */
enum class SplashDestination {
    ONBOARDING,
    LOGIN,
    CUSTOMER_HOME,
    SELLER_DASHBOARD,
    ADMIN_DASHBOARD
}

/**
 * UI state representing the Splash screen progress and single-shot navigation target.
 */
data class SplashUiState(
    val isLoading: Boolean = true,
    val destination: SplashDestination? = null,
    val hasNavigated: Boolean = false
)

/**
 * Coordinates the ~2 second branded splash display alongside asynchronous
 * onboarding preference and persisted user session restoration.
 */
class SplashViewModel(
    private val onboardingRepository: OnboardingRepository,
    private val authRepository: AuthRepository? = null,
    private val splashDelayMs: Long = Constants.SPLASH_DELAY_MS
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        resolveInitialDestination()
    }

    private fun resolveInitialDestination() {
        viewModelScope.launch {
            val completedDeferred = async { onboardingRepository.isOnboardingCompleted() }
            val sessionDeferred = async { authRepository?.restoreSession() }
            val delayDeferred = async { delay(splashDelayMs) }

            val isCompleted = completedDeferred.await()
            val restoredUser = sessionDeferred.await()
            delayDeferred.await()

            val target = when {
                !isCompleted -> SplashDestination.ONBOARDING
                restoredUser?.role == UserRole.ADMIN -> SplashDestination.ADMIN_DASHBOARD
                restoredUser?.role == UserRole.SELLER -> SplashDestination.SELLER_DASHBOARD
                restoredUser?.role == UserRole.CUSTOMER -> SplashDestination.CUSTOMER_HOME
                else -> SplashDestination.LOGIN
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    destination = target
                )
            }
        }
    }

    fun onNavigated() {
        _uiState.update { it.copy(hasNavigated = true) }
    }
}
