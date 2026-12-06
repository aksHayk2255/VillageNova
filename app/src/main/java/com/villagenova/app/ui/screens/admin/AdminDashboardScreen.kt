package com.villagenova.app.ui.screens.admin

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.AdminSection
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.viewmodel.AdminDashboardViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: AdminDashboardViewModel,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(state.feedbackMessage) {
        val message = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    LaunchedEffect(state.exportedCsvPayload) {
        val (filename, csvContent) = state.exportedCsvPayload ?: return@LaunchedEffect
        viewModel.consumeExportedCsv()
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, filename)
            putExtra(Intent.EXTRA_TEXT, csvContent)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Export $filename"))
        }
    }

    val drawerContent: @Composable (Boolean) -> Unit = { closeOnSelect ->
        AdminSidebarContent(
            adminName = state.adminName,
            activeSection = state.activeSection,
            unreadNotifications = state.unreadNotificationsCount,
            onSelectSection = { section ->
                viewModel.selectSection(section)
                if (closeOnSelect) {
                    scope.launch { drawerState.close() }
                }
            },
            onSignOut = { viewModel.signOut(onSignedOut) }
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .width(250.dp)
                        .fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                ) {
                    drawerContent(false)
                }
                AdminScaffoldContent(
                    viewModel = viewModel,
                    state = state,
                    snackbarHostState = snackbarHostState,
                    showMenuButton = false,
                    onOpenMenu = {},
                    onSignOut = { viewModel.signOut(onSignedOut) }
                )
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surface,
                        drawerContentColor = VillageNovaTheme.colors.textPrimary
                    ) {
                        drawerContent(true)
                    }
                }
            ) {
                AdminScaffoldContent(
                    viewModel = viewModel,
                    state = state,
                    snackbarHostState = snackbarHostState,
                    showMenuButton = true,
                    onOpenMenu = { scope.launch { drawerState.open() } },
                    onSignOut = { viewModel.signOut(onSignedOut) }
                )
            }
        }
    }
}

@Composable
private fun AdminSidebarContent(
    adminName: String,
    activeSection: AdminSection,
    unreadNotifications: Int,
    onSelectSection: (AdminSection) -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "VillageNova Admin",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
        Text(
            text = "Signed in: $adminName",
            style = MaterialTheme.typography.bodySmall,
            color = VillageNovaTheme.colors.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = VillageNovaTheme.colors.cardBorder)
        Spacer(modifier = Modifier.height(4.dp))

        AdminSection.entries.forEach { section ->
            NavigationDrawerItem(
                selected = activeSection == section,
                onClick = { onSelectSection(section) },
                icon = {
                    if (section == AdminSection.NOTIFICATIONS && unreadNotifications > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = VillageNovaTheme.colors.accentContainer,
                                    contentColor = VillageNovaTheme.colors.onAccentContainer
                                ) {
                                    Text(unreadNotifications.toString())
                                }
                            }
                        ) {
                            Icon(section.icon(), contentDescription = section.label)
                        }
                    } else {
                        Icon(section.icon(), contentDescription = section.label)
                    }
                },
                label = { Text(section.label) },
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = ForestGreen,
                    selectedIconColor = PureWhite,
                    selectedTextColor = PureWhite,
                    unselectedContainerColor = MaterialTheme.colorScheme.surface,
                    unselectedIconColor = VillageNovaTheme.colors.textSecondary,
                    unselectedTextColor = VillageNovaTheme.colors.textPrimary
                )
            )
        }

        Spacer(modifier = Modifier.weight(1f))
        HorizontalDivider(color = VillageNovaTheme.colors.cardBorder)
        NavigationDrawerItem(
            selected = false,
            onClick = onSignOut,
            icon = {
                Icon(
                    Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = "Sign Out",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            label = { Text("Sign Out", color = MaterialTheme.colorScheme.error) },
            colors = NavigationDrawerItemDefaults.colors(
                unselectedContainerColor = VillageNovaTheme.colors.softSurface
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminScaffoldContent(
    viewModel: AdminDashboardViewModel,
    state: com.villagenova.app.viewmodel.AdminDashboardUiState,
    snackbarHostState: SnackbarHostState,
    showMenuButton: Boolean,
    onOpenMenu: () -> Unit,
    onSignOut: () -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = VillageNovaTheme.colors.textPrimary
                    ),
                    navigationIcon = {
                        if (showMenuButton) {
                            IconButton(onClick = onOpenMenu) {
                                Icon(
                                    Icons.Rounded.Menu,
                                    contentDescription = "Open menu",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = state.activeSection.label,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Kerala Marketplace Administration",
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.selectSection(AdminSection.NOTIFICATIONS) }) {
                            if (state.unreadNotificationsCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = VillageNovaTheme.colors.accentContainer,
                                            contentColor = VillageNovaTheme.colors.onAccentContainer
                                        ) {
                                            Text(state.unreadNotificationsCount.toString())
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.Notifications,
                                        contentDescription = "Notifications",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else {
                                Icon(
                                    Icons.Rounded.Notifications,
                                    contentDescription = "Notifications",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.selectSection(state.activeSection) }) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onSignOut) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Logout",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                )
                HorizontalDivider(color = VillageNovaTheme.colors.cardBorder)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.activeSection) {
                AdminSection.OVERVIEW -> AdminOverviewSection(state = state, viewModel = viewModel)
                AdminSection.USERS -> AdminUsersSection(state = state, viewModel = viewModel)
                AdminSection.PRODUCTS -> AdminProductsSection(state = state, viewModel = viewModel)
                AdminSection.ORDERS -> AdminOrdersSection(state = state, viewModel = viewModel)
                AdminSection.BARTER -> AdminBarterSection(state = state, viewModel = viewModel)
                AdminSection.RISKS -> AdminRisksSection(state = state, viewModel = viewModel)
                AdminSection.NOTIFICATIONS -> AdminNotificationsSection(state = state, viewModel = viewModel)
                AdminSection.ANALYTICS -> AdminAnalyticsSection(state = state, viewModel = viewModel)
            }
        }
    }
}

private fun AdminSection.icon(): ImageVector = when (this) {
    AdminSection.OVERVIEW -> Icons.Rounded.Dashboard
    AdminSection.USERS -> Icons.Rounded.People
    AdminSection.PRODUCTS -> Icons.Rounded.Inventory2
    AdminSection.ORDERS -> Icons.AutoMirrored.Rounded.ReceiptLong
    AdminSection.BARTER -> Icons.Rounded.SwapHoriz
    AdminSection.RISKS -> Icons.Rounded.Shield
    AdminSection.NOTIFICATIONS -> Icons.Rounded.Notifications
    AdminSection.ANALYTICS -> Icons.Rounded.Analytics
}
