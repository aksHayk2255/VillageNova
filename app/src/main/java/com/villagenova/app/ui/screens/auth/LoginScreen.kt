package com.villagenova.app.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.BuildConfig
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.ui.components.CustomTextField
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.VillageNovaLogo
import com.villagenova.app.ui.theme.DarkForestBackground
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkForestSurfaceVariant
import com.villagenova.app.ui.theme.DarkOutline
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.MintGreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.viewmodel.AuthViewModel

/**
 * Login screen in VillageNova's dark-green aesthetic with Remember Me,
 * Forgot Password, field validation, and local demo account helpers.
 */
@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSuccess: (UserProfile) -> Unit,
    onNavigateToRoleSelection: () -> Unit,
    onNavigateToForgotPassword: () -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.authenticatedUser) {
        val user = uiState.authenticatedUser ?: return@LaunchedEffect
        viewModel.consumeAuthenticationSuccess()
        onLoginSuccess(user)
    }

    VillageNovaTheme(darkTheme = true) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = DarkForestBackground,
            topBar = {
                if (onNavigateBack != null) {
                    CustomTopBar(
                        title = "Welcome Back",
                        onNavigateBack = onNavigateBack
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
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
                        VillageNovaLogo(size = 56.dp)
                        Column {
                            Text(
                                text = "Welcome Back",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = DarkTextPrimary
                            )
                            Text(
                                text = "Your village marketplace awaits.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DarkTextSecondary
                            )
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = DarkForestSurface,
                        border = BorderStroke(1.dp, DarkOutline),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(VillageNovaTheme.dimens.spaceLarge),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CustomTextField(
                                value = uiState.identifier,
                                onValueChange = viewModel::onIdentifierChange,
                                label = "Mobile Number or Email",
                                placeholder = "+91 98765 43210 or name@example.com",
                                leadingIcon = Icons.Rounded.Person,
                                errorText = uiState.identifierError,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                )
                            )

                            CustomTextField(
                                value = uiState.password,
                                onValueChange = viewModel::onPasswordChange,
                                label = "Password",
                                placeholder = "Enter your password",
                                leadingIcon = Icons.Rounded.Lock,
                                errorText = uiState.passwordError,
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingContent = {
                                    PasswordVisibilityToggle(
                                        visible = passwordVisible,
                                        onToggle = { passwordVisible = !passwordVisible }
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = uiState.rememberMe,
                                        onCheckedChange = viewModel::onRememberMeChange,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = ForestGreen,
                                            checkmarkColor = DarkTextPrimary,
                                            uncheckedColor = DarkTextSecondary
                                        )
                                    )
                                    Text(
                                        text = "Remember Me",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkTextSecondary
                                    )
                                }

                                TextButton(onClick = onNavigateToForgotPassword) {
                                    Text(
                                        text = "Forgot Password?",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = HarvestYellow
                                    )
                                }
                            }

                            if (!uiState.errorMessage.isNullOrBlank()) {
                                AuthFeedbackBanner(
                                    message = uiState.errorMessage.orEmpty(),
                                    isError = true
                                )
                            }

                            PrimaryButton(
                                text = "Login",
                                isLoading = uiState.isLoading,
                                containerColor = ForestGreen,
                                contentColor = DarkTextPrimary,
                                onClick = viewModel::submitLogin
                            )
                        }
                    }

                    if (BuildConfig.DEBUG) {
                        // Local Demonstration Quick-Fill Panel (debug builds only)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = DarkForestSurfaceVariant,
                            border = BorderStroke(1.dp, DarkOutline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Quick-Fill Test Credentials",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HarvestYellow
                                )
                                Text(
                                    text = "Fills sample email & password fields for testing against your VillageNova backend.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkTextSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.fillDemoCredentials(UserRole.CUSTOMER) },
                                        modifier = Modifier.weight(1f),
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(1.dp, MintGreen.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "Demo Customer",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MintGreen
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.fillDemoCredentials(UserRole.SELLER) },
                                        modifier = Modifier.weight(1f),
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(1.dp, HarvestYellow.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = "Demo Seller",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = HarvestYellow
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "New to VillageNova?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DarkTextSecondary
                        )
                        TextButton(onClick = onNavigateToRoleSelection) {
                            Text(
                                text = "Register Now",
                                style = MaterialTheme.typography.labelLarge,
                                color = MintGreen
                            )
                        }
                    }
                }
            }
        }
    }
}
