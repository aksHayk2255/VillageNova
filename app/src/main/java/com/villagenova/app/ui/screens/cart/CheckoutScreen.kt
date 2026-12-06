package com.villagenova.app.ui.screens.cart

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import com.villagenova.app.BuildConfig
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.Order
import com.villagenova.app.data.model.PaymentMethod
import com.villagenova.app.ui.components.CustomTextField
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.screens.auth.AuthFeedbackBanner
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.Formatters
import com.villagenova.app.utils.DeliveryLocationUtils
import com.villagenova.app.viewmodel.CheckoutViewModel

/**
 * Checkout screen capturing delivery address, multi-seller order summary,
 * payment option (COD or Online Payment placeholder), and Place Order action.
 */
@Composable
fun CheckoutScreen(
    viewModel: CheckoutViewModel,
    onNavigateBack: () -> Unit,
    onOrdersPlaced: (List<Order>) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.placedOrders) {
        if (uiState.placedOrders.isNotEmpty()) {
            val orders = uiState.placedOrders
            viewModel.consumePlacedOrders()
            onOrdersPlaced(orders)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CustomTopBar(
                title = "Checkout",
                subtitle = "Delivery address & payment",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(VillageNovaTheme.dimens.screenHorizontalPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = VillageNovaTheme.dimens.maxReadableWidth),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(modifier = Modifier.height(2.dp))

                // Delivery Address Form
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Delivery Address",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = VillageNovaTheme.colors.textPrimary
                        )

                        CustomTextField(
                            value = uiState.fullName,
                            onValueChange = viewModel::onFullNameChange,
                            label = "Full Name",
                            placeholder = "Recipient full name",
                            leadingIcon = Icons.Rounded.Person,
                            errorText = uiState.fullNameError,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )

                        CustomTextField(
                            value = uiState.mobileNumber,
                            onValueChange = viewModel::onMobileChange,
                            label = "Mobile Number",
                            placeholder = "+91 98765 43210",
                            leadingIcon = Icons.Rounded.Phone,
                            errorText = uiState.mobileError,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next
                            )
                        )

                        CustomTextField(
                            value = uiState.houseName,
                            onValueChange = viewModel::onHouseNameChange,
                            label = "House Name / Street",
                            placeholder = "e.g., Green Cottage, Ward 4",
                            leadingIcon = Icons.Rounded.Home,
                            errorText = uiState.houseNameError,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )

                        CustomTextField(
                            value = uiState.village,
                            onValueChange = viewModel::onVillageChange,
                            label = "Village",
                            placeholder = "e.g., Sundarpur",
                            leadingIcon = Icons.Rounded.HomeWork,
                            errorText = uiState.villageError,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CustomTextField(
                                value = uiState.district,
                                onValueChange = viewModel::onDistrictChange,
                                label = "District",
                                placeholder = "Varanasi",
                                leadingIcon = Icons.Rounded.LocationCity,
                                errorText = uiState.districtError,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.weight(1f)
                            )

                            CustomTextField(
                                value = uiState.pinCode,
                                onValueChange = viewModel::onPinCodeChange,
                                label = "PIN Code",
                                placeholder = "221005",
                                leadingIcon = Icons.Rounded.PinDrop,
                                errorText = uiState.pinCodeError,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val selectedCoordinates = remember(uiState.latitude, uiState.longitude) {
                            DeliveryLocationUtils.parse(uiState.latitude, uiState.longitude)
                        }
                        if (BuildConfig.MAPS_CONFIGURED) {
                            val initialPosition = selectedCoordinates?.let {
                                LatLng(it.latitude, it.longitude)
                            } ?: LatLng(20.5937, 78.9629)
                            val cameraPositionState = rememberCameraPositionState {
                                position = CameraPosition.fromLatLngZoom(
                                    initialPosition,
                                    if (selectedCoordinates == null) 4f else 14f
                                )
                            }
                            Text(
                                text = "Tap the map to pin your delivery location.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                            GoogleMap(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp),
                                cameraPositionState = cameraPositionState,
                                onMapClick = { point ->
                                    viewModel.onLocationSelected(point.latitude, point.longitude)
                                }
                            ) {
                                selectedCoordinates?.let {
                                    Marker(
                                        state = rememberMarkerState(
                                            key = "${it.latitude},${it.longitude}",
                                            position = LatLng(it.latitude, it.longitude)
                                        ),
                                        title = "Delivery location"
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Map selection is unavailable without a Maps API key. Enter an address manually below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.textSecondary
                            )
                        }

                        Text(
                            text = "Optional coordinates (latitude, longitude)",
                            style = MaterialTheme.typography.labelMedium,
                            color = VillageNovaTheme.colors.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CustomTextField(
                                value = uiState.latitude,
                                onValueChange = viewModel::onLatitudeChange,
                                label = "Latitude",
                                placeholder = "12.9716",
                                leadingIcon = Icons.Rounded.LocationOn,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            CustomTextField(
                                value = uiState.longitude,
                                onValueChange = viewModel::onLongitudeChange,
                                label = "Longitude",
                                placeholder = "77.5946",
                                leadingIcon = Icons.Rounded.LocationOn,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Done
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Order Summary
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Order Summary",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = VillageNovaTheme.colors.textPrimary
                        )

                        if (uiState.sellerShipmentCount > 1) {
                            Text(
                                text = "Items span ${uiState.sellerShipmentCount} sellers and will create ${uiState.sellerShipmentCount} seller-specific orders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VillageNovaTheme.colors.onAccentContainer
                            )
                        }

                        uiState.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.quantity} × ${item.product.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VillageNovaTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = "${Formatters.formatCurrency(item.product.price)} each • ${item.product.sellerName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.textSecondary
                                    )
                                }
                                Text(
                                    text = Formatters.formatCurrency(item.subtotal),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = VillageNovaTheme.colors.textPrimary
                                )
                            }
                        }

                        HorizontalDivider(color = VillageNovaTheme.colors.cardBorder)

                        CheckoutAmountRow("Subtotal", Formatters.formatCurrency(uiState.subtotal))
                        CheckoutAmountRow(
                            "Delivery Charges",
                            if (uiState.deliveryCharge == 0.0) {
                                "Free"
                            } else {
                                Formatters.formatCurrency(uiState.deliveryCharge)
                            }
                        )
                        HorizontalDivider(color = VillageNovaTheme.colors.cardBorder)
                        CheckoutAmountRow(
                            "Final Amount",
                            Formatters.formatCurrency(uiState.totalAmount),
                            highlight = true
                        )
                    }
                }

                // Payment Options
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Payment Options",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = VillageNovaTheme.colors.textPrimary
                        )

                        PaymentMethodOptionCard(
                            title = "Cash on Delivery",
                            subtitle = "Pay directly when your rural order arrives.",
                            icon = Icons.Rounded.LocalShipping,
                            selected = uiState.paymentMethod == PaymentMethod.COD,
                            onClick = { viewModel.onPaymentMethodSelected(PaymentMethod.COD) }
                        )

                        PaymentMethodOptionCard(
                            title = "Online Payment (Demo)",
                            subtitle = "Academic simulation only. No payment gateway or real money is used.",
                            icon = Icons.Rounded.CreditCard,
                            selected = uiState.paymentMethod == PaymentMethod.ONLINE,
                            onClick = { viewModel.onPaymentMethodSelected(PaymentMethod.ONLINE) }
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
                    text = "Place Order • ${Formatters.formatCurrency(uiState.totalAmount)}",
                    isLoading = uiState.isPlacingOrder,
                    enabled = uiState.items.isNotEmpty(),
                    containerColor = ForestGreen,
                    contentColor = PureWhite,
                    onClick = viewModel::placeOrder
                )

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun PaymentMethodOptionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) VillageNovaTheme.colors.softSurface else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else VillageNovaTheme.colors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = MaterialTheme.colorScheme.primary,
                    unselectedColor = VillageNovaTheme.colors.textSecondary
                )
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) VillageNovaTheme.colors.onAccentContainer else MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = VillageNovaTheme.colors.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = VillageNovaTheme.colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun CheckoutAmountRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (highlight) VillageNovaTheme.colors.textPrimary else VillageNovaTheme.colors.textSecondary
        )
        Text(
            text = value,
            style = if (highlight) {
                MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            },
            color = if (highlight) MaterialTheme.colorScheme.primary else VillageNovaTheme.colors.textPrimary
        )
    }
}
