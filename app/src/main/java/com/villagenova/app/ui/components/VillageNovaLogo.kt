package com.villagenova.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.LeafGreen
import com.villagenova.app.ui.theme.PureWhite
import com.villagenova.app.ui.theme.WarmCream
import com.villagenova.app.utils.Constants

/**
 * Custom vector-drawn VillageNova emblem combining a shopping tote silhouette,
 * a village hut roof & doorway, and a sprouting botanical leaf.
 */
@Composable
fun VillageNovaLogo(
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    badgeColor: Color = ForestGreen,
    hutColor: Color = WarmCream,
    leafColor: Color = LeafGreen,
    accentColor: Color = HarvestYellow
) {
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "${Constants.APP_NAME} logo" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            // Soft outer botanical halo
            drawCircle(
                color = accentColor.copy(alpha = 0.16f),
                radius = w * 0.49f,
                center = Offset(w * 0.5f, h * 0.5f)
            )
            drawCircle(
                color = badgeColor.copy(alpha = 0.08f),
                radius = w * 0.43f,
                center = Offset(w * 0.5f, h * 0.5f)
            )

            // Shopping bag handle (subtle commerce element)
            val handlePath = Path().apply {
                moveTo(w * 0.37f, h * 0.31f)
                cubicTo(
                    w * 0.37f, h * 0.15f,
                    w * 0.63f, h * 0.15f,
                    w * 0.63f, h * 0.31f
                )
            }
            drawPath(
                path = handlePath,
                color = badgeColor,
                style = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
            )

            // Shopping tote body (slightly tapered commercial bag shape)
            val bagPath = Path().apply {
                moveTo(w * 0.25f, h * 0.31f)
                lineTo(w * 0.75f, h * 0.31f)
                lineTo(w * 0.79f, h * 0.75f)
                quadraticTo(w * 0.79f, h * 0.84f, w * 0.70f, h * 0.84f)
                lineTo(w * 0.30f, h * 0.84f)
                quadraticTo(w * 0.21f, h * 0.84f, w * 0.21f, h * 0.75f)
                close()
            }
            drawPath(path = bagPath, color = badgeColor)

            // Warm sunrise / harvest dot behind hut
            drawCircle(
                color = accentColor,
                radius = w * 0.085f,
                center = Offset(w * 0.63f, h * 0.46f)
            )

            // Village hut silhouette inside the bag
            val roofPath = Path().apply {
                moveTo(w * 0.50f, h * 0.40f)
                lineTo(w * 0.32f, h * 0.55f)
                lineTo(w * 0.37f, h * 0.55f)
                lineTo(w * 0.37f, h * 0.73f)
                lineTo(w * 0.63f, h * 0.73f)
                lineTo(w * 0.63f, h * 0.55f)
                lineTo(w * 0.68f, h * 0.55f)
                close()
            }
            drawPath(path = roofPath, color = hutColor)

            // Hut doorway
            drawRoundRect(
                color = badgeColor,
                topLeft = Offset(w * 0.455f, h * 0.59f),
                size = Size(w * 0.09f, h * 0.14f),
                cornerRadius = CornerRadius(w * 0.045f, w * 0.045f)
            )

            // Sprouting leaf rising from the top-right shoulder of the bag & hut
            val leafPath = Path().apply {
                moveTo(w * 0.56f, h * 0.48f)
                cubicTo(
                    w * 0.57f, h * 0.33f,
                    w * 0.72f, h * 0.26f,
                    w * 0.82f, h * 0.29f
                )
                cubicTo(
                    w * 0.80f, h * 0.42f,
                    w * 0.69f, h * 0.51f,
                    w * 0.56f, h * 0.48f
                )
                close()
            }
            drawPath(path = leafPath, color = leafColor)

            // Crisp leaf midrib vein
            val veinPath = Path().apply {
                moveTo(w * 0.57f, h * 0.47f)
                quadraticTo(w * 0.67f, h * 0.38f, w * 0.79f, h * 0.31f)
            }
            drawPath(
                path = veinPath,
                color = PureWhite.copy(alpha = 0.85f),
                style = Stroke(width = w * 0.018f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
