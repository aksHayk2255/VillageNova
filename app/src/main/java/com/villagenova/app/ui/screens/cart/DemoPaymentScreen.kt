package com.villagenova.app.ui.screens.cart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.PaymentStatus
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.theme.DarkForestSurface
import com.villagenova.app.ui.theme.DarkTextPrimary
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.MintGreen
import com.villagenova.app.utils.Formatters
import com.villagenova.app.viewmodel.DemoPaymentViewModel
import com.villagenova.app.viewmodel.PaymentHistoryViewModel
import java.text.DateFormat
import java.util.Date

@Composable
fun DemoPaymentScreen(
    orderIds: List<String>,
    viewModel: DemoPaymentViewModel,
    onNavigateBack: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(orderIds) { viewModel.load(orderIds) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            CustomTopBar(
                title = "Online Payment (Demo)",
                subtitle = "No real money will be transferred",
                onNavigateBack = onNavigateBack
            )
        }
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.isLoading) {
                LoadingIndicator(message = "Preparing demo payment...")
            } else if (state.errorMessage != null) {
                Text(state.errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = viewModel::retryLoading) { Text("Retry") }
            } else {
                Surface(
                    color = DarkForestSurface,
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (state.result == null) "DEMO TRANSACTION" else "DEMO PAYMENT RESULT",
                            color = MintGreen,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "This is a simulated academic transaction. No gateway is connected and no money is transferred.",
                            color = DarkTextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Amount: ${Formatters.formatCurrency(state.transaction?.amount ?: 0.0)}",
                            color = DarkTextPrimary,
                            style = MaterialTheme.typography.titleLarge
                        )
                        state.orders.forEach { order ->
                            Text(
                                text = "${order.orderNumber} • ${order.summaryTitle}",
                                color = DarkTextSecondary
                            )
                        }
                        state.transaction?.let { transaction ->
                            Text(
                                text = "Demo reference: ${transaction.transactionReference}",
                                color = DarkTextPrimary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Status: ${transaction.status.label}",
                                color = if (transaction.status == PaymentStatus.FAILED) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MintGreen
                                }
                            )
                        }
                    }
                }

                if (state.result != null) {
                    Button(
                        onClick = if (state.result?.status == PaymentStatus.FAILED) {
                            viewModel::retryPayment
                        } else {
                            onFinish
                        },
                        enabled = !state.isProcessing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = ForestGreen
                        )
                    ) {
                        Text(
                            if (state.result?.status == PaymentStatus.FAILED) {
                                "Retry Demo Payment"
                            } else {
                                "View Orders"
                            }
                        )
                    }
                } else if (!state.showSimulationActions) {
                    Button(
                        onClick = viewModel::startDemoPayment,
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = ForestGreen
                        )
                    ) {
                        Text("Pay Now (DEMO)")
                    }
                } else {
                    Text(
                        text = "Choose a result to simulate:",
                        color = DarkTextPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Button(
                        onClick = viewModel::simulateSuccess,
                        enabled = !state.isProcessing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = ForestGreen
                        )
                    ) {
                        Text(if (state.isProcessing) "Updating..." else "Simulate Success")
                    }
                    OutlinedButton(
                        onClick = viewModel::simulateFailure,
                        enabled = !state.isProcessing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Simulate Failure")
                    }
                }
                if (state.errorMessage != null) {
                    Text(state.errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun PaymentHistoryScreen(
    viewModel: PaymentHistoryViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            CustomTopBar(
                title = "Payment History",
                subtitle = "Demo payments and COD records",
                onNavigateBack = onNavigateBack
            )
        }
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                state.isLoading -> LoadingIndicator(message = "Loading payment history...")
                state.errorMessage != null -> Text(
                    state.errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error
                )
                state.transactions.isEmpty() -> Text(
                    "No payment records yet.",
                    color = DarkTextSecondary
                )
                else -> state.transactions.forEach { transaction ->
                    Surface(
                        color = DarkForestSurface,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                transaction.transactionReference,
                                color = MintGreen,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "Order ID: ${transaction.orderIds.joinToString()}",
                                color = DarkTextPrimary
                            )
                            Text(
                                "${transaction.paymentMethod.label} • ${Formatters.formatCurrency(transaction.amount)}",
                                color = DarkTextSecondary
                            )
                            Text("Status: ${transaction.status.label}", color = DarkTextPrimary)
                            Text(
                                DateFormat.getDateTimeInstance().format(Date(transaction.createdAt)),
                                color = DarkTextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (transaction.paymentMethod.name == "ONLINE") {
                                Text("DEMO — no money transferred", color = MintGreen)
                            }
                        }
                    }
                }
            }
        }
    }
}
