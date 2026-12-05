package com.villagenova.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole

/**
 * Centralized navigation controller wrapper keeping route transitions out of individual screens.
 */
@Stable
class VillageNovaNavigator(
    private val navController: NavHostController
) {
    fun navigateToOnboardingFromSplash() {
        navController.navigate(VillageNovaRoute.Onboarding.route) {
            popUpTo(VillageNovaRoute.Splash.route) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun navigateToLoginFromSplash() {
        navController.navigate(VillageNovaRoute.Login.route) {
            popUpTo(VillageNovaRoute.Splash.route) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun navigateToLoginFromOnboarding() {
        navController.navigate(VillageNovaRoute.Login.route) {
            popUpTo(VillageNovaRoute.Onboarding.route) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun navigateToRoleSelection() {
        navController.navigate(VillageNovaRoute.RoleSelection.route) {
            launchSingleTop = true
        }
    }

    fun navigateToLogin(clearAuthBackStack: Boolean = false) {
        navController.navigate(VillageNovaRoute.Login.route) {
            if (clearAuthBackStack) {
                popUpTo(0) { inclusive = true }
            }
            launchSingleTop = true
        }
    }

    fun navigateToRegister(role: UserRole) {
        navController.navigate(VillageNovaRoute.Register.createRoute(role)) {
            launchSingleTop = true
        }
    }

    fun navigateToForgotPassword() {
        navController.navigate(VillageNovaRoute.ForgotPassword.route) {
            launchSingleTop = true
        }
    }

    fun navigateForAuthenticatedUser(user: UserProfile) {
        when (user.role) {
            UserRole.CUSTOMER -> navigateToCustomerHomeClearingAuth()
            UserRole.SELLER -> navigateToSellerDashboardClearingAuth()
            UserRole.ADMIN -> navigateToAdminDashboardClearingAuth()
        }
    }

    fun navigateToAdminDashboardClearingAuth() {
        navController.navigate(VillageNovaRoute.AdminDashboard.route) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun navigateToCustomerHomeClearingAuth() {
        navController.navigate(VillageNovaRoute.Home.route) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun navigateToSellerDashboardClearingAuth() {
        navController.navigate(VillageNovaRoute.SellerDashboard.route) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun navigateToTopLevel(destination: TopLevelDestination) {
        navController.navigate(destination.route.route) {
            popUpTo(VillageNovaRoute.Home.route) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateToProfile() {
        navController.navigate(VillageNovaRoute.Profile.route) {
            launchSingleTop = true
        }
    }

    fun navigateToAdminRiskDashboard() {
        navController.navigate(VillageNovaRoute.AdminRiskDashboard.route) {
            launchSingleTop = true
        }
    }

    fun navigateToAdminDashboard() {
        navController.navigate(VillageNovaRoute.AdminDashboard.route) {
            launchSingleTop = true
        }
    }

    fun navigateToSearchWithQuery(query: String) {
        navController.navigate(VillageNovaRoute.Search.createRoute(query)) {
            popUpTo(VillageNovaRoute.Home.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateToSellerDashboard() {
        navController.navigate(VillageNovaRoute.SellerDashboard.route) {
            launchSingleTop = true
        }
    }

    fun navigateToAddProduct() {
        navController.navigate(VillageNovaRoute.AddProduct.route) {
            launchSingleTop = true
        }
    }

    fun navigateToEditProduct(productId: String) {
        navController.navigate(VillageNovaRoute.EditProduct.createRoute(productId)) {
            launchSingleTop = true
        }
    }

    fun navigateToSellerProductDetails(productId: String) {
        navController.navigate(VillageNovaRoute.SellerProductDetails.createRoute(productId)) {
            launchSingleTop = true
        }
    }

    fun navigateToSellerInventory() {
        navController.navigate(VillageNovaRoute.SellerInventory.route) {
            launchSingleTop = true
        }
    }

    fun navigateToSellerOrders() {
        navController.navigate(VillageNovaRoute.SellerOrders.route) {
            launchSingleTop = true
        }
    }

    fun navigateToProductDetails(productId: String) {
        navController.navigate(VillageNovaRoute.ProductDetails.createRoute(productId)) {
            launchSingleTop = true
        }
    }

    fun navigateToCheckout() {
        navController.navigate(VillageNovaRoute.Checkout.route) {
            launchSingleTop = true
        }
    }

    fun navigateToOrderHistory(popCheckout: Boolean = false) {
        navController.navigate(VillageNovaRoute.OrderHistory.route) {
            if (popCheckout) {
                popUpTo(VillageNovaRoute.Cart.route) { inclusive = false }
            }
            launchSingleTop = true
        }
    }

    fun navigateToPaymentDemo(orderIds: List<String>) {
        navController.navigate(VillageNovaRoute.PaymentDemo.createRoute(orderIds)) {
            popUpTo(VillageNovaRoute.Cart.route) { inclusive = false }
            launchSingleTop = true
        }
    }

    fun navigateToPaymentHistory() {
        navController.navigate(VillageNovaRoute.PaymentHistory.route) {
            launchSingleTop = true
        }
    }

    fun navigateToOrderDetails(orderId: String, popCheckout: Boolean = false) {
        navController.navigate(VillageNovaRoute.OrderDetails.createRoute(orderId)) {
            if (popCheckout) {
                popUpTo(VillageNovaRoute.Cart.route) { inclusive = false }
            }
            launchSingleTop = true
        }
    }

    fun navigateToNotifications() {
        navController.navigate(VillageNovaRoute.Notifications.route) {
            launchSingleTop = true
        }
    }

    fun navigateToAiAssistant() {
        navController.navigate(VillageNovaRoute.AiAssistant.route) {
            launchSingleTop = true
        }
    }

    fun navigateToBarterProductDetails(productId: String) {
        navController.navigate(VillageNovaRoute.BarterProductDetails.createRoute(productId)) {
            launchSingleTop = true
        }
    }

    fun navigateToCreateBarterRequest(productId: String) {
        navController.navigate(VillageNovaRoute.CreateBarterRequest.createRoute(productId)) {
            launchSingleTop = true
        }
    }

    fun navigateToMyBarterRequests() {
        navController.navigate(VillageNovaRoute.MyBarterRequests.route) {
            launchSingleTop = true
        }
    }

    fun navigateToBarterRequestDetails(requestId: String, popCreate: Boolean = false) {
        navController.navigate(VillageNovaRoute.BarterRequestDetails.createRoute(requestId)) {
            if (popCreate) {
                popUpTo(VillageNovaRoute.Barter.route) { inclusive = false }
            }
            launchSingleTop = true
        }
    }

    fun navigateBack() {
        navController.popBackStack()
    }
}

@Composable
fun rememberVillageNovaNavigator(
    navController: NavHostController
): VillageNovaNavigator = remember(navController) {
    VillageNovaNavigator(navController)
}
