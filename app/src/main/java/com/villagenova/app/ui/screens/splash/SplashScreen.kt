package com.villagenova.app.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.VillageNovaLogo
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Constants
import com.villagenova.app.viewmodel.SplashDestination
import com.villagenova.app.viewmodel.SplashViewModel
import kotlin.math.roundToInt

/**
 * Branded Splash screen displaying the custom VillageNova emblem, name, tagline,
 * and loading indicator while resolving onboarding state for initial routing.
 */
@Composable
fun SplashScreen(
    viewModel: SplashViewModel,
    onNavigateToOnboarding: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToCustomerHome: () -> Unit = onNavigateToLogin,
    onNavigateToSellerDashboard: () -> Unit = onNavigateToLogin,
    onNavigateToAdminDashboard: () -> Unit = onNavigateToLogin,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val logoScale = remember { Animatable(0.78f) }
    val contentAlpha = remember { Animatable(0f) }
    val textSlideY = remember { Animatable(24f) }

    LaunchedEffect(Unit) {
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(Unit) {
        textSlideY.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(uiState.destination, uiState.hasNavigated) {
        val destination = uiState.destination
        if (destination != null && !uiState.hasNavigated) {
            viewModel.onNavigated()
            when (destination) {
                SplashDestination.ONBOARDING -> onNavigateToOnboarding()
                SplashDestination.LOGIN -> onNavigateToLogin()
                SplashDestination.CUSTOMER_HOME -> onNavigateToCustomerHome()
                SplashDestination.SELLER_DASHBOARD -> onNavigateToSellerDashboard()
                SplashDestination.ADMIN_DASHBOARD -> onNavigateToAdminDashboard()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        VillageNovaTheme.colors.softSurface,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(VillageNovaTheme.dimens.spaceXLarge)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .alpha(contentAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier
                    .size(144.dp)
                    .scale(logoScale.value),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    VillageNovaLogo(size = 112.dp)
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset { IntOffset(0, textSlideY.value.roundToInt()) }
            ) {
                Text(
                    text = Constants.APP_NAME,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = VillageNovaTheme.colors.textPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = Constants.APP_TAGLINE,
                    style = MaterialTheme.typography.bodyLarge,
                    color = VillageNovaTheme.colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        LoadingIndicator(
            message = "Preparing your village marketplace...",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .alpha(contentAlpha.value)
        )
    }
}
