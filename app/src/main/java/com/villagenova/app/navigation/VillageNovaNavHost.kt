package com.villagenova.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.repository.AppContainer
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.screens.auth.ForgotPasswordScreen
import com.villagenova.app.ui.screens.auth.LoginScreen
import com.villagenova.app.ui.screens.auth.RegisterScreen
import com.villagenova.app.ui.screens.auth.RoleSelectionScreen
import com.villagenova.app.ui.screens.barter.BarterProductDetailsScreen
import com.villagenova.app.ui.screens.barter.BarterRequestDetailsScreen
import com.villagenova.app.ui.screens.barter.BarterScreen
import com.villagenova.app.ui.screens.barter.CreateBarterRequestScreen
import com.villagenova.app.ui.screens.barter.MyBarterRequestsScreen
import com.villagenova.app.ui.screens.cart.CartScreen
import com.villagenova.app.ui.screens.cart.CheckoutScreen
import com.villagenova.app.ui.screens.cart.DemoPaymentScreen
import com.villagenova.app.ui.screens.cart.OrderDetailsScreen
import com.villagenova.app.ui.screens.cart.OrderHistoryScreen
import com.villagenova.app.ui.screens.cart.PaymentHistoryScreen
import com.villagenova.app.ui.screens.home.AiAssistantScreen
import com.villagenova.app.ui.screens.home.HomeScreen
import com.villagenova.app.ui.screens.home.NotificationsScreen
import com.villagenova.app.ui.screens.home.ProductDetailsScreen
import com.villagenova.app.ui.screens.admin.AdminDashboardScreen
import com.villagenova.app.ui.screens.admin.AdminRiskDashboardScreen
import com.villagenova.app.ui.screens.onboarding.OnboardingScreen
import com.villagenova.app.ui.screens.profile.ProfileScreen
import com.villagenova.app.ui.screens.search.SearchScreen
import com.villagenova.app.ui.screens.seller.SellerDashboardScreen
import com.villagenova.app.ui.screens.seller.SellerInventoryScreen
import com.villagenova.app.ui.screens.seller.SellerOrdersScreen
import com.villagenova.app.ui.screens.seller.SellerProductDetailsScreen
import com.villagenova.app.ui.screens.seller.SellerProductFormScreen
import com.villagenova.app.ui.screens.splash.SplashScreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.LocalAppStrings
import com.villagenova.app.viewmodel.AppViewModelFactory
import com.villagenova.app.viewmodel.AdminDashboardViewModel
import com.villagenova.app.viewmodel.AiAssistantViewModel
import com.villagenova.app.viewmodel.AuthViewModel
import com.villagenova.app.viewmodel.BarterHubViewModel
import com.villagenova.app.viewmodel.BarterProductDetailsViewModel
import com.villagenova.app.viewmodel.BarterRequestDetailsViewModel
import com.villagenova.app.viewmodel.CartViewModel
import com.villagenova.app.viewmodel.CheckoutViewModel
import com.villagenova.app.viewmodel.DemoPaymentViewModel
import com.villagenova.app.viewmodel.CreateBarterRequestViewModel
import com.villagenova.app.viewmodel.HomeViewModel
import com.villagenova.app.viewmodel.MyBarterRequestsViewModel
import com.villagenova.app.viewmodel.NotificationsViewModel
import com.villagenova.app.viewmodel.OnboardingViewModel
import com.villagenova.app.viewmodel.OrderDetailsViewModel
import com.villagenova.app.viewmodel.OrderHistoryViewModel
import com.villagenova.app.viewmodel.PaymentHistoryViewModel
import com.villagenova.app.viewmodel.ProductDetailsViewModel
import com.villagenova.app.viewmodel.ProfileViewModel
import com.villagenova.app.viewmodel.SearchViewModel
import com.villagenova.app.viewmodel.SellerInventoryViewModel
import com.villagenova.app.viewmodel.SellerOrdersViewModel
import com.villagenova.app.viewmodel.SellerProductDetailsViewModel
import com.villagenova.app.viewmodel.SellerProductFormViewModel
import com.villagenova.app.viewmodel.SellerViewModel
import com.villagenova.app.viewmodel.RiskReviewViewModel
import com.villagenova.app.viewmodel.SplashViewModel
import kotlinx.coroutines.launch

/**
 * Root navigation host, protected-route guard, and persistent bottom bar shell for VillageNova.
 */
@Composable
fun VillageNovaApp(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val navigator = rememberVillageNovaNavigator(navController)
    val viewModelFactory = remember(appContainer) { AppViewModelFactory(appContainer) }
    val coroutineScope = rememberCoroutineScope()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val currentUser by appContainer.authRepository.currentUser.collectAsStateWithLifecycle()
    val isProtectedRoute = currentRoute in VillageNovaRoute.protectedRoutes
    val showBottomBar = currentRoute in TopLevelDestination.topLevelRoutes &&
        currentUser != null &&
        currentUser?.role != UserRole.SELLER &&
        currentUser?.role != UserRole.ADMIN

    LaunchedEffect(isProtectedRoute, currentUser) {
        if (isProtectedRoute && currentUser == null) {
            navigator.navigateToLogin(clearAuthBackStack = true)
        }
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                val cartItems by appContainer.cartRepository.cartItems.collectAsStateWithLifecycle()
                val cartCount = cartItems.sumOf { it.quantity }
                VillageNovaBottomBar(
                    currentRoute = currentRoute,
                    currentDestinationHierarchy = currentDestination,
                    cartBadgeCount = cartCount,
                    onSelectDestination = navigator::navigateToTopLevel
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = VillageNovaRoute.Splash.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(VillageNovaRoute.Splash.route) {
                val splashViewModel: SplashViewModel = viewModel(factory = viewModelFactory)
                SplashScreen(
                    viewModel = splashViewModel,
                    onNavigateToOnboarding = navigator::navigateToOnboardingFromSplash,
                    onNavigateToLogin = navigator::navigateToLoginFromSplash,
                    onNavigateToCustomerHome = navigator::navigateToCustomerHomeClearingAuth,
                    onNavigateToSellerDashboard = navigator::navigateToSellerDashboardClearingAuth,
                    onNavigateToAdminDashboard = navigator::navigateToAdminDashboardClearingAuth
                )
            }

            composable(VillageNovaRoute.Onboarding.route) {
                val onboardingViewModel: OnboardingViewModel = viewModel(factory = viewModelFactory)
                OnboardingScreen(
                    viewModel = onboardingViewModel,
                    onNavigateToLogin = navigator::navigateToLoginFromOnboarding
                )
            }

            composable(VillageNovaRoute.Login.route) {
                val authViewModel: AuthViewModel = viewModel(factory = viewModelFactory)
                LoginScreen(
                    viewModel = authViewModel,
                    onLoginSuccess = navigator::navigateForAuthenticatedUser,
                    onNavigateToRoleSelection = navigator::navigateToRoleSelection,
                    onNavigateToForgotPassword = navigator::navigateToForgotPassword,
                    onNavigateBack = if (navController.previousBackStackEntry != null) {
                        navigator::navigateBack
                    } else {
                        null
                    }
                )
            }

            composable(VillageNovaRoute.RoleSelection.route) {
                RoleSelectionScreen(
                    onContinueWithRole = navigator::navigateToRegister,
                    onNavigateToLogin = { navigator.navigateToLogin() },
                    onNavigateBack = navigator::navigateBack
                )
            }

            composable(
                route = VillageNovaRoute.Register.route,
                arguments = listOf(
                    navArgument(VillageNovaRoute.Register.ARG_ROLE) {
                        type = NavType.StringType
                        defaultValue = UserRole.CUSTOMER.name
                    }
                )
            ) { backStackEntry ->
                val rawRole = backStackEntry.arguments?.getString(VillageNovaRoute.Register.ARG_ROLE)
                val selectedRole = UserRole.fromRouteArg(rawRole)
                val authViewModel: AuthViewModel = viewModel(factory = viewModelFactory)
                RegisterScreen(
                    selectedRole = selectedRole,
                    viewModel = authViewModel,
                    onRegisterSuccess = navigator::navigateForAuthenticatedUser,
                    onNavigateToLogin = { navigator.navigateToLogin() },
                    onNavigateBack = navigator::navigateBack
                )
            }

            composable(VillageNovaRoute.ForgotPassword.route) {
                val authViewModel: AuthViewModel = viewModel(factory = viewModelFactory)
                ForgotPasswordScreen(
                    viewModel = authViewModel,
                    onBackToLogin = navigator::navigateBack
                )
            }

            composable(VillageNovaRoute.Home.route) {
                ProtectedContent(user = currentUser) { user ->
                    val homeViewModel: HomeViewModel = viewModel(factory = viewModelFactory)
                    HomeScreen(
                        viewModel = homeViewModel,
                        onOpenSearch = { navigator.navigateToTopLevel(TopLevelDestination.SEARCH) },
                        onOpenBarter = { navigator.navigateToTopLevel(TopLevelDestination.BARTER) },
                        onProductClick = navigator::navigateToProductDetails,
                        onOpenSellerDashboard = navigator::navigateToSellerDashboard,
                        onOpenNotifications = navigator::navigateToNotifications,
                        onOpenAiAssistant = navigator::navigateToAiAssistant,
                        onVoiceSearch = navigator::navigateToSearchWithQuery,
                        showSellerShortcut = user.role == UserRole.SELLER || user.role == UserRole.ADMIN
                    )
                }
            }

            composable(
                route = VillageNovaRoute.Search.queryRoute,
                arguments = listOf(
                    navArgument(VillageNovaRoute.Search.ARG_QUERY) {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) { backStackEntry ->
                ProtectedContent(user = currentUser) {
                    val searchViewModel: SearchViewModel = viewModel(factory = viewModelFactory)
                    val initialQuery = backStackEntry.arguments
                        ?.getString(VillageNovaRoute.Search.ARG_QUERY)
                        .orEmpty()
                    LaunchedEffect(initialQuery) {
                        if (initialQuery.isNotBlank()) searchViewModel.onQueryChange(initialQuery)
                    }
                    SearchScreen(
                        viewModel = searchViewModel,
                        onProductClick = navigator::navigateToProductDetails
                    )
                }
            }

            composable(
                route = VillageNovaRoute.ProductDetails.route,
                arguments = listOf(
                    navArgument(VillageNovaRoute.ProductDetails.ARG_PRODUCT_ID) {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val productId = backStackEntry.arguments
                    ?.getString(VillageNovaRoute.ProductDetails.ARG_PRODUCT_ID)
                    .orEmpty()
                ProtectedContent(user = currentUser) {
                    val detailsViewModel: ProductDetailsViewModel = viewModel(factory = viewModelFactory)
                    ProductDetailsScreen(
                        productId = productId,
                        viewModel = detailsViewModel,
                        onNavigateBack = navigator::navigateBack,
                        onNavigateToCart = { navigator.navigateToTopLevel(TopLevelDestination.CART) },
                        onRequestBarter = { navigator.navigateToCreateBarterRequest(productId) }
                    )
                }
            }

            composable(VillageNovaRoute.Barter.route) {
                ProtectedContent(user = currentUser) {
                    val barterHubViewModel: BarterHubViewModel = viewModel(factory = viewModelFactory)
                    BarterScreen(
                        viewModel = barterHubViewModel,
                        onOpenBarterProductDetails = navigator::navigateToBarterProductDetails,
                        onRequestExchange = navigator::navigateToCreateBarterRequest,
                        onOpenMyRequests = navigator::navigateToMyBarterRequests
                    )
                }
            }

            composable(
                route = VillageNovaRoute.BarterProductDetails.route,
                arguments = listOf(
                    navArgument(VillageNovaRoute.BarterProductDetails.ARG_PRODUCT_ID) {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val productId = backStackEntry.arguments
                    ?.getString(VillageNovaRoute.BarterProductDetails.ARG_PRODUCT_ID)
                    .orEmpty()
                ProtectedContent(user = currentUser) {
                    val vm: BarterProductDetailsViewModel = viewModel(factory = viewModelFactory)
                    BarterProductDetailsScreen(
                        productId = productId,
                        viewModel = vm,
                        onRequestExchange = navigator::navigateToCreateBarterRequest,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(
                route = VillageNovaRoute.CreateBarterRequest.route,
                arguments = listOf(
                    navArgument(VillageNovaRoute.CreateBarterRequest.ARG_PRODUCT_ID) {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val productId = backStackEntry.arguments
                    ?.getString(VillageNovaRoute.CreateBarterRequest.ARG_PRODUCT_ID)
                    .orEmpty()
                ProtectedContent(user = currentUser) {
                    val vm: CreateBarterRequestViewModel = viewModel(factory = viewModelFactory)
                    CreateBarterRequestScreen(
                        requestedProductId = productId,
                        viewModel = vm,
                        onRequestCreated = { reqId ->
                            navigator.navigateToBarterRequestDetails(reqId, popCreate = true)
                        },
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(VillageNovaRoute.MyBarterRequests.route) {
                ProtectedContent(user = currentUser) {
                    val vm: MyBarterRequestsViewModel = viewModel(factory = viewModelFactory)
                    MyBarterRequestsScreen(
                        viewModel = vm,
                        onOpenRequestDetails = { reqId ->
                            navigator.navigateToBarterRequestDetails(reqId)
                        },
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(
                route = VillageNovaRoute.BarterRequestDetails.route,
                arguments = listOf(
                    navArgument(VillageNovaRoute.BarterRequestDetails.ARG_REQUEST_ID) {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val requestId = backStackEntry.arguments
                    ?.getString(VillageNovaRoute.BarterRequestDetails.ARG_REQUEST_ID)
                    .orEmpty()
                ProtectedContent(user = currentUser) {
                    val vm: BarterRequestDetailsViewModel = viewModel(factory = viewModelFactory)
                    BarterRequestDetailsScreen(
                        requestId = requestId,
                        viewModel = vm,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(VillageNovaRoute.Cart.route) {
                ProtectedContent(user = currentUser) {
                    val cartViewModel: CartViewModel = viewModel(factory = viewModelFactory)
                    CartScreen(
                        viewModel = cartViewModel,
                        onContinueShopping = { navigator.navigateToTopLevel(TopLevelDestination.HOME) },
                        onProceedToCheckout = navigator::navigateToCheckout,
                        onOpenOrderHistory = { navigator.navigateToOrderHistory() }
                    )
                }
            }

            composable(VillageNovaRoute.Checkout.route) {
                ProtectedContent(user = currentUser) {
                    val checkoutViewModel: CheckoutViewModel = viewModel(factory = viewModelFactory)
                    CheckoutScreen(
                        viewModel = checkoutViewModel,
                        onNavigateBack = navigator::navigateBack,
                        onOrdersPlaced = { orders ->
                            if (orders.firstOrNull()?.paymentMethod == com.villagenova.app.data.model.PaymentMethod.ONLINE) {
                                navigator.navigateToPaymentDemo(orders.map { it.id })
                            } else if (orders.size == 1) {
                                navigator.navigateToOrderDetails(orders.first().id, popCheckout = true)
                            } else {
                                navigator.navigateToOrderHistory(popCheckout = true)
                            }
                        }
                    )
                }
            }

            composable(
                route = VillageNovaRoute.PaymentDemo.route,
                arguments = listOf(
                    navArgument(VillageNovaRoute.PaymentDemo.ARG_ORDER_IDS) {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val orderIds = backStackEntry.arguments
                    ?.getString(VillageNovaRoute.PaymentDemo.ARG_ORDER_IDS)
                    .orEmpty()
                    .split(',')
                    .filter(String::isNotBlank)
                ProtectedContent(user = currentUser) {
                    val paymentViewModel: DemoPaymentViewModel =
                        viewModel(factory = viewModelFactory)
                    DemoPaymentScreen(
                        orderIds = orderIds,
                        viewModel = paymentViewModel,
                        onNavigateBack = navigator::navigateBack,
                        onFinish = { navigator.navigateToOrderHistory(popCheckout = true) }
                    )
                }
            }

            composable(VillageNovaRoute.PaymentHistory.route) {
                ProtectedContent(user = currentUser) {
                    val paymentHistoryViewModel: PaymentHistoryViewModel =
                        viewModel(factory = viewModelFactory)
                    PaymentHistoryScreen(
                        viewModel = paymentHistoryViewModel,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(VillageNovaRoute.OrderHistory.route) {
                ProtectedContent(user = currentUser) {
                    val historyViewModel: OrderHistoryViewModel = viewModel(factory = viewModelFactory)
                    OrderHistoryScreen(
                        viewModel = historyViewModel,
                        onOrderClick = { orderId -> navigator.navigateToOrderDetails(orderId) },
                        onOpenPaymentHistory = navigator::navigateToPaymentHistory,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(
                route = VillageNovaRoute.OrderDetails.route,
                arguments = listOf(
                    navArgument(VillageNovaRoute.OrderDetails.ARG_ORDER_ID) {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val orderId = backStackEntry.arguments
                    ?.getString(VillageNovaRoute.OrderDetails.ARG_ORDER_ID)
                    .orEmpty()
                ProtectedContent(user = currentUser) {
                    val detailsViewModel: OrderDetailsViewModel = viewModel(factory = viewModelFactory)
                    OrderDetailsScreen(
                        orderId = orderId,
                        viewModel = detailsViewModel,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(VillageNovaRoute.Notifications.route) {
                ProtectedContent(user = currentUser) { user ->
                    val notificationsViewModel: NotificationsViewModel = viewModel(factory = viewModelFactory)
                    NotificationsScreen(
                        viewModel = notificationsViewModel,
                        onNotificationClick = { notification ->
                            if (notification.barterRequestId.isNotBlank()) {
                                navigator.navigateToBarterRequestDetails(notification.barterRequestId)
                            } else if (user.role == UserRole.SELLER) {
                                navigator.navigateToSellerOrders()
                            } else if (notification.orderId.isNotBlank()) {
                                navigator.navigateToOrderDetails(notification.orderId)
                            }
                        },
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(VillageNovaRoute.AiAssistant.route) {
                ProtectedContent(user = currentUser) {
                    val aiViewModel: AiAssistantViewModel = viewModel(factory = viewModelFactory)
                    AiAssistantScreen(
                        viewModel = aiViewModel,
                        onProductClick = navigator::navigateToProductDetails,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(VillageNovaRoute.AdminDashboard.route) {
                AdminProtectedContent(
                    user = currentUser,
                    onUnauthorized = { role ->
                        if (role == UserRole.SELLER) {
                            navigator.navigateToSellerDashboardClearingAuth()
                        } else {
                            navigator.navigateToCustomerHomeClearingAuth()
                        }
                    }
                ) {
                    val adminViewModel: AdminDashboardViewModel = viewModel(factory = viewModelFactory)
                    AdminDashboardScreen(
                        viewModel = adminViewModel,
                        onSignedOut = {
                            navigator.navigateToLogin(clearAuthBackStack = true)
                        }
                    )
                }
            }

            composable(VillageNovaRoute.AdminRiskDashboard.route) {
                AdminProtectedContent(
                    user = currentUser,
                    onUnauthorized = { role ->
                        if (role == UserRole.SELLER) {
                            navigator.navigateToSellerDashboardClearingAuth()
                        } else {
                            navigator.navigateToCustomerHomeClearingAuth()
                        }
                    }
                ) {
                    val riskReviewViewModel: RiskReviewViewModel =
                        viewModel(factory = viewModelFactory)
                    AdminRiskDashboardScreen(
                        viewModel = riskReviewViewModel,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(VillageNovaRoute.Profile.route) {
                ProtectedContent(user = currentUser) { user ->
                    val profileViewModel: ProfileViewModel = viewModel(factory = viewModelFactory)
                    ProfileScreen(
                        viewModel = profileViewModel,
                        onOpenOrderHistory = { navigator.navigateToOrderHistory() },
                        onOpenBarterRequests = navigator::navigateToMyBarterRequests,
                        onOpenSellerDashboard = navigator::navigateToSellerDashboard,
                        onNavigateToLogin = { navigator.navigateToLogin(clearAuthBackStack = true) },
                        onOpenAdminRiskDashboard = if (user.role == UserRole.ADMIN) {
                            navigator::navigateToAdminRiskDashboard
                        } else {
                            null
                        },
                        onNavigateBack = if (user.role == UserRole.SELLER &&
                            navController.previousBackStackEntry != null
                        ) {
                            navigator::navigateBack
                        } else {
                            null
                        }
                    )
                }
            }

            composable(VillageNovaRoute.SellerDashboard.route) {
                SellerProtectedContent(
                    user = currentUser,
                    onCustomerBlocked = navigator::navigateToCustomerHomeClearingAuth
                ) {
                    val sellerViewModel: SellerViewModel = viewModel(factory = viewModelFactory)
                    SellerDashboardScreen(
                        viewModel = sellerViewModel,
                        onAddListing = navigator::navigateToAddProduct,
                        onOpenProductDetails = navigator::navigateToSellerProductDetails,
                        onEditProduct = navigator::navigateToEditProduct,
                        onOpenInventory = navigator::navigateToSellerInventory,
                        onOpenOrders = navigator::navigateToSellerOrders,
                        onOpenBarterRequests = navigator::navigateToMyBarterRequests,
                        onOpenNotifications = navigator::navigateToNotifications,
                        onNavigateBack = if (navController.previousBackStackEntry != null) {
                            navigator::navigateBack
                        } else {
                            null
                        },
                        onOpenProfile = navigator::navigateToProfile,
                        onSignOut = {
                            coroutineScope.launch {
                                appContainer.authRepository.signOut()
                                navigator.navigateToLogin(clearAuthBackStack = true)
                            }
                        }
                    )
                }
            }

            composable(VillageNovaRoute.AddProduct.route) {
                SellerProtectedContent(
                    user = currentUser,
                    onCustomerBlocked = navigator::navigateToCustomerHomeClearingAuth
                ) {
                    val formViewModel: SellerProductFormViewModel = viewModel(factory = viewModelFactory)
                    SellerProductFormScreen(
                        productId = null,
                        viewModel = formViewModel,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(
                route = VillageNovaRoute.EditProduct.route,
                arguments = listOf(
                    navArgument(VillageNovaRoute.EditProduct.ARG_PRODUCT_ID) {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val productId = backStackEntry.arguments
                    ?.getString(VillageNovaRoute.EditProduct.ARG_PRODUCT_ID)
                SellerProtectedContent(
                    user = currentUser,
                    onCustomerBlocked = navigator::navigateToCustomerHomeClearingAuth
                ) {
                    val formViewModel: SellerProductFormViewModel = viewModel(factory = viewModelFactory)
                    SellerProductFormScreen(
                        productId = productId,
                        viewModel = formViewModel,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(
                route = VillageNovaRoute.SellerProductDetails.route,
                arguments = listOf(
                    navArgument(VillageNovaRoute.SellerProductDetails.ARG_PRODUCT_ID) {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val productId = backStackEntry.arguments
                    ?.getString(VillageNovaRoute.SellerProductDetails.ARG_PRODUCT_ID)
                    .orEmpty()
                SellerProtectedContent(
                    user = currentUser,
                    onCustomerBlocked = navigator::navigateToCustomerHomeClearingAuth
                ) {
                    val detailsViewModel: SellerProductDetailsViewModel = viewModel(factory = viewModelFactory)
                    SellerProductDetailsScreen(
                        productId = productId,
                        viewModel = detailsViewModel,
                        onNavigateBack = navigator::navigateBack,
                        onEditProduct = navigator::navigateToEditProduct
                    )
                }
            }

            composable(VillageNovaRoute.SellerInventory.route) {
                SellerProtectedContent(
                    user = currentUser,
                    onCustomerBlocked = navigator::navigateToCustomerHomeClearingAuth
                ) {
                    val inventoryViewModel: SellerInventoryViewModel = viewModel(factory = viewModelFactory)
                    SellerInventoryScreen(
                        viewModel = inventoryViewModel,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }

            composable(VillageNovaRoute.SellerOrders.route) {
                SellerProtectedContent(
                    user = currentUser,
                    onCustomerBlocked = navigator::navigateToCustomerHomeClearingAuth
                ) {
                    val ordersViewModel: SellerOrdersViewModel = viewModel(factory = viewModelFactory)
                    SellerOrdersScreen(
                        viewModel = ordersViewModel,
                        onNavigateBack = navigator::navigateBack
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminProtectedContent(
    user: UserProfile?,
    onUnauthorized: (UserRole) -> Unit,
    content: @Composable (UserProfile) -> Unit
) {
    ProtectedContent(user = user) { authenticatedUser ->
        if (authenticatedUser.role != UserRole.ADMIN) {
            LaunchedEffect(authenticatedUser.role) {
                onUnauthorized(authenticatedUser.role)
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingIndicator(message = "Checking administrator access...")
            }
        } else {
            content(authenticatedUser)
        }
    }
}

@Composable
private fun SellerProtectedContent(
    user: UserProfile?,
    onCustomerBlocked: () -> Unit,
    content: @Composable (UserProfile) -> Unit
) {
    ProtectedContent(user = user) { authenticatedUser ->
        if (authenticatedUser.role == UserRole.CUSTOMER) {
            LaunchedEffect(authenticatedUser.role) {
                onCustomerBlocked()
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingIndicator(message = "Redirecting to Customer Home...")
            }
        } else {
            content(authenticatedUser)
        }
    }
}

@Composable
private fun ProtectedContent(
    user: UserProfile?,
    content: @Composable (UserProfile) -> Unit
) {
    if (user == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator(message = "Checking session...")
        }
    } else {
        content(user)
    }
}

@Composable
private fun VillageNovaBottomBar(
    currentRoute: String?,
    currentDestinationHierarchy: androidx.navigation.NavDestination?,
    cartBadgeCount: Int,
    onSelectDestination: (TopLevelDestination) -> Unit
) {
    val strings = LocalAppStrings.current
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        TopLevelDestination.entries.forEach { destination ->
            val label = when (destination) {
                TopLevelDestination.HOME -> strings.navHome
                TopLevelDestination.SEARCH -> strings.navSearch
                TopLevelDestination.BARTER -> strings.navBarter
                TopLevelDestination.CART -> strings.navCart
                TopLevelDestination.PROFILE -> strings.navProfile
            }
            val selected = currentDestinationHierarchy?.hierarchy?.any {
                it.route == destination.route.route
            } == true || currentRoute == destination.route.route

            NavigationBarItem(
                selected = selected,
                onClick = { onSelectDestination(destination) },
                icon = {
                    if (destination == TopLevelDestination.CART && cartBadgeCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = VillageNovaTheme.colors.accent,
                                    contentColor = VillageNovaTheme.colors.onAccent
                                ) {
                                    Text(text = cartBadgeCount.toString())
                                }
                            }
                        ) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = label
                            )
                        }
                    } else {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = label
                        )
                    }
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = VillageNovaTheme.colors.textSecondary,
                    unselectedTextColor = VillageNovaTheme.colors.textSecondary
                )
            )
        }
    }
}
