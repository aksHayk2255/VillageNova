package com.villagenova.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.ui.graphics.vector.ImageVector
import com.villagenova.app.data.model.UserRole

/**
 * Centralized route definitions for all VillageNova screens.
 */
sealed interface VillageNovaRoute {
    val route: String

    data object Splash : VillageNovaRoute {
        override val route: String = "Splash"
    }

    data object Onboarding : VillageNovaRoute {
        override val route: String = "Onboarding"
    }

    data object RoleSelection : VillageNovaRoute {
        override val route: String = "RoleSelection"
    }

    data object Login : VillageNovaRoute {
        override val route: String = "Login"
    }

    data object Register : VillageNovaRoute {
        const val ARG_ROLE = "role"
        override val route: String = "Register/{$ARG_ROLE}"

        fun createRoute(role: UserRole): String {
            val safeRole = if (role == UserRole.SELLER) UserRole.SELLER else UserRole.CUSTOMER
            return "Register/${safeRole.name}"
        }
    }

    data object ForgotPassword : VillageNovaRoute {
        override val route: String = "ForgotPassword"
    }

    data object Home : VillageNovaRoute {
        override val route: String = "Home"
    }

    data object Search : VillageNovaRoute {
        const val ARG_QUERY = "query"
        override val route: String = "Search"
        val queryRoute: String = "Search?$ARG_QUERY={$ARG_QUERY}"
        fun createRoute(query: String): String =
            "Search?$ARG_QUERY=${java.net.URLEncoder.encode(query, Charsets.UTF_8.name())}"
    }

    data object Barter : VillageNovaRoute {
        override val route: String = "Barter"
    }

    data object Cart : VillageNovaRoute {
        override val route: String = "Cart"
    }

    data object Profile : VillageNovaRoute {
        override val route: String = "Profile"
    }

    data object SellerDashboard : VillageNovaRoute {
        override val route: String = "SellerDashboard"
    }

    data object AddProduct : VillageNovaRoute {
        override val route: String = "AddProduct"
    }

    data object EditProduct : VillageNovaRoute {
        const val ARG_PRODUCT_ID = "productId"
        override val route: String = "EditProduct/{$ARG_PRODUCT_ID}"

        fun createRoute(productId: String): String = "EditProduct/$productId"
    }

    data object SellerProductDetails : VillageNovaRoute {
        const val ARG_PRODUCT_ID = "productId"
        override val route: String = "SellerProductDetails/{$ARG_PRODUCT_ID}"

        fun createRoute(productId: String): String = "SellerProductDetails/$productId"
    }

    data object SellerInventory : VillageNovaRoute {
        override val route: String = "SellerInventory"
    }

    data object SellerOrders : VillageNovaRoute {
        override val route: String = "SellerOrders"
    }

    data object ProductDetails : VillageNovaRoute {
        const val ARG_PRODUCT_ID = "productId"
        override val route: String = "ProductDetails/{$ARG_PRODUCT_ID}"

        fun createRoute(productId: String): String = "ProductDetails/$productId"
    }

    data object Checkout : VillageNovaRoute {
        override val route: String = "Checkout"
    }

    data object OrderHistory : VillageNovaRoute {
        override val route: String = "OrderHistory"
    }

    data object PaymentDemo : VillageNovaRoute {
        const val ARG_ORDER_IDS = "orderIds"
        override val route: String = "PaymentDemo/{$ARG_ORDER_IDS}"
        fun createRoute(orderIds: List<String>): String =
            "PaymentDemo/${orderIds.joinToString(",")}"
    }

    data object PaymentHistory : VillageNovaRoute {
        override val route: String = "PaymentHistory"
    }

    data object OrderDetails : VillageNovaRoute {
        const val ARG_ORDER_ID = "orderId"
        override val route: String = "OrderDetails/{$ARG_ORDER_ID}"

        fun createRoute(orderId: String): String = "OrderDetails/$orderId"
    }

    data object Notifications : VillageNovaRoute {
        override val route: String = "Notifications"
    }

    data object AiAssistant : VillageNovaRoute {
        override val route: String = "AiAssistant"
    }

    data object AdminDashboard : VillageNovaRoute {
        override val route: String = "AdminDashboard"
    }

    data object AdminRiskDashboard : VillageNovaRoute {
        override val route: String = "AdminRiskDashboard"
    }

    data object BarterProductDetails : VillageNovaRoute {
        const val ARG_PRODUCT_ID = "productId"
        override val route: String = "BarterProductDetails/{$ARG_PRODUCT_ID}"
        fun createRoute(productId: String): String = "BarterProductDetails/$productId"
    }

    data object CreateBarterRequest : VillageNovaRoute {
        const val ARG_PRODUCT_ID = "productId"
        override val route: String = "CreateBarterRequest/{$ARG_PRODUCT_ID}"
        fun createRoute(productId: String): String = "CreateBarterRequest/$productId"
    }

    data object MyBarterRequests : VillageNovaRoute {
        override val route: String = "MyBarterRequests"
    }

    data object BarterRequestDetails : VillageNovaRoute {
        const val ARG_REQUEST_ID = "requestId"
        override val route: String = "BarterRequestDetails/{$ARG_REQUEST_ID}"
        fun createRoute(requestId: String): String = "BarterRequestDetails/$requestId"
    }

    companion object {
        val adminOnlyRoutes: Set<String> = setOf(
            AdminDashboard.route,
            AdminRiskDashboard.route
        )

        val sellerOnlyRoutes: Set<String> = setOf(
            SellerDashboard.route,
            AddProduct.route,
            EditProduct.route,
            SellerProductDetails.route,
            SellerInventory.route,
            SellerOrders.route
        )

        val protectedRoutes: Set<String> = setOf(
            Home.route,
            Search.route,
            Barter.route,
            Cart.route,
            Profile.route,
            ProductDetails.route,
            Checkout.route,
            OrderHistory.route,
            PaymentDemo.route,
            PaymentHistory.route,
            OrderDetails.route,
            Notifications.route,
            AiAssistant.route,
            BarterProductDetails.route,
            CreateBarterRequest.route,
            MyBarterRequests.route,
            BarterRequestDetails.route
        ) + sellerOnlyRoutes + adminOnlyRoutes
    }
}

/**
 * Top-level destinations displayed in the persistent bottom navigation bar.
 */
enum class TopLevelDestination(
    val route: VillageNovaRoute,
    val label: String,
    val icon: ImageVector
) {
    HOME(VillageNovaRoute.Home, "Home", Icons.Rounded.Home),
    SEARCH(VillageNovaRoute.Search, "Search", Icons.Rounded.Search),
    BARTER(VillageNovaRoute.Barter, "Barter", Icons.Rounded.SwapHoriz),
    CART(VillageNovaRoute.Cart, "Cart", Icons.Rounded.ShoppingCart),
    PROFILE(VillageNovaRoute.Profile, "Profile", Icons.Rounded.Person);

    companion object {
        val topLevelRoutes: Set<String> = entries.map { it.route.route }.toSet()
    }
}
