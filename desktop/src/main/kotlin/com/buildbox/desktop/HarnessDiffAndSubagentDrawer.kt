package com.buildbox.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Isolated Subagent Inspector Drawer:
 * Keeps subagent tool runs and summaries inspectable without polluting the primary chat stream.
 */
@Composable
fun HarnessSubagentDrawer(
    subagents: List<SubagentRunSummary>,
    onClose: () -> Unit
) {
    Surface(
        color = DesktopColors.Surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.AccountTree, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(15.dp))
                    Text(
                        "الوكلاء الفرعيون المعزولون (${subagents.size})",
                        color = DesktopColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(
                    Icons.Default.Close,
                    "إغلاق",
                    tint = DesktopColors.TextMuted,
                    modifier = Modifier.size(15.dp).pointerHoverIcon(PointerIcon.Hand).clickable { onClose() }
                )
            }

            if (subagents.isEmpty()) {
                Text(
                    "لا توجد مهام وكلاء فرعيين نشطة في هذه الجلسة.",
                    color = DesktopColors.TextMuted,
                    fontSize = 11.sp
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 140.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subagents.forEach { sub ->
                        val statusColor = when (sub.status) {
                            ToolUiStatus.SUCCEEDED -> DesktopColors.SuccessGreen
                            ToolUiStatus.FAILED, ToolUiStatus.TIMED_OUT -> DesktopColors.ErrorRed
                            ToolUiStatus.AWAITING_APPROVAL -> DesktopColors.WarningAmber
                            else -> DesktopColors.BrandIndigoLight
                        }
                        Surface(
                            color = DesktopColors.SurfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "\u200E${sub.role}",
                                        color = DesktopColors.TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "\u200E${sub.status.label}",
                                        color = statusColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                }
                                Text(
                                    sub.summary,
                                    color = DesktopColors.TextSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = DesktopColors.BorderSubtle, thickness = 1.dp)
        }
    }
}
