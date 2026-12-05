package com.villagenova.app

import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.OnboardingPage
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.OnboardingRepository
import com.villagenova.app.utils.AuthValidator
import com.villagenova.app.viewmodel.AuthViewModel
import com.villagenova.app.viewmodel.ProfileViewModel
import com.villagenova.app.viewmodel.SplashDestination
import com.villagenova.app.viewmodel.SplashViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthFlowTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeAuthRepository : AuthRepository {
        private val _currentUser = MutableStateFlow<UserProfile?>(null)
        override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

        var persistedSession: UserProfile? = null
        var rememberedId: String = ""
        var rememberMeEnabled: Boolean = false
        private val registeredUsers = mutableMapOf<String, Pair<UserProfile, String>>()

        override suspend fun restoreSession(): UserProfile? {
            _currentUser.value = persistedSession
            return persistedSession
        }

        override suspend fun getRememberedIdentifier(): String = rememberedId

        override suspend fun isRememberMeEnabled(): Boolean = rememberMeEnabled

        override suspend fun signIn(
            identifier: String,
            password: String,
            rememberMe: Boolean
        ): Result<UserProfile> {
            val trimmed = identifier.trim()
            val registered = registeredUsers[trimmed.lowercase()]
            val matched = when {
                registered != null && registered.second == password -> registered.first
                trimmed.equals(SeedDataSource.defaultCustomerProfile.email, ignoreCase = true) &&
                    password == "demo123" -> SeedDataSource.defaultCustomerProfile
                trimmed.equals(SeedDataSource.defaultSellerProfile.email, ignoreCase = true) &&
                    password == "demo123" -> SeedDataSource.defaultSellerProfile
                else -> null
            } ?: return Result.failure(IllegalArgumentException("Invalid credentials"))

            rememberMeEnabled = rememberMe
            rememberedId = if (rememberMe) matched.primaryContact else ""
            persistedSession = if (rememberMe) matched else null
            _currentUser.value = matched
            return Result.success(matched)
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
                return Result.failure(IllegalArgumentException("Admin role not allowed"))
            }
            val isEmail = AuthValidator.isValidEmail(identifier)
            val profile = UserProfile(
                id = "test_user_${registeredUsers.size + 1}",
                fullName = fullName.trim(),
                email = if (isEmail) identifier.trim() else "",
                mobileNumber = if (isEmail) "" else identifier.trim(),
                village = village.trim(),
                district = district.trim(),
                role = role,
                createdAt = 123456L
            )
            registeredUsers[profile.primaryContact.lowercase()] = profile to password
            persistedSession = profile
            _currentUser.value = profile
            return Result.success(profile)
        }

        override suspend fun requestPasswordRecovery(identifier: String): Result<String> =
            Result.success("Local Demo Mode: recovery preview for $identifier")

        override suspend fun signOut() {
            persistedSession = null
            _currentUser.value = null
        }
    }

    private class CompletedOnboardingRepository : OnboardingRepository {
        override fun getOnboardingPages(): List<OnboardingPage> = SeedDataSource.onboardingPages
        override suspend fun isOnboardingCompleted(): Boolean = true
        override suspend fun markOnboardingCompleted() = Unit
    }

    @Test
    fun customerRegistrationSucceedsWithValidFields() = runTest {
        val repo = FakeAuthRepository()
        val viewModel = AuthViewModel(repo, authOperationDelayMs = 0L)

        viewModel.initializeRegistrationRole(UserRole.CUSTOMER)
        viewModel.onFullNameChange("Rohan Kumar")
        viewModel.onIdentifierChange("+91 98765 00001")
        viewModel.onVillageChange("Sundarpur")
        viewModel.onDistrictChange("Varanasi")
        viewModel.onPasswordChange("secret123")
        viewModel.onConfirmPasswordChange("secret123")
        viewModel.submitRegister()
        advanceUntilIdle()

        val user = viewModel.uiState.value.authenticatedUser
        assertNotNull(user)
        assertEquals(UserRole.CUSTOMER, user?.role)
        assertEquals("+91 98765 00001", user?.mobileNumber)
        assertEquals("", user?.email)
        assertEquals(user, repo.currentUser.value)
    }

    @Test
    fun sellerRegistrationSucceedsAndAdminCannotBeSelectedPublicly() = runTest {
        val repo = FakeAuthRepository()
        val viewModel = AuthViewModel(repo, authOperationDelayMs = 0L)

        assertFalse(UserRole.publicRegistrationRoles.contains(UserRole.ADMIN))
        assertEquals(UserRole.CUSTOMER, UserRole.fromRouteArg("ADMIN"))

        viewModel.initializeRegistrationRole(UserRole.SELLER)
        viewModel.onFullNameChange("Meera Devi")
        viewModel.onIdentifierChange("meera@villagenova.app")
        viewModel.onVillageChange("Chanderi")
        viewModel.onDistrictChange("Ashoknagar")
        viewModel.onPasswordChange("seller123")
        viewModel.onConfirmPasswordChange("seller123")
        viewModel.submitRegister()
        advanceUntilIdle()

        val user = viewModel.uiState.value.authenticatedUser
        assertNotNull(user)
        assertEquals(UserRole.SELLER, user?.role)
        assertEquals("meera@villagenova.app", user?.email)
    }

    @Test
    fun emptyRegistrationFormShowsValidationErrors() = runTest {
        val repo = FakeAuthRepository()
        val viewModel = AuthViewModel(repo, authOperationDelayMs = 0L)

        viewModel.submitRegister(UserRole.CUSTOMER)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.fullNameError)
        assertNotNull(state.identifierError)
        assertNotNull(state.villageError)
        assertNotNull(state.districtError)
        assertNotNull(state.passwordError)
        assertNotNull(state.confirmPasswordError)
        assertNull(state.authenticatedUser)
    }

    @Test
    fun invalidEmailOrMobileFailsValidation() = runTest {
        val repo = FakeAuthRepository()
        val viewModel = AuthViewModel(repo, authOperationDelayMs = 0L)

        viewModel.onIdentifierChange("not-an-email-or-phone")
        viewModel.onPasswordChange("demo123")
        viewModel.submitLogin()
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.identifierError)
        assertNull(viewModel.uiState.value.authenticatedUser)
    }

    @Test
    fun passwordMismatchShowsConfirmPasswordError() = runTest {
        val repo = FakeAuthRepository()
        val viewModel = AuthViewModel(repo, authOperationDelayMs = 0L)

        viewModel.onFullNameChange("Aarav")
        viewModel.onIdentifierChange("aarav@example.com")
        viewModel.onVillageChange("Rampur")
        viewModel.onDistrictChange("Varanasi")
        viewModel.onPasswordChange("password1")
        viewModel.onConfirmPasswordChange("password2")
        viewModel.submitRegister(UserRole.CUSTOMER)
        advanceUntilIdle()

        assertEquals("Passwords do not match.", viewModel.uiState.value.confirmPasswordError)
        assertNull(viewModel.uiState.value.authenticatedUser)
    }

    @Test
    fun demoLoginAndRoleBasedSplashNavigationWorkForCustomerAndSeller() = runTest {
        val repo = FakeAuthRepository()
        val authVm = AuthViewModel(repo, authOperationDelayMs = 0L)

        // Demo Customer Login -> Splash restores CUSTOMER_HOME
        authVm.fillDemoCredentials(UserRole.CUSTOMER)
        authVm.submitLogin()
        advanceUntilIdle()
        assertEquals(UserRole.CUSTOMER, authVm.uiState.value.authenticatedUser?.role)

        val customerSplash = SplashViewModel(CompletedOnboardingRepository(), repo, splashDelayMs = 0L)
        advanceUntilIdle()
        assertEquals(SplashDestination.CUSTOMER_HOME, customerSplash.uiState.value.destination)

        // Logout clears session -> Splash goes back to LOGIN
        val profileVm = ProfileViewModel(repo)
        var signedOutCallbackCalled = false
        profileVm.signOut { signedOutCallbackCalled = true }
        advanceUntilIdle()
        assertTrue(signedOutCallbackCalled)
        assertNull(repo.currentUser.value)

        val loggedOutSplash = SplashViewModel(CompletedOnboardingRepository(), repo, splashDelayMs = 0L)
        advanceUntilIdle()
        assertEquals(SplashDestination.LOGIN, loggedOutSplash.uiState.value.destination)

        // Demo Seller Login -> Splash restores SELLER_DASHBOARD
        authVm.consumeAuthenticationSuccess()
        authVm.fillDemoCredentials(UserRole.SELLER)
        authVm.submitLogin()
        advanceUntilIdle()
        assertEquals(UserRole.SELLER, authVm.uiState.value.authenticatedUser?.role)

        val sellerSplash = SplashViewModel(CompletedOnboardingRepository(), repo, splashDelayMs = 0L)
        advanceUntilIdle()
        assertEquals(SplashDestination.SELLER_DASHBOARD, sellerSplash.uiState.value.destination)
    }
}
