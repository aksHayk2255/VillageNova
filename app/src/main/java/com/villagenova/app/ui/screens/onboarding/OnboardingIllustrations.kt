package com.villagenova.app.ui.screens.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.villagenova.app.data.model.OnboardingIllustrationType
import com.villagenova.app.ui.theme.DarkGreenText
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.LeafGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.SoftHarvestContainer
import com.villagenova.app.ui.theme.SoftLeafContainer
import com.villagenova.app.ui.theme.WarmCream

private val TerracottaClay = Color(0xFFD16D43)
private val WarmSkin = Color(0xFFD69A6E)
private val RichEarth = Color(0xFF7A5230)
private val TomatoRed = Color(0xFFD94F3D)

/**
 * Modern flat rural vector illustrations tailored to each onboarding page.
 */
@Composable
fun OnboardingIllustration(
    type: OnboardingIllustrationType,
    contentDescriptionText: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 320.dp)
            .aspectRatio(1.18f)
            .semantics { contentDescription = contentDescriptionText },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRuralBackdrop()
            when (type) {
                OnboardingIllustrationType.LOCAL_MARKETPLACE -> drawLocalMarketplaceScene()
                OnboardingIllustrationType.EMPOWER_SELLERS -> drawEmpowerSellersScene()
                OnboardingIllustrationType.BARTER_EXCHANGE -> drawBarterExchangeScene()
            }
        }
    }
}

private fun DrawScope.drawRuralBackdrop() {
    val w = size.width
    val h = size.height

    // Soft warm cream-gold sky circle
    drawCircle(
        color = SoftHarvestContainer,
        radius = w * 0.42f,
        center = Offset(w * 0.5f, h * 0.47f)
    )

    // Warm sun
    drawCircle(
        color = HarvestYellow.copy(alpha = 0.85f),
        radius = w * 0.085f,
        center = Offset(w * 0.77f, h * 0.24f)
    )

    // Distant rolling hills
    val backHill = Path().apply {
        moveTo(w * 0.08f, h * 0.78f)
        quadraticTo(w * 0.30f, h * 0.61f, w * 0.56f, h * 0.75f)
        quadraticTo(w * 0.78f, h * 0.64f, w * 0.92f, h * 0.78f)
        close()
    }
    drawPath(path = backHill, color = SoftLeafContainer)

    // Foreground ground meadow strip
    drawRoundRect(
        color = LeafGreen.copy(alpha = 0.26f),
        topLeft = Offset(w * 0.08f, h * 0.76f),
        size = Size(w * 0.84f, h * 0.11f),
        cornerRadius = CornerRadius(h * 0.055f, h * 0.055f)
    )
}

/**
 * Page 1: Farmer selling fresh vegetables and agricultural goods at a village stall.
 */
private fun DrawScope.drawLocalMarketplaceScene() {
    val w = size.width
    val h = size.height

    // Wooden stall posts
    drawRoundRect(
        color = RichEarth,
        topLeft = Offset(w * 0.24f, h * 0.35f),
        size = Size(w * 0.03f, h * 0.44f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = RichEarth,
        topLeft = Offset(w * 0.73f, h * 0.35f),
        size = Size(w * 0.03f, h * 0.44f),
        cornerRadius = CornerRadius(6f, 6f)
    )

    // Smiling farmer behind stall counter
    // Body / tunic
    drawRoundRect(
        color = LeafGreen,
        topLeft = Offset(w * 0.41f, h * 0.44f),
        size = Size(w * 0.18f, h * 0.17f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
    )
    // Head
    drawCircle(
        color = WarmSkin,
        radius = w * 0.055f,
        center = Offset(w * 0.50f, h * 0.39f)
    )
    // Farmer turban / straw hat accent
    drawArc(
        color = HarvestYellow,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(w * 0.435f, h * 0.315f),
        size = Size(w * 0.13f, h * 0.11f)
    )

    // Market stall striped awning canopy
    val canopyColors = listOf(ForestGreen, WarmCream, ForestGreen, WarmCream, ForestGreen)
    val canopyLeft = w * 0.19f
    val canopyTop = h * 0.25f
    val canopyW = w * 0.62f
    val stripeW = canopyW / canopyColors.size
    canopyColors.forEachIndexed { idx, stripeColor ->
        val x = canopyLeft + idx * stripeW
        drawRoundRect(
            color = stripeColor,
            topLeft = Offset(x, canopyTop),
            size = Size(stripeW + 1f, h * 0.12f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        drawCircle(
            color = stripeColor,
            radius = stripeW * 0.5f,
            center = Offset(x + stripeW * 0.5f, canopyTop + h * 0.12f)
        )
    }

    // Wooden counter table
    drawRoundRect(
        color = RichEarth,
        topLeft = Offset(w * 0.20f, h * 0.58f),
        size = Size(w * 0.60f, h * 0.055f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    drawRoundRect(
        color = ForestGreen.copy(alpha = 0.92f),
        topLeft = Offset(w * 0.22f, h * 0.635f),
        size = Size(w * 0.56f, h * 0.155f),
        cornerRadius = CornerRadius(10f, 10f)
    )

    // Harvest Yellow stall banner strip
    drawRoundRect(
        color = HarvestYellow,
        topLeft = Offset(w * 0.33f, h * 0.68f),
        size = Size(w * 0.34f, h * 0.055f),
        cornerRadius = CornerRadius(14f, 14f)
    )

    // Produce baskets on the counter
    // Left basket: fresh tomatoes
    drawProduceBasket(
        centerX = w * 0.31f,
        baseY = h * 0.58f,
        basketWidth = w * 0.13f,
        itemColor = TomatoRed,
        leafAccent = LeafGreen
    )
    // Center basket: golden grains
    drawProduceBasket(
        centerX = w * 0.50f,
        baseY = h * 0.58f,
        basketWidth = w * 0.14f,
        itemColor = HarvestYellow,
        leafAccent = ForestGreen
    )
    // Right basket: fresh greens
    drawProduceBasket(
        centerX = w * 0.69f,
        baseY = h * 0.58f,
        basketWidth = w * 0.13f,
        itemColor = LeafGreen,
        leafAccent = ForestGreen
    )
}

private fun DrawScope.drawProduceBasket(
    centerX: Float,
    baseY: Float,
    basketWidth: Float,
    itemColor: Color,
    leafAccent: Color
) {
    val r = basketWidth * 0.22f
    drawCircle(color = itemColor, radius = r, center = Offset(centerX - r * 0.9f, baseY - basketWidth * 0.38f))
    drawCircle(color = itemColor, radius = r, center = Offset(centerX + r * 0.9f, baseY - basketWidth * 0.38f))
    drawCircle(color = leafAccent, radius = r * 0.85f, center = Offset(centerX, baseY - basketWidth * 0.48f))

    drawRoundRect(
        color = TerracottaClay,
        topLeft = Offset(centerX - basketWidth * 0.5f, baseY - basketWidth * 0.34f),
        size = Size(basketWidth, basketWidth * 0.34f),
        cornerRadius = CornerRadius(10f, 10f)
    )
}

/**
 * Page 2: Rural entrepreneur managing products & AI smart insights via smartphone.
 */
private fun DrawScope.drawEmpowerSellersScene() {
    val w = size.width
    val h = size.height

    // Rural entrepreneur on the left
    // Tunic / torso
    drawRoundRect(
        color = TerracottaClay,
        topLeft = Offset(w * 0.20f, h * 0.48f),
        size = Size(w * 0.19f, h * 0.30f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    // Scarf / stole accent
    drawRoundRect(
        color = HarvestYellow,
        topLeft = Offset(w * 0.23f, h * 0.48f),
        size = Size(w * 0.055f, h * 0.22f),
        cornerRadius = CornerRadius(10f, 10f)
    )
    // Head & hair
    drawCircle(
        color = WarmSkin,
        radius = w * 0.055f,
        center = Offset(w * 0.295f, h * 0.39f)
    )
    drawArc(
        color = DarkGreenText,
        startAngle = 175f,
        sweepAngle = 190f,
        useCenter = true,
        topLeft = Offset(w * 0.235f, h * 0.325f),
        size = Size(w * 0.12f, h * 0.09f)
    )

    // Sleek Smartphone frame on the right showcasing seller product & AI insight card
    val phoneLeft = w * 0.46f
    val phoneTop = h * 0.22f
    val phoneW = w * 0.32f
    val phoneH = h * 0.57f

    drawRoundRect(
        color = DarkGreenText,
        topLeft = Offset(phoneLeft, phoneTop),
        size = Size(phoneW, phoneH),
        cornerRadius = CornerRadius(26f, 26f)
    )
    drawRoundRect(
        color = PureWhite,
        topLeft = Offset(phoneLeft + w * 0.018f, phoneTop + h * 0.025f),
        size = Size(phoneW - w * 0.036f, phoneH - h * 0.05f),
        cornerRadius = CornerRadius(18f, 18f)
    )

    // App top header inside smartphone
    drawRoundRect(
        color = ForestGreen,
        topLeft = Offset(phoneLeft + w * 0.035f, phoneTop + h * 0.055f),
        size = Size(phoneW - w * 0.07f, h * 0.095f),
        cornerRadius = CornerRadius(12f, 12f)
    )

    // Smart analytics growth sparkline inside smartphone
    val chartTop = phoneTop + h * 0.18f
    drawRoundRect(
        color = SoftLeafContainer,
        topLeft = Offset(phoneLeft + w * 0.035f, chartTop),
        size = Size(phoneW - w * 0.07f, h * 0.15f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    val chartLine = Path().apply {
        moveTo(phoneLeft + w * 0.06f, chartTop + h * 0.11f)
        lineTo(phoneLeft + w * 0.12f, chartTop + h * 0.075f)
        lineTo(phoneLeft + w * 0.17f, chartTop + h * 0.09f)
        lineTo(phoneLeft + w * 0.24f, chartTop + h * 0.035f)
    }
    drawPath(
        path = chartLine,
        color = ForestGreen,
        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Product listing card inside smartphone
    drawRoundRect(
        color = SoftHarvestContainer,
        topLeft = Offset(phoneLeft + w * 0.035f, phoneTop + h * 0.36f),
        size = Size(phoneW - w * 0.07f, h * 0.12f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    drawCircle(
        color = LeafGreen,
        radius = w * 0.025f,
        center = Offset(phoneLeft + w * 0.08f, phoneTop + h * 0.42f)
    )

    // Golden AI sparkle badge at top-right corner of phone
    drawCircle(
        color = HarvestYellow,
        radius = w * 0.058f,
        center = Offset(phoneLeft + phoneW, phoneTop + h * 0.07f)
    )
    drawSparkle(
        center = Offset(phoneLeft + phoneW, phoneTop + h * 0.07f),
        radius = w * 0.032f,
        color = DarkGreenText
    )

    // Woven craft basket on the ground next to entrepreneur
    drawProduceBasket(
        centerX = w * 0.40f,
        baseY = h * 0.80f,
        basketWidth = w * 0.12f,
        itemColor = HarvestYellow,
        leafAccent = LeafGreen
    )
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}

/**
 * Page 3: Two rural producers exchanging agricultural goods via barter.
 */
private fun DrawScope.drawBarterExchangeScene() {
    val w = size.width
    val h = size.height

    // Left producer (Forest Green attire)
    drawProducerCharacter(
        centerX = w * 0.25f,
        baseY = h * 0.78f,
        tunicColor = ForestGreen,
        headbandColor = HarvestYellow
    )
    // Basket of fresh greens held by left producer
    drawProduceBasket(
        centerX = w * 0.36f,
        baseY = h * 0.62f,
        basketWidth = w * 0.12f,
        itemColor = LeafGreen,
        leafAccent = ForestGreen
    )

    // Right producer (Terracotta attire)
    drawProducerCharacter(
        centerX = w * 0.75f,
        baseY = h * 0.78f,
        tunicColor = TerracottaClay,
        headbandColor = ForestGreen
    )
    // Harvest grain / terracotta pot held by right producer
    drawProduceBasket(
        centerX = w * 0.64f,
        baseY = h * 0.62f,
        basketWidth = w * 0.12f,
        itemColor = HarvestYellow,
        leafAccent = TerracottaClay
    )

    // Central circular Barter Exchange badge
    val badgeCenter = Offset(w * 0.50f, h * 0.41f)
    drawCircle(
        color = PureWhite,
        radius = w * 0.105f,
        center = badgeCenter
    )
    drawCircle(
        color = HarvestYellow,
        radius = w * 0.088f,
        center = badgeCenter
    )

    // Bidirectional swap arrows inside the badge
    val arrowStroke = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val topArrow = Path().apply {
        moveTo(badgeCenter.x - w * 0.042f, badgeCenter.y - h * 0.018f)
        lineTo(badgeCenter.x + w * 0.042f, badgeCenter.y - h * 0.018f)
        lineTo(badgeCenter.x + w * 0.022f, badgeCenter.y - h * 0.038f)
    }
    val bottomArrow = Path().apply {
        moveTo(badgeCenter.x + w * 0.042f, badgeCenter.y + h * 0.018f)
        lineTo(badgeCenter.x - w * 0.042f, badgeCenter.y + h * 0.018f)
        lineTo(badgeCenter.x - w * 0.022f, badgeCenter.y + h * 0.038f)
    }
    drawPath(path = topArrow, color = DarkGreenText, style = arrowStroke)
    drawPath(path = bottomArrow, color = DarkGreenText, style = arrowStroke)
}

private fun DrawScope.drawProducerCharacter(
    centerX: Float,
    baseY: Float,
    tunicColor: Color,
    headbandColor: Color
) {
    val w = size.width
    val h = size.height

    // Legs
    drawRoundRect(
        color = DarkGreenText,
        topLeft = Offset(centerX - w * 0.055f, baseY - h * 0.12f),
        size = Size(w * 0.045f, h * 0.12f),
        cornerRadius = CornerRadius(8f, 8f)
    )
    drawRoundRect(
        color = DarkGreenText,
        topLeft = Offset(centerX + w * 0.01f, baseY - h * 0.12f),
        size = Size(w * 0.045f, h * 0.12f),
        cornerRadius = CornerRadius(8f, 8f)
    )

    // Torso
    drawRoundRect(
        color = tunicColor,
        topLeft = Offset(centerX - w * 0.085f, baseY - h * 0.30f),
        size = Size(w * 0.17f, h * 0.21f),
        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
    )

    // Head
    drawCircle(
        color = WarmSkin,
        radius = w * 0.05f,
        center = Offset(centerX, baseY - h * 0.36f)
    )
    drawArc(
        color = headbandColor,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(centerX - w * 0.055f, baseY - h * 0.42f),
        size = Size(w * 0.11f, h * 0.08f)
    )
}
