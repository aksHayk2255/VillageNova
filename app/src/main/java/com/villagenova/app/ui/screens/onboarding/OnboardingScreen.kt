package com.villagenova.app.ui.screens.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.OnboardingPage
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.VillageNovaLogo
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Constants
import com.villagenova.app.viewmodel.OnboardingViewModel
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch

/**
 * Three-page horizontally swipeable onboarding experience with persistent completion tracking.
 */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pages = uiState.pages
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val coroutineScope = rememberCoroutineScope()
    val isLastPage = pages.isNotEmpty() && pagerState.currentPage == pages.lastIndex

    LaunchedEffect(uiState.navigateToLogin, uiState.hasNavigated) {
        if (uiState.navigateToLogin && !uiState.hasNavigated) {
            viewModel.onNavigated()
            onNavigateToLogin()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(
                horizontal = VillageNovaTheme.dimens.spaceXLarge,
                vertical = VillageNovaTheme.dimens.spaceLarge
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = VillageNovaTheme.dimens.maxReadableWidth),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VillageNovaLogo(size = 34.dp)
                Text(
                    text = Constants.APP_NAME,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            TextButton(
                onClick = viewModel::completeOnboarding,
                enabled = !uiState.isSaving
            ) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge,
                    color = VillageNovaTheme.colors.textSecondary
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = VillageNovaTheme.dimens.maxReadableWidth)
        ) { pageIndex ->
            val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                .absoluteValue
                .coerceIn(0f, 1f)

            OnboardingSlide(
                page = pages[pageIndex],
                pageOffset = pageOffset
            )
        }

        OnboardingPageIndicators(
            pageCount = pages.size,
            currentPage = pagerState.currentPage
        )

        Spacer(modifier = Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = VillageNovaTheme.dimens.maxReadableWidth)
        ) {
            PrimaryButton(
                text = if (isLastPage) "Get Started" else "Next",
                isLoading = uiState.isSaving,
                leadingIcon = if (isLastPage) null else Icons.AutoMirrored.Rounded.ArrowForward,
                onClick = {
                    if (isLastPage) {
                        viewModel.completeOnboarding()
                    } else {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(
                                page = pagerState.currentPage + 1,
                                animationSpec = tween(durationMillis = 360)
                            )
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun OnboardingSlide(
    page: OnboardingPage,
    pageOffset: Float
) {
    val scale = 1f - (pageOffset * 0.08f)
    val alpha = 1f - (pageOffset * 0.35f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                OnboardingIllustration(
                    type = page.illustrationType,
                    contentDescriptionText = page.title
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Surface(
            shape = MaterialTheme.shapes.small,
            color = VillageNovaTheme.colors.accentContainer
        ) {
            Text(
                text = page.highlightTag,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = VillageNovaTheme.colors.onAccentContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineMedium,
            color = VillageNovaTheme.colors.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = page.description,
            style = MaterialTheme.typography.bodyLarge,
            color = VillageNovaTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

@Composable
private fun OnboardingPageIndicators(
    pageCount: Int,
    currentPage: Int
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { index ->
            val isActive = currentPage == index
            val dotWidth by animateDpAsState(
                targetValue = if (isActive) 28.dp else 8.dp,
                animationSpec = tween(durationMillis = 260),
                label = "indicatorWidth"
            )
            val dotColor by animateColorAsState(
                targetValue = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    VillageNovaTheme.colors.cardBorder
                },
                animationSpec = tween(durationMillis = 260),
                label = "indicatorColor"
            )

            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(dotWidth)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}
