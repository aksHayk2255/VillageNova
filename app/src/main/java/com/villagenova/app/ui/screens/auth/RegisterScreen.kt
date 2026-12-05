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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.villagenova.app.data.model.SellerCatalogOptions
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.ui.components.CustomTextField
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.PrimaryButton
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
 * Registration screen matching the VillageNova dark-green community design,
 * displaying the selected role and validating all required member fields.
 */
@Composable
fun RegisterScreen(
    selectedRole: UserRole,
    viewModel: AuthViewModel,
    onRegisterSuccess: (UserProfile) -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(selectedRole) {
        viewModel.initializeRegistrationRole(selectedRole)
    }

    LaunchedEffect(uiState.authenticatedUser) {
        val user = uiState.authenticatedUser ?: return@LaunchedEffect
        viewModel.consumeAuthenticationSuccess()
        onRegisterSuccess(user)
    }

    val activeRole = if (selectedRole == UserRole.SELLER) UserRole.SELLER else UserRole.CUSTOMER

    VillageNovaTheme(darkTheme = true) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = DarkForestBackground,
            topBar = {
                CustomTopBar(
                    title = "Join VillageNova",
                    subtitle = "Create your community account",
                    onNavigateBack = onNavigateBack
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
                    SelectedRoleBanner(
                        role = activeRole,
                        onChangeRole = onNavigateBack
                    )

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
                                text = "Member Details",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = DarkTextPrimary
                            )

                            CustomTextField(
                                value = uiState.fullName,
                                onValueChange = viewModel::onFullNameChange,
                                label = "Full Name",
                                placeholder = "e.g., Aarav Verma",
                                leadingIcon = Icons.Rounded.Person,
                                errorText = uiState.fullNameError,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                            )

                            CustomTextField(
                                value = uiState.identifier,
                                onValueChange = viewModel::onIdentifierChange,
                                label = "Mobile Number or Email",
                                placeholder = "+91 98765 43210 or name@example.com",
                                leadingIcon = Icons.Rounded.Phone,
                                errorText = uiState.identifierError,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                )
                            )

                            CustomTextField(
                                value = uiState.village,
                                onValueChange = viewModel::onVillageChange,
                                label = "Village / Gram Panchayat",
                                placeholder = "e.g., Kalpetta",
                                leadingIcon = Icons.Rounded.HomeWork,
                                errorText = uiState.villageError,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                            )

                            CustomTextField(
                                value = uiState.district,
                                onValueChange = viewModel::onDistrictChange,
                                label = "Kerala District",
                                placeholder = "e.g., Wayanad",
                                leadingIcon = Icons.Rounded.LocationCity,
                                errorText = uiState.districtError,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(SellerCatalogOptions.keralaDistricts, key = { it }) { district ->
                                    FilterChip(
                                        selected = uiState.district.equals(district, ignoreCase = true),
                                        onClick = { viewModel.onDistrictChange(district) },
                                        label = { Text(district) }
                                    )
                                }
                            }

                            CustomTextField(
                                value = uiState.password,
                                onValueChange = viewModel::onPasswordChange,
                                label = "Password",
                                placeholder = "Minimum 6 characters",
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
                                    imeAction = ImeAction.Next
                                )
                            )

                            CustomTextField(
                                value = uiState.confirmPassword,
                                onValueChange = viewModel::onConfirmPasswordChange,
                                label = "Confirm Password",
                                placeholder = "Re-enter your password",
                                leadingIcon = Icons.Rounded.Lock,
                                errorText = uiState.confirmPasswordError,
                                visualTransformation = if (confirmPasswordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingContent = {
                                    PasswordVisibilityToggle(
                                        visible = confirmPasswordVisible,
                                        onToggle = { confirmPasswordVisible = !confirmPasswordVisible }
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                )
                            )

                            if (!uiState.errorMessage.isNullOrBlank()) {
                                AuthFeedbackBanner(
                                    message = uiState.errorMessage.orEmpty(),
                                    isError = true
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            PrimaryButton(
                                text = "Create Account",
                                isLoading = uiState.isLoading,
                                containerColor = ForestGreen,
                                contentColor = DarkTextPrimary,
                                onClick = { viewModel.submitRegister(activeRole) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Already registered?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DarkTextSecondary
                        )
                        TextButton(onClick = onNavigateToLogin) {
                            Text(
                                text = "Sign In",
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

@Composable
private fun SelectedRoleBanner(
    role: UserRole,
    onChangeRole: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = DarkForestSurfaceVariant,
        border = BorderStroke(1.dp, MintGreen.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (role == UserRole.SELLER) {
                        Icons.Rounded.Storefront
                    } else {
                        Icons.Rounded.ShoppingBag
                    },
                    contentDescription = null,
                    tint = HarvestYellow,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Selected Role",
                        style = MaterialTheme.typography.labelSmall,
                        color = DarkTextSecondary
                    )
                    Text(
                        text = "${role.displayName} Account",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = DarkTextPrimary
                    )
                }
            }

            TextButton(onClick = onChangeRole) {
                Text(
                    text = "Change",
                    style = MaterialTheme.typography.labelLarge,
                    color = MintGreen
                )
            }
        }
    }
}
