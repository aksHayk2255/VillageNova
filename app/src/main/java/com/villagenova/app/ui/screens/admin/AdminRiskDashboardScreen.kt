package com.villagenova.app.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.EmptyState
import com.villagenova.app.ui.components.LoadingIndicator
import com.villagenova.app.ui.components.PrimaryButton
import com.villagenova.app.ui.components.SecondaryButton
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.viewmodel.RiskReviewViewModel

@Composable
fun AdminRiskDashboardScreen(
    viewModel: RiskReviewViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.loadFlags(null) }
    LaunchedEffect(uiState.feedbackMessage) {
        if (uiState.feedbackMessage != null) viewModel.clearFeedback()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CustomTopBar(
                title = "Admin Risk Review",
                subtitle = "Potential concerns for human review",
                onNavigateBack = onNavigateBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(null to "All", "LOW" to "Low", "MEDIUM" to "Medium", "HIGH" to "High")
                    .forEach { (risk, label) ->
                        FilterChip(
                            selected = uiState.riskFilter == risk,
                            onClick = { viewModel.loadFlags(risk) },
                            label = { Text(label) }
                        )
                    }
            }
            when {
                uiState.isLoading && uiState.flags.isEmpty() -> LoadingIndicator(
                    message = "Loading risk flags...",
                    modifier = Modifier.fillMaxSize()
                )
                uiState.errorMessage != null -> EmptyState(
                    title = "Risk review unavailable",
                    description = uiState.errorMessage.orEmpty(),
                    actionLabel = "Retry",
                    onActionClick = { viewModel.loadFlags() },
                    modifier = Modifier.fillMaxSize()
                )
                uiState.flags.isEmpty() -> EmptyState(
                    title = "No open risk flags",
                    description = "Rule-based indicators will appear here for administrator review.",
                    modifier = Modifier.fillMaxSize()
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.flags, key = { it.id }) { flag ->
                        var note by remember(flag.id) { mutableStateOf("") }
                        ElevatedCard(
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${flag.risk} · ${flag.score}/100 · ${flag.type.replace('_', ' ')}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (flag.risk == "HIGH") {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        VillageNovaTheme.colors.onAccentContainer
                                    }
                                )
                                Text(flag.reason, color = VillageNovaTheme.colors.textPrimary)
                                if (flag.userName.isNotBlank()) {
                                    Text("Related user: ${flag.userName}", color = VillageNovaTheme.colors.textSecondary)
                                }
                                if (flag.productName.isNotBlank()) {
                                    Text("Product: ${flag.productName}", color = VillageNovaTheme.colors.textSecondary)
                                }
                                if (flag.orderNumber.isNotBlank()) {
                                    Text("Order: ${flag.orderNumber}", color = VillageNovaTheme.colors.textSecondary)
                                }
                                Text(
                                    "Created: ${flag.createdAt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VillageNovaTheme.colors.textSecondary
                                )
                                flag.auditNotes.forEach { auditNote ->
                                    Text(
                                        "Audit: $auditNote",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VillageNovaTheme.colors.textSecondary
                                    )
                                }
                                OutlinedTextField(
                                    value = note,
                                    onValueChange = { note = it.take(1000) },
                                    label = { Text("Internal note (optional)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrimaryButton(
                                        text = "Mark Reviewed",
                                        onClick = { viewModel.reviewFlag(flag.id, note) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    SecondaryButton(
                                        text = "Dismiss",
                                        onClick = { viewModel.dismissFlag(flag.id, note) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Text(
                                    text = "Risk indicators are potential concerns, not proof of fraud. No account is automatically suspended.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
