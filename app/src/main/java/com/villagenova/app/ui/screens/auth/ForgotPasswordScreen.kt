package com.villagenova.app.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.ui.components.CustomTextField
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.SecondaryButton
import com.villagenova.app.ui.theme.DarkForestBackground
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkOutline
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.viewmodel.AuthViewModel

/**
 * Simple password recovery preview screen. Clearly states local demonstration mode
 * without claiming real OTP or email verification.
 */
@Composable
fun ForgotPasswordScreen(
    viewModel: AuthViewModel,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    VillageNovaTheme(darkTheme = true) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = DarkForestBackground,
            topBar = {
                CustomTopBar(
                    title = "Forgot Password",
                    subtitle = "Account recovery preview",
                    onNavigateBack = onBackToLogin
                )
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
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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
                            Text(
                                text = "Recover Your Password",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = DarkTextPrimary
                            )
                            Text(
                                text = "Enter your registered mobile number or email address to preview the password recovery flow.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DarkTextSecondary
                            )

                            CustomTextField(
                                value = uiState.recoveryIdentifier,
                                onValueChange = viewModel::onRecoveryIdentifierChange,
                                label = "Registered Mobile Number or Email",
                                placeholder = "+91 98765 43210 or name@example.com",
                                leadingIcon = Icons.Rounded.Phone,
                                errorText = uiState.recoveryError,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Done
                                )
                            )

                            if (!uiState.recoveryStatusMessage.isNullOrBlank()) {
                                AuthFeedbackBanner(
                                    message = uiState.recoveryStatusMessage.orEmpty(),
                                    isError = false
                                )
                            }

                            PrimaryButton(
                                text = "Continue",
                                isLoading = uiState.isLoading,
                                containerColor = ForestGreen,
                                contentColor = DarkTextPrimary,
                                onClick = viewModel::submitForgotPassword
                            )

                            SecondaryButton(
                                text = "Back to Login",
                                onClick = {
                                    viewModel.clearTransientFeedback()
                                    onBackToLogin()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
