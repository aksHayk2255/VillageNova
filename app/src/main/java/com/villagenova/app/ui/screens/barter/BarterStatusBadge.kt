package com.villagenova.app.ui.screens.barter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.villagenova.app.data.model.BarterRequestStatus
import com.villagenova.app.ui.theme.DarkTextSecondary
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.HarvestYellow
import com.villagenova.app.ui.theme.MintGreen

/**
 * Distinct status badge matching VillageNova Phase 9 color specification:
 * Pending = Yellow, Accepted = Green, Rejected = Red, Completed = Mint, Counter-offered = Blue.
 */
@Composable
fun BarterStatusBadge(
    status: BarterRequestStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        BarterRequestStatus.PENDING -> HarvestYellow.copy(alpha = 0.2f) to HarvestYellow
        BarterRequestStatus.ACCEPTED -> ForestGreen.copy(alpha = 0.45f) to Color(0xFF81C784)
        BarterRequestStatus.REJECTED -> Color(0xFFD32F2F).copy(alpha = 0.22f) to Color(0xFFEF9A9A)
        BarterRequestStatus.COMPLETED -> MintGreen.copy(alpha = 0.2f) to MintGreen
        BarterRequestStatus.COUNTER_OFFERED -> Color(0xFF1976D2).copy(alpha = 0.25f) to Color(0xFF90CAF9)
        BarterRequestStatus.CANCELLED -> Color.Gray.copy(alpha = 0.2f) to DarkTextSecondary
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.55f))
    ) {
        Text(
            text = status.label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
