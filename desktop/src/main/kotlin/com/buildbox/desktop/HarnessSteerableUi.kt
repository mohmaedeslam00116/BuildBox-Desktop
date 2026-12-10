package com.buildbox.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Modular Steerable Agent UI Components:
 * - ConcreteApprovalCard (target, args, side-effect scope, reversibility)
 * - SteerableRunBar (Queue / Steer / Stop & Send mid-run controls)
 */
@Composable
fun ConcreteApprovalCard(
    perm: PendingPermissionRequest,
    onResolvePermission: (String, String?) -> Unit
) {
    val assessment = SideEffectClassifier.classify(perm.toolTitle, perm.toolKind, perm.detail)
    val scopeColor = when (assessment.scope) {
        SideEffectScope.READ -> DesktopColors.SuccessGreen
        SideEffectScope.WRITE_WORKSPACE -> DesktopColors.BrandIndigoLight
        SideEffectScope.EXEC_SHELL -> DesktopColors.WarningAmber
        SideEffectScope.EXTERNAL_NETWORK -> DesktopColors.ErrorRed
    }

    Surface(
        color = DesktopColors.WarningContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, DesktopColors.WarningAmber.copy(alpha = 0.6f)),
        modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Security, null, tint = DesktopColors.WarningAmber, modifier = Modifier.size(16.dp))
                    Text(
                        "طلب موافقة تفاعلية (ACP): ${perm.toolTitle}",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ApprovalBadgeChip(label = assessment.scope.label, color = scopeColor)
                    ApprovalBadgeChip(
                        label = assessment.reversibility.label,
                        color = if (assessment.reversibility == ReversibilityKind.IRREVERSIBLE) {
                            DesktopColors.ErrorRed
                        } else {
                            DesktopColors.TextSecondary
                        }
                    )
                }
            }

            if (assessment.target.isNotBlank()) {
                Text(
                    "\u200ETarget: ${assessment.target}",
                    color = DesktopColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (perm.detail.isNotBlank()) {
                Surface(
                    color = DesktopColors.Background.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "\u200E${perm.detail}",
                        color = DesktopColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                perm.options.forEach { opt ->
                    val isReject = opt.kind.contains("reject", ignoreCase = true)
                    if (isReject) {
                        DesktopOutlinedButton(
                            text = opt.name,
                            icon = Icons.Default.Cancel,
                            onClick = { onResolvePermission(perm.requestId, opt.optionId) }
                        )
                    } else {
                        AnimatedGradientButton(
                            text = opt.name,
                            icon = Icons.Default.CheckCircle,
                            height = 32.dp,
                            onClick = { onResolvePermission(perm.requestId, opt.optionId) }
                        )
                    }
                }
                if (perm.options.none { it.kind.contains("reject", true) }) {
                    DesktopOutlinedButton(
                        text = "رفض / إلغاء",
                        icon = Icons.Default.Cancel,
                        onClick = { onResolvePermission(perm.requestId, null) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ApprovalBadgeChip(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = "\u200E$label",
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun SteerableRunBar(
    hasDraftText: Boolean,
    pendingQueueCount: Int,
    queuedTasks: List<QueuedHarnessTask> = emptyList(),
    onMoveQueueTaskUp: (Long) -> Unit = {},
    onRemoveQueueTask: (Long) -> Unit = {},
    onAction: (SteeredPromptAction) -> Unit
) {
    Surface(
        color = DesktopColors.SurfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
        modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "الجولة قيد التنفيذ — الإيقاف لا يلغي التعديلات المكتملة",
                        color = DesktopColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (pendingQueueCount > 0) {
                        Text(
                            "في قائمة الانتظار: $pendingQueueCount رسالة",
                            color = DesktopColors.BrandIndigoLight,
                            fontSize = 10.sp
                        )
                    }
                }
                if (hasDraftText) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SteerActionPill(
                            label = "إضافة للطابور",
                            icon = Icons.Default.PlaylistAdd,
                            accent = DesktopColors.BrandIndigoLight,
                            onClick = { onAction(SteeredPromptAction.QUEUE) }
                        )
                        SteerActionPill(
                            label = "توجيه",
                            icon = Icons.Default.Directions,
                            accent = DesktopColors.WarningAmber,
                            onClick = { onAction(SteeredPromptAction.STEER) }
                        )
                        SteerActionPill(
                            label = "إيقاف وإرسال",
                            icon = Icons.Default.Stop,
                            accent = DesktopColors.ErrorRed,
                            onClick = { onAction(SteeredPromptAction.STOP_AND_SEND) }
                        )
                    }
                }
            }
            if (queuedTasks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    queuedTasks.forEachIndexed { idx, task ->
                        Surface(
                            color = DesktopColors.Background.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${idx + 1}. ${task.title}",
                                    color = DesktopColors.TextPrimary,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (idx > 0) {
                                        Icon(
                                            Icons.Default.ArrowUpward,
                                            "تقديم",
                                            tint = DesktopColors.BrandIndigoLight,
                                            modifier = Modifier
                                                .size(13.dp)
                                                .pointerHoverIcon(PointerIcon.Hand)
                                                .clickable { onMoveQueueTaskUp(task.id) }
                                        )
                                    }
                                    Icon(
                                        Icons.Default.Close,
                                        "حذف من الطابور",
                                        tint = DesktopColors.TextMuted,
                                        modifier = Modifier
                                            .size(13.dp)
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .clickable { onRemoveQueueTask(task.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SteerActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(13.dp))
            Text(label, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
