package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.remote.LocalDemoAuthService
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.utils.AuthValidator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Form, validation, loading, and outcome state for Login, Registration, and Forgot Password screens.
 */
data class AuthUiState(
    val selectedRole: UserRole? = null,
    val fullName: String = "",
    val identifier: String = "",
    val village: String = "",
    val district: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val rememberMe: Boolean = true,
    val recoveryIdentifier: String = "",
    val fullNameError: String? = null,
    val identifierError: String? = null,
    val villageError: String? = null,
    val districtError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val recoveryError: String? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val recoveryStatusMessage: String? = null,
    val isLoading: Boolean = false,
    val authenticatedUser: UserProfile? = null
)

/**
 * Manages authentication state, strict field validation, local demo sessions, and role-based routing.
 */
class AuthViewModel(
    private val authRepository: AuthRepository,
    private val authOperationDelayMs: Long = 350L
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        loadRememberedLoginState()
    }

    private fun loadRememberedLoginState() {
        viewModelScope.launch {
            val remembered = authRepository.getRememberedIdentifier()
            val rememberEnabled = authRepository.isRememberMeEnabled()
            if (remembered.isNotBlank()) {
                _uiState.update {
                    it.copy(
                        identifier = remembered,
                        rememberMe = rememberEnabled
                    )
                }
            }
        }
    }

    fun selectRole(role: UserRole) {
        if (role == UserRole.ADMIN) return
        _uiState.update { it.copy(selectedRole = role, errorMessage = null) }
    }

    fun initializeRegistrationRole(role: UserRole) {
        val safeRole = if (role == UserRole.SELLER) UserRole.SELLER else UserRole.CUSTOMER
        _uiState.update {
            it.copy(
                selectedRole = safeRole,
                errorMessage = null,
                successMessage = null,
                authenticatedUser = null
            )
        }
    }

    fun onFullNameChange(value: String) {
        _uiState.update {
            it.copy(fullName = value, fullNameError = null, errorMessage = null)
        }
    }

    fun onIdentifierChange(value: String) {
        _uiState.update {
            it.copy(identifier = value, identifierError = null, errorMessage = null)
        }
    }

    fun onVillageChange(value: String) {
        _uiState.update {
            it.copy(village = value, villageError = null, errorMessage = null)
        }
    }

    fun onDistrictChange(value: String) {
        _uiState.update {
            it.copy(district = value, districtError = null, errorMessage = null)
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(password = value, passwordError = null, errorMessage = null)
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update {
            it.copy(confirmPassword = value, confirmPasswordError = null, errorMessage = null)
        }
    }

    fun onRememberMeChange(checked: Boolean) {
        _uiState.update { it.copy(rememberMe = checked) }
    }

    fun onRecoveryIdentifierChange(value: String) {
        _uiState.update {
            it.copy(
                recoveryIdentifier = value,
                recoveryError = null,
                recoveryStatusMessage = null
            )
        }
    }

    /**
     * Populates credentials for a local demonstration account to simplify testing Customer & Seller flows.
     */
    fun fillDemoCredentials(role: UserRole) {
        if (role == UserRole.ADMIN) return
        val demoIdentifier = if (role == UserRole.SELLER) {
            SeedDataSource.defaultSellerProfile.email
        } else {
            SeedDataSource.defaultCustomerProfile.email
        }
        _uiState.update {
            it.copy(
                identifier = demoIdentifier,
                password = LocalDemoAuthService.DEMO_PASSWORD,
                identifierError = null,
                passwordError = null,
                errorMessage = null
            )
        }
    }

    fun submitLogin() {
        val current = _uiState.value
        if (current.isLoading) return

        val identifierError = AuthValidator.validateContactIdentifier(current.identifier)
        val passwordError = AuthValidator.validatePassword(current.password)

        if (identifierError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    identifierError = identifierError,
                    passwordError = passwordError,
                    errorMessage = "Please review the highlighted fields."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            if (authOperationDelayMs > 0L) delay(authOperationDelayMs)

            val result = authRepository.signIn(
                identifier = current.identifier,
                password = current.password,
                rememberMe = current.rememberMe
            )

            result.fold(
                onSuccess = { user ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Signed in as ${user.fullName} (${user.role.displayName}).",
                            authenticatedUser = user
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to sign in."
                        )
                    }
                }
            )
        }
    }

    fun submitRegister(roleOverride: UserRole? = null) {
        val current = _uiState.value
        if (current.isLoading) return

        val chosenRole = roleOverride ?: current.selectedRole ?: UserRole.CUSTOMER
        if (chosenRole == UserRole.ADMIN) {
            _uiState.update {
                it.copy(errorMessage = "Administrator registration is restricted.")
            }
            return
        }

        val fullNameError = AuthValidator.validateFullName(current.fullName)
        val identifierError = AuthValidator.validateContactIdentifier(current.identifier)
        val villageError = AuthValidator.validateRequiredLocation(current.village, "Village / Gram Panchayat")
        val districtError = AuthValidator.validateRequiredLocation(current.district, "District")
        val passwordError = AuthValidator.validatePassword(current.password)
        val confirmError = AuthValidator.validateConfirmPassword(current.password, current.confirmPassword)

        if (listOf(fullNameError, identifierError, villageError, districtError, passwordError, confirmError).any { it != null }) {
            _uiState.update {
                it.copy(
                    fullNameError = fullNameError,
                    identifierError = identifierError,
                    villageError = villageError,
                    districtError = districtError,
                    passwordError = passwordError,
                    confirmPasswordError = confirmError,
                    errorMessage = "Please fix the errors above to create your account."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            if (authOperationDelayMs > 0L) delay(authOperationDelayMs)

            val result = authRepository.register(
                fullName = current.fullName,
                identifier = current.identifier,
                village = current.village,
                district = current.district,
                password = current.password,
                role = chosenRole
            )

            result.fold(
                onSuccess = { user ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Account created for ${user.fullName} (${user.role.displayName}).",
                            authenticatedUser = user
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Registration failed."
                        )
                    }
                }
            )
        }
    }

    fun submitForgotPassword() {
        val current = _uiState.value
        if (current.isLoading) return

        val contactError = AuthValidator.validateContactIdentifier(current.recoveryIdentifier)
        if (contactError != null) {
            _uiState.update { it.copy(recoveryError = contactError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, recoveryError = null, recoveryStatusMessage = null) }
            if (authOperationDelayMs > 0L) delay(authOperationDelayMs)

            val result = authRepository.requestPasswordRecovery(current.recoveryIdentifier)
            result.fold(
                onSuccess = { msg ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            recoveryStatusMessage = msg
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            recoveryError = error.message ?: "Unable to process recovery preview."
                        )
                    }
                }
            )
        }
    }

    fun consumeAuthenticationSuccess() {
        _uiState.update {
            it.copy(
                authenticatedUser = null,
                password = "",
                confirmPassword = "",
                successMessage = null
            )
        }
    }

    fun clearTransientFeedback() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                successMessage = null,
                recoveryStatusMessage = null,
                recoveryError = null
            )
        }
    }
}
