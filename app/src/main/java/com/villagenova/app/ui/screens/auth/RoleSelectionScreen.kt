package com.villagenova.app.ui.screens.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.VillageNovaLogo
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme

/**
 * Role selection welcome screen allowing new users to join VillageNova as a Customer or Seller.
 */
@Composable
fun RoleSelectionScreen(
    onContinueWithRole: (UserRole) -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedRole by rememberSaveable { mutableStateOf<UserRole?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
                if (onNavigateBack != null) {
                    CustomTopBar(
                        title = "Choose Your Role",
                        onNavigateBack = onNavigateBack
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(VillageNovaTheme.dimens.spaceXLarge),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier.widthIn(max = VillageNovaTheme.dimens.maxReadableWidth),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        VillageNovaLogo(size = 54.dp)
                        Column {
                            Text(
                                text = "Welcome to VillageNova",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = VillageNovaTheme.colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "How would you like to join our community?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    RoleOptionCard(
                        title = "Customer",
                        description = "Discover fresh products and unique goods directly from local producers.",
                        icon = Icons.Rounded.ShoppingBag,
                        badgeLabel = "Shop & Barter",
                        isSelected = selectedRole == UserRole.CUSTOMER,
                        onClick = { selectedRole = UserRole.CUSTOMER }
                    )

                    RoleOptionCard(
                        title = "Seller",
                        description = "Bring your products online and connect with customers across regions.",
                        icon = Icons.Rounded.Storefront,
                        badgeLabel = "Grow Your Store",
                        isSelected = selectedRole == UserRole.SELLER,
                        onClick = { selectedRole = UserRole.SELLER }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    PrimaryButton(
                        text = "Continue",
                        enabled = selectedRole != null,
                        containerColor = ForestGreen,
                        contentColor = PureWhite,
                        onClick = {
                            selectedRole?.let(onContinueWithRole)
                        }
                    )

                    if (selectedRole == null) {
                        Text(
                            text = "Select Customer or Seller above to continue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VillageNovaTheme.colors.textSecondary,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Already registered?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VillageNovaTheme.colors.textSecondary
                        )
                        TextButton(onClick = onNavigateToLogin) {
                            Text(
                                text = "Sign In",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
}

@Composable
private fun RoleOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    badgeLabel: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) VillageNovaTheme.colors.softSurface else MaterialTheme.colorScheme.surface,
        animationSpec = tween(220),
        label = "roleCardContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else VillageNovaTheme.colors.cardBorder,
        animationSpec = tween(220),
        label = "roleCardBorder"
    )

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.75.dp else 1.dp, borderColor),
        shadowElevation = if (isSelected) 3.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = if (isSelected) ForestGreen else VillageNovaTheme.colors.softSurface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (isSelected) PureWhite else ForestGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = VillageNovaTheme.colors.textPrimary
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = if (isSelected) {
                            VillageNovaTheme.colors.accentContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) {
                                VillageNovaTheme.colors.onAccentContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VillageNovaTheme.colors.textSecondary
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "$title selected",
                    tint = ForestGreen,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
