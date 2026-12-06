package com.villagenova.app.ui.screens.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.villagenova.app.data.model.AiChatMessage
import com.villagenova.app.data.model.ChatSender
import com.villagenova.app.data.model.Product
import com.villagenova.app.ui.components.CustomTopBar
import com.villagenova.app.ui.components.ProductCard
import com.villagenova.app.ui.components.SpeakerButton
import com.villagenova.app.ui.components.VoiceInputButton
import com.villagenova.app.utils.LocalAppStrings
import com.villagenova.app.utils.LocalVoiceInputEnabled
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.viewmodel.AiAssistantViewModel

/**
 * Conversational VillageNova Assistant UI grounded in live marketplace products.
 */
@Composable
fun AiAssistantScreen(
    viewModel: AiAssistantViewModel,
    onProductClick: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val voiceInputEnabled = LocalVoiceInputEnabled.current
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.messages.size, uiState.isSending) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CustomTopBar(
                title = strings.aiAssistantTitle,
                subtitle = strings.aiAssistantSubtitle,
                onNavigateBack = onNavigateBack
            )
        },
        bottomBar = {
            ChatComposerBar(
                inputText = uiState.inputText,
                isSending = uiState.isSending,
                lastFailedPrompt = uiState.lastFailedPrompt,
                onInputChange = viewModel::onInputChange,
                onSend = { viewModel.sendMessage() },
                onRetry = viewModel::retryLastPrompt,
                voiceInputEnabled = voiceInputEnabled
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = VillageNovaTheme.dimens.screenHorizontalPadding,
                vertical = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(uiState.messages, key = { it.id }) { message ->
                ChatMessageItem(
                    message = message,
                    onPromptClick = viewModel::sendSuggestedPrompt,
                    onProductClick = onProductClick,
                    onAddToCart = viewModel::addProductToCart
                )
            }

            if (uiState.isSending) {
                item(key = "typing_indicator") {
                    TypingIndicatorBubble()
                }
            }
        }
    }
}

@Composable
private fun ChatMessageItem(
    message: AiChatMessage,
    onPromptClick: (String) -> Unit,
    onProductClick: (String) -> Unit,
    onAddToCart: (Product) -> Unit
) {
    val isUser = message.sender == ChatSender.USER

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                isUser -> ForestGreen
                message.isError -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isUser -> ForestGreen
                    message.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                    else -> VillageNovaTheme.colors.cardBorder
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (message.isError) MaterialTheme.colorScheme.error else ForestGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (message.isError) "Connection Issue" else "VillageNova AI",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (message.isError) MaterialTheme.colorScheme.error else ForestGreen
                        )
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        isUser -> PureWhite
                        message.isError -> MaterialTheme.colorScheme.onErrorContainer
                        else -> VillageNovaTheme.colors.textPrimary
                    }
                )

                if (!isUser && !message.isError) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        SpeakerButton(text = message.text)
                    }
                }

                if (!message.disclaimer.isNullOrBlank()) {
                    Text(
                        text = message.disclaimer,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) PureWhite.copy(alpha = 0.85f) else VillageNovaTheme.colors.textSecondary
                    )
                }
            }
        }

        if (message.matchedProducts.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(message.matchedProducts, key = { "${message.id}_${it.id}" }) { product ->
                    ProductCard(
                        product = product,
                        onClick = { onProductClick(product.id) },
                        onAddToCart = { onAddToCart(product) },
                        modifier = Modifier.width(194.dp)
                    )
                }
            }
        }

        if (message.suggestedPrompts.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(message.suggestedPrompts, key = { "${message.id}_$it" }) { prompt ->
                    AssistChip(
                        onClick = { onPromptClick(prompt) },
                        label = {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelMedium,
                                color = ForestGreen
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = VillageNovaTheme.colors.softSurface
                        ),
                        border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
                    )
                }
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble() {
    val transition = rememberInfiniteTransition(label = "typing")
    val dot1 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "d1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "d2"
    )

    Surface(
        shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(dot1)
                    .background(ForestGreen, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(dot2)
                    .background(ForestGreen, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(dot1)
                    .background(ForestGreen, CircleShape)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Searching marketplace...",
                style = MaterialTheme.typography.bodySmall,
                color = VillageNovaTheme.colors.textSecondary
            )
        }
    }
}

@Composable
private fun ChatComposerBar(
    inputText: String,
    isSending: Boolean,
    lastFailedPrompt: String?,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    voiceInputEnabled: Boolean
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, VillageNovaTheme.colors.cardBorder),
        modifier = Modifier.navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!lastFailedPrompt.isNullOrBlank()) {
                OutlinedButton(
                    onClick = onRetry,
                    enabled = !isSending,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, VillageNovaTheme.colors.accent.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = VillageNovaTheme.colors.onAccentContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry last question", color = VillageNovaTheme.colors.onAccentContainer)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text(
                            text = "Ask for rice under ₹100, handmade crafts, or barter...",
                            color = VillageNovaTheme.colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ForestGreen,
                        unfocusedBorderColor = VillageNovaTheme.colors.cardBorder,
                        focusedTextColor = VillageNovaTheme.colors.textPrimary,
                        unfocusedTextColor = VillageNovaTheme.colors.textPrimary,
                        focusedContainerColor = VillageNovaTheme.colors.softSurface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier.weight(1f)
                )

                VoiceInputButton(
                    onRecognized = onInputChange,
                    enabled = voiceInputEnabled
                )

                FilledIconButton(
                    onClick = onSend,
                    enabled = !isSending && inputText.trim().length >= 2,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ForestGreen,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send question"
                    )
                }
            }
        }
    }
}
