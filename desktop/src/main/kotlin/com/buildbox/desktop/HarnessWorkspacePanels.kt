package com.buildbox.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Antigravity-inspired persistent pending-edit review bar above the composer.
 * Keeps worktree changes visible and actionable without blocking conversation flow.
 */
@Composable
fun HarnessPendingEditsBar(
    changesCount: Int,
    isRunning: Boolean,
    onReviewChanges: () -> Unit,
    onRevertAll: () -> Unit
) {
    if (changesCount <= 0) return

    Surface(
        color = DesktopColors.SurfaceVariant.copy(alpha = 0.78f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DesktopColors.WarningAmber.copy(alpha = 0.45f)),
        modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(Icons.Default.Difference, null, tint = DesktopColors.WarningAmber, modifier = Modifier.size(14.dp))
                Text(
                    "$changesCount ملفات معدّلة في مساحة العمل بانتظار المراجعة",
                    color = DesktopColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = DesktopColors.SelectedCardBg,
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, DesktopColors.BrandIndigo.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable { onReviewChanges() }
                ) {
                    Text(
                        "مراجعة الفروقات",
                        color = DesktopColors.BrandIndigoLight,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (!isRunning) {
                    Surface(
                        color = DesktopColors.ErrorContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, DesktopColors.ErrorRed.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable { onRevertAll() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Undo, null, tint = DesktopColors.ErrorRed, modifier = Modifier.size(11.dp))
                            Text(
                                "تراجع عن الكل",
                                color = DesktopColors.ErrorRed,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
