package com.villagenova.app.ui.screens.profile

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.SecondaryButton
import com.villagenova.app.ui.components.SectionHeader
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.viewmodel.ProfileViewModel
import com.villagenova.app.utils.AppLanguage
import com.villagenova.app.utils.LocalAppStrings

/**
 * Foundational Profile screen displaying community member identity and Seller Hub access.
 */
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenOrderHistory: () -> Unit = {},
    onOpenBarterRequests: () -> Unit = {},
    onOpenSellerDashboard: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onOpenAdminRiskDashboard: (() -> Unit)? = null,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val voiceInputEnabled by viewModel.voiceInputEnabled.collectAsStateWithLifecycle()
    val ttsEnabled by viewModel.ttsEnabled.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CustomTopBar(
                title = "Community Profile",
                subtitle = "Account & village identity",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        val currentUser = user
        if (currentUser == null) {
            EmptyState(
                title = "Sign in to manage your profile",
                description = "Access your saved village address, barter history, and seller tools.",
                icon = Icons.Rounded.Person,
                actionLabel = "Sign In",
                onActionClick = onNavigateToLogin,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(VillageNovaTheme.dimens.screenHorizontalPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                if (currentUser.role == UserRole.ADMIN && onOpenAdminRiskDashboard != null) {
                    PrimaryButton(
                        text = "Admin Risk Review",
                        onClick = onOpenAdminRiskDashboard,
                        leadingIcon = Icons.Rounded.VerifiedUser
                    )
                }

                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(VillageNovaTheme.dimens.spaceLarge),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(64.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = currentUser.fullName,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = currentUser.fullName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = VillageNovaTheme.colors.accentContainer
                                ) {
                                    Text(
                                        text = currentUser.role.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VillageNovaTheme.colors.onAccentContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = currentUser.primaryContact,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${currentUser.village}, ${currentUser.district}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                            }
                        }
                    }
                }

                if (currentUser.role == UserRole.CUSTOMER) {
                    SectionHeader(
                        title = "Purchases & Tracking",
                        subtitle = "View order timeline and delivery updates"
                    )
                    PrimaryButton(
                        text = "My Order History",
                        onClick = onOpenOrderHistory,
                        leadingIcon = Icons.AutoMirrored.Rounded.ReceiptLong
                    )
                    SecondaryButton(
                        text = "My Barter Requests",
                        onClick = onOpenBarterRequests,
                        leadingIcon = Icons.Rounded.SwapHoriz
                    )
                }

                if (currentUser.role == UserRole.SELLER || currentUser.role == UserRole.ADMIN) {
                    SectionHeader(
                        title = "Producer & Seller Tools",
                        subtitle = "Manage village storefront listings"
                    )

                    ElevatedCard(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = VillageNovaTheme.colors.softSurface
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(VillageNovaTheme.dimens.spaceLarge),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "VillageNova Seller Hub",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                            }
                            Text(
                                text = "Track orders, update harvest inventory, and review community barter requests.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                            PrimaryButton(
                                text = "Open Seller Dashboard",
                                onClick = onOpenSellerDashboard,
                                leadingIcon = Icons.Rounded.Storefront
                            )
                            SecondaryButton(
                                text = "Barter Requests",
                                onClick = onOpenBarterRequests,
                                leadingIcon = Icons.Rounded.SwapHoriz
                            )
                        }
                    }
                }

                SectionHeader(
                    title = strings.languageSettingsTitle,
                    subtitle = strings.languageSettingsSubtitle
                )
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = VillageNovaTheme.colors.softSurface
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(VillageNovaTheme.dimens.spaceLarge),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = strings.preferredLanguageLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = VillageNovaTheme.colors.textPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AppLanguage.entries) { option ->
                                FilterChip(
                                    selected = language == option,
                                    onClick = { viewModel.setLanguage(option) },
                                    label = { Text("${option.nativeName} · ${option.englishName}") }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.voiceInputSettingLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                                Text(
                                    text = strings.voiceInputSettingDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                            }
                            Switch(
                                checked = voiceInputEnabled,
                                onCheckedChange = viewModel::setVoiceInputEnabled
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.ttsSettingLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                                Text(
                                    text = strings.ttsSettingDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                            }
                            Switch(
                                checked = ttsEnabled,
                                onCheckedChange = viewModel::setTtsEnabled
                            )
                        }
                    }
                }

                SecondaryButton(
                    text = "Sign Out",
                    onClick = {
                        viewModel.signOut(onSignedOut = onNavigateToLogin)
                    }
                )
            }
        }
    }
}
