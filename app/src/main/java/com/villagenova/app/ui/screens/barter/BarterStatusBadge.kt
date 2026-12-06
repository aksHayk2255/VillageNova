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
import com.villagenova.app.ui.theme.ForestGreen
import com.villagenova.app.ui.theme.VillageNovaTheme

/**
 * Distinct status badge matching VillageNova Phase 9 color specification:
 * Pending = Amber, Accepted = Green, Rejected = Red, Completed = Forest Mint, Counter-offered = Blue.
 */
@Composable
fun BarterStatusBadge(
    status: BarterRequestStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        BarterRequestStatus.PENDING -> VillageNovaTheme.colors.accentContainer to VillageNovaTheme.colors.onAccentContainer
        BarterRequestStatus.ACCEPTED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        BarterRequestStatus.REJECTED -> Color(0xFFFCE8E6) to Color(0xFFB3261E)
        BarterRequestStatus.COMPLETED -> ForestGreen.copy(alpha = 0.14f) to ForestGreen
        BarterRequestStatus.COUNTER_OFFERED -> Color(0xFFE3F2FD) to Color(0xFF1565C0)
        BarterRequestStatus.CANCELLED -> VillageNovaTheme.colors.softSurface to VillageNovaTheme.colors.textSecondary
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
