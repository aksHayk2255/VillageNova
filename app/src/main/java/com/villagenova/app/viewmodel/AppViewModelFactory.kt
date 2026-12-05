package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.villagenova.app.data.repository.AppContainer

/**
 * Factory creating VillageNova ViewModels with their required repository dependencies.
 */
class AppViewModelFactory(
    private val container: AppContainer
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(SplashViewModel::class.java) ->
                SplashViewModel(container.onboardingRepository, container.authRepository) as T

            modelClass.isAssignableFrom(OnboardingViewModel::class.java) ->
                OnboardingViewModel(container.onboardingRepository) as T

            modelClass.isAssignableFrom(AuthViewModel::class.java) ->
                AuthViewModel(container.authRepository) as T

            modelClass.isAssignableFrom(HomeViewModel::class.java) ->
                HomeViewModel(
                    container.marketplaceRepository,
                    container.cartRepository,
                    container.aiRepository,
                    container.customerActivityTracker,
                    container.authRepository
                ) as T

            modelClass.isAssignableFrom(SearchViewModel::class.java) ->
                SearchViewModel(
                    container.marketplaceRepository,
                    container.cartRepository,
                    container.customerActivityTracker
                ) as T

            modelClass.isAssignableFrom(ProductDetailsViewModel::class.java) ->
                ProductDetailsViewModel(
                    container.marketplaceRepository,
                    container.cartRepository,
                    container.customerActivityTracker,
                    container.aiRepository,
                    container.languagePreferences
                ) as T

            modelClass.isAssignableFrom(AiAssistantViewModel::class.java) ->
                AiAssistantViewModel(
                    container.aiRepository,
                    container.cartRepository,
                    container.languagePreferences
                ) as T

            modelClass.isAssignableFrom(BarterViewModel::class.java) ->
                BarterViewModel(container.marketplaceRepository) as T

            modelClass.isAssignableFrom(BarterHubViewModel::class.java) ->
                BarterHubViewModel(container.barterRepository, container.authRepository) as T

            modelClass.isAssignableFrom(BarterProductDetailsViewModel::class.java) ->
                BarterProductDetailsViewModel(container.marketplaceRepository) as T

            modelClass.isAssignableFrom(CreateBarterRequestViewModel::class.java) ->
                CreateBarterRequestViewModel(
                    container.marketplaceRepository,
                    container.barterRepository,
                    container.authRepository
                ) as T

            modelClass.isAssignableFrom(MyBarterRequestsViewModel::class.java) ->
                MyBarterRequestsViewModel(container.barterRepository) as T

            modelClass.isAssignableFrom(BarterRequestDetailsViewModel::class.java) ->
                BarterRequestDetailsViewModel(container.barterRepository, container.authRepository) as T

            modelClass.isAssignableFrom(CartViewModel::class.java) ->
                CartViewModel(container.cartRepository) as T

            modelClass.isAssignableFrom(ProfileViewModel::class.java) ->
                ProfileViewModel(container.authRepository, container.languagePreferences) as T

            modelClass.isAssignableFrom(RiskReviewViewModel::class.java) ->
                RiskReviewViewModel(container.analyticsRepository) as T

            modelClass.isAssignableFrom(AdminDashboardViewModel::class.java) ->
                AdminDashboardViewModel(container.adminRepository, container.authRepository) as T

            modelClass.isAssignableFrom(SellerViewModel::class.java) ->
                SellerViewModel(
                    container.sellerRepository,
                    container.authRepository,
                    container.analyticsRepository
                ) as T

            modelClass.isAssignableFrom(SellerProductFormViewModel::class.java) ->
                SellerProductFormViewModel(
                    container.sellerRepository,
                    container.authRepository,
                    container.aiRepository
                ) as T

            modelClass.isAssignableFrom(SellerProductDetailsViewModel::class.java) ->
                SellerProductDetailsViewModel(container.sellerRepository, container.authRepository) as T

            modelClass.isAssignableFrom(SellerInventoryViewModel::class.java) ->
                SellerInventoryViewModel(container.sellerRepository, container.authRepository) as T

            modelClass.isAssignableFrom(SellerOrdersViewModel::class.java) ->
                SellerOrdersViewModel(container.orderRepository) as T

            modelClass.isAssignableFrom(CheckoutViewModel::class.java) ->
                CheckoutViewModel(
                    container.cartRepository,
                    container.orderRepository,
                    container.authRepository
                ) as T

            modelClass.isAssignableFrom(DemoPaymentViewModel::class.java) ->
                DemoPaymentViewModel(container.orderRepository) as T

            modelClass.isAssignableFrom(PaymentHistoryViewModel::class.java) ->
                PaymentHistoryViewModel(container.orderRepository) as T

            modelClass.isAssignableFrom(OrderHistoryViewModel::class.java) ->
                OrderHistoryViewModel(container.orderRepository) as T

            modelClass.isAssignableFrom(OrderDetailsViewModel::class.java) ->
                OrderDetailsViewModel(container.orderRepository) as T

            modelClass.isAssignableFrom(NotificationsViewModel::class.java) ->
                NotificationsViewModel(container.orderRepository) as T

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
