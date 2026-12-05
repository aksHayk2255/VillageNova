package com.villagenova.app.data.repository

import android.content.Context
import com.villagenova.app.data.local.AuthPreferences
import com.villagenova.app.data.local.CustomerActivityPreferences
import com.villagenova.app.data.local.CustomerActivityTracker
import com.villagenova.app.data.local.KeystoreTokenStorage
import com.villagenova.app.data.local.LanguagePreferences
import com.villagenova.app.data.local.OnboardingPreferences
import com.villagenova.app.data.local.SellerPreferences
import com.villagenova.app.data.local.TokenStorage
import com.villagenova.app.data.local.VillageNovaDatabaseHelper
import com.villagenova.app.data.remote.RetrofitClient
import com.villagenova.app.data.remote.VillageNovaApiService

/**
 * Lightweight dependency container providing shared repositories across the application.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val languagePreferences: LanguagePreferences by lazy {
        LanguagePreferences(appContext)
    }

    private val onboardingPreferences: OnboardingPreferences by lazy {
        OnboardingPreferences(appContext)
    }

    private val authPreferences: AuthPreferences by lazy {
        AuthPreferences(appContext)
    }

    private val tokenStorage: TokenStorage by lazy {
        KeystoreTokenStorage(appContext)
    }

    private val sellerPreferences: SellerPreferences by lazy {
        SellerPreferences(appContext)
    }

    private val databaseHelper: VillageNovaDatabaseHelper by lazy {
        VillageNovaDatabaseHelper(appContext)
    }

    val apiService: VillageNovaApiService by lazy {
        RetrofitClient.createApiService(
            tokenStorage = tokenStorage,
            onUnauthorized = {
                (authRepository as? RemoteAuthRepository)?.handleSessionExpired()
            }
        )
    }

    val onboardingRepository: OnboardingRepository by lazy {
        LocalOnboardingRepository(onboardingPreferences)
    }

    val marketplaceRepository: MarketplaceRepository by lazy {
        RemoteMarketplaceRepository(apiService)
    }

    val authRepository: AuthRepository by lazy {
        RemoteAuthRepository(
            apiService = apiService,
            tokenStorage = tokenStorage,
            authPreferences = authPreferences,
            onSignOutCleanup = {
                customerActivityTracker.clear()
                (marketplaceRepository as? RemoteMarketplaceRepository)?.clearCache()
                (sellerRepository as? RemoteSellerRepository)?.clearCache()
            }
        )
    }

    val cartRepository: CartRepository by lazy {
        PersistentCartRepository(databaseHelper, authRepository)
    }

    val orderRepository: OrderRepository by lazy {
        RemoteOrderRepository(apiService)
    }

    val sellerRepository: SellerRepository by lazy {
        RemoteSellerRepository(apiService, databaseHelper, sellerPreferences)
    }

    val customerActivityTracker: CustomerActivityTracker by lazy {
        CustomerActivityPreferences(appContext)
    }

    val aiRepository: AiRepository by lazy {
        RemoteAiRepository(apiService)
    }

    val analyticsRepository: AnalyticsRepository by lazy {
        RemoteAnalyticsRepository(apiService)
    }

    val barterRepository: BarterRepository by lazy {
        RemoteBarterRepository(apiService)
    }

    val adminRepository: AdminRepository by lazy {
        RemoteAdminRepository(apiService)
    }
}
