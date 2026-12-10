package com.buildbox.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Modular Timeline UI Cards:
 * - ActivityGroupCard ("Worked for N read/search steps")
 * - EnhancedToolCallCard (with SideEffectScope badge, status pill, copyable output, accessibility)
 * - OperationalStatusCard (concise operational status without private chain-of-thought)
 */
@Composable
fun ActivityGroupCard(
    group: GroupedTimelineEntry.ActivityGroup,
    onCopyText: (String) -> Unit
) {
    var expanded by remember(group.key) { mutableStateOf(false) }

    Surface(
        color = DesktopColors.Surface.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Completed ${group.steps.size} read-only steps"
            }
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Timeline, null, tint = DesktopColors.SuccessGreen, modifier = Modifier.size(14.dp))
                    Text(
                        "نفّذ ${group.steps.size} خطوات فحص وقراءة",
                        color = DesktopColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Surface(
                        color = DesktopColors.SuccessContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            "\u200EREAD ×${group.steps.size}",
                            color = DesktopColors.SuccessGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    if (expanded) "طي" else "توسيع",
                    tint = DesktopColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    group.steps.forEach { step ->
                        EnhancedToolCallCard(item = step, onCopyText = onCopyText)
                    }
                }
            }
        }
    }
}

@Composable
fun EnhancedToolCallCard(
    item: AgentTimelineItem.ToolCallItem,
    onCopyText: (String) -> Unit = {}
) {
    var expanded by remember(item.id) { mutableStateOf(item.status == ToolCallStatus.FAILED) }
    val assessment = SideEffectClassifier.classify(item.toolName, "", item.detail)

    val statusColor = when (item.status) {
        ToolCallStatus.RUNNING -> DesktopColors.WarningAmber
        ToolCallStatus.SUCCESS -> DesktopColors.SuccessGreen
        ToolCallStatus.FAILED -> DesktopColors.ErrorRed
    }
    val statusLabel = when (item.status) {
        ToolCallStatus.RUNNING -> "Running"
        ToolCallStatus.SUCCESS -> "Done"
        ToolCallStatus.FAILED -> "Failed"
    }
    val scopeColor = when (assessment.scope) {
        SideEffectScope.READ -> DesktopColors.TextMuted
        SideEffectScope.WRITE_WORKSPACE -> DesktopColors.BrandIndigoLight
        SideEffectScope.EXEC_SHELL -> DesktopColors.WarningAmber
        SideEffectScope.EXTERNAL_NETWORK -> DesktopColors.ErrorRed
    }

    Surface(
        color = if (item.status == ToolCallStatus.FAILED) DesktopColors.ErrorContainer.copy(alpha = 0.45f) else DesktopColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (item.status == ToolCallStatus.FAILED) DesktopColors.ErrorRed.copy(alpha = 0.45f) else DesktopColors.BorderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Tool ${item.toolName} ${statusLabel}"
                if (item.status == ToolCallStatus.FAILED) {
                    liveRegion = LiveRegionMode.Polite
                }
            }
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerHoverIcon(if (item.outputPreview.isNotBlank()) PointerIcon.Hand else PointerIcon.Default)
                    .clickable { if (item.outputPreview.isNotBlank()) expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    when (item.status) {
                        ToolCallStatus.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.8.dp, color = statusColor)
                        ToolCallStatus.SUCCESS -> Icon(Icons.Default.CheckCircle, null, tint = statusColor, modifier = Modifier.size(14.dp))
                        ToolCallStatus.FAILED -> Icon(Icons.Default.ErrorOutline, null, tint = statusColor, modifier = Modifier.size(14.dp))
                    }
                    Text(
                        "\u200E${item.toolName}",
                        color = DesktopColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp
                    )
                    Surface(
                        color = scopeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.dp, scopeColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            "\u200E${assessment.scope.label}",
                            color = scopeColor,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (item.detail.isNotBlank()) {
                        Text(
                            "\u200E${item.detail}",
                            color = DesktopColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "\u200E$statusLabel",
                        color = statusColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (item.outputPreview.isNotBlank()) {
                        Icon(
                            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            if (expanded) "طي المخرجات" else "عرض المخرجات",
                            tint = DesktopColors.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded && item.outputPreview.isNotBlank()) {
                Surface(
                    color = DesktopColors.Background,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("مخرجات الأداة", color = DesktopColors.TextMuted, fontSize = 10.sp)
                            Icon(
                                Icons.Default.ContentCopy,
                                "نسخ المخرجات",
                                tint = DesktopColors.TextMuted,
                                modifier = Modifier
                                    .size(13.dp)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { onCopyText(HarnessSecretRedactor.redact(item.outputPreview)) }
                            )
                        }
                        SelectionContainer {
                            Text(
                                HarnessSecretRedactor.redact(item.outputPreview),
                                color = DesktopColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Operational Status Card:
 * Shows concise operational progress rather than exposing raw private chain-of-thought.
 */
@Composable
fun OperationalStatusCard(item: AgentTimelineItem.ThoughtItem) {
    val summary = item.text
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotBlank() }
        ?.take(120)
        .orEmpty()

    if (summary.isBlank()) return

    Surface(
        color = DesktopColors.Surface.copy(alpha = 0.5f),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Build, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(13.dp))
            Text(
                "حالة التنفيذ: $summary",
                color = DesktopColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
