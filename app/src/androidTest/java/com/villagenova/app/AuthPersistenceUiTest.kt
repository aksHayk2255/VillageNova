package com.villagenova.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.villagenova.app.data.local.AuthPreferences
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.remote.LocalDemoAuthService
import com.villagenova.app.data.repository.LocalAuthRepository
import com.villagenova.app.ui.screens.auth.RoleSelectionScreen
import com.villagenova.app.utils.Constants
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthPersistenceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var authPreferences: AuthPreferences
    private lateinit var authRepository: LocalAuthRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(Constants.AUTH_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        authPreferences = AuthPreferences(context)
        authRepository = LocalAuthRepository(
            LocalDemoAuthService(authPreferences),
            authPreferences
        )
    }

    @Test
    fun roleSelectionPresentsCustomerAndSellerAndReturnsSelectedRole() {
        var chosenRole: UserRole? = null

        composeRule.setContent {
            RoleSelectionScreen(
                onContinueWithRole = { chosenRole = it },
                onNavigateToLogin = {}
            )
        }

        composeRule.onNodeWithText("Welcome to VillageNova").assertIsDisplayed()
        composeRule.onNodeWithText("Customer").assertIsDisplayed()
        composeRule.onNodeWithText("Seller").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Continue").performClick()

        assertEquals(UserRole.SELLER, chosenRole)
    }

    @Test
    fun sessionAndRolePersistAcrossRestartsAndClearOnLogout() = runBlocking {
        val regResult = authRepository.register(
            fullName = "Sita Devi",
            identifier = "sita@villagenova.app",
            village = "Sundarpur",
            district = "Varanasi",
            password = "password123",
            role = UserRole.SELLER
        )
        assertTrue(regResult.isSuccess)

        val freshRepository = LocalAuthRepository(
            LocalDemoAuthService(AuthPreferences(context)),
            AuthPreferences(context)
        )
        val restored = freshRepository.restoreSession()
        assertNotNull(restored)
        assertEquals(UserRole.SELLER, restored?.role)

        freshRepository.signOut()
        assertNull(freshRepository.restoreSession())
    }

    private fun assertTrue(condition: Boolean) {
        org.junit.Assert.assertTrue(condition)
    }
}
