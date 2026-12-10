package com.buildbox.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

@Composable
fun AgentHarnessScreen(
    session: AgentSession,
    cliStatuses: Map<CliProvider, CliStatus>,
    isDetectingClis: Boolean,
    repos: List<RepoItem>,
    composerText: String,
    onComposerTextChange: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onStopProcess: () -> Unit,
    onResolvePermission: (String, String?) -> Unit,
    onNewSession: () -> Unit,
    onSelectProvider: (CliProvider) -> Unit,
    onSelectModel: (String) -> Unit,
    onSelectPermissionMode: (HarnessPermissionMode) -> Unit,
    onToggleContinueSession: () -> Unit,
    onPickWorkspaceFolder: () -> File?,
    onPickContextFile: () -> File?,
    onSetWorkspacePath: (String) -> Unit,
    onSelectLinkedRepo: (RepoItem?) -> Unit,
    onPushAndBuildLinkedRepo: () -> Unit,
    onPushAndAutoHeal: () -> Unit,
    gitChanges: List<WorkspaceFileChange> = emptyList(),
    onRefreshGitChanges: () -> Unit = {},
    autoHealStatus: AutoHealStatus = AutoHealStatus(),
    traceEvents: List<HarnessTraceEvent> = emptyList(),
    isAuditLogEnabled: Boolean = true,
    onToggleAuditLog: () -> Unit = {},
    onClearTraceEvents: () -> Unit = {},
    onFeedbackMessage: (String, MessageFeedback, String) -> Unit = { _, _, _ -> },
    onRevertFile: (WorkspaceFileChange) -> Unit = {},
    onRevertAllChanges: () -> Unit = {},
    onRecoveryAction: (FailureRecoveryAction) -> Unit = {},
    onEditAndRetryPrompt: (String) -> Unit = {},
    memories: List<HarnessMemoryEntry> = emptyList(),
    isMemoryEnabled: Boolean = true,
    onToggleMemoryEnabled: () -> Unit = {},
    onAddMemory: (String) -> Unit = {},
    onDeleteMemory: (String) -> Unit = {},
    onClearWorkspaceMemories: () -> Unit = {},
    onInspectFileDiff: suspend (WorkspaceFileChange) -> String = { "" },
    onRefreshClis: () -> Unit,
    onOpenCliSettings: () -> Unit,
    onCopyText: (String) -> Unit
) {
    val listState = rememberLazyListState()
    val uiScope = rememberCoroutineScope()
    val showScrollToBottom by remember { derivedStateOf { listState.canScrollForward } }
    var showProviderMenu by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var showPermissionMenu by remember { mutableStateOf(false) }
    var showRepoMenu by remember { mutableStateOf(false) }
    var showChangesDrawer by remember { mutableStateOf(false) }
    var showTraceDrawer by remember { mutableStateOf(false) }
    var showMemoryDrawer by remember { mutableStateOf(false) }
    var showGuideModal by remember { mutableStateOf(false) }
    var previewDiffTarget by remember { mutableStateOf<Pair<WorkspaceFileChange, String>?>(null) }

    val activeStatus = cliStatuses[session.provider]
    val isCliReady = activeStatus?.isInstalled == true
    val availableModels = activeStatus?.models?.takeIf { it.isNotEmpty() } ?: session.provider.suggestedModels

    val groupedEntries = remember(session.items) {
        HarnessTimelineGrouper.group(session.items)
    }
    LaunchedEffect(groupedEntries.size, session.items.lastOrNull()?.let {
        if (it is AgentTimelineItem.AgentMessageItem) it.text.length else 0
    }) {
        if (!showScrollToBottom && groupedEntries.isNotEmpty()) {
            listState.animateScrollToItem(groupedEntries.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DesktopColors.Background)
    ) {
        // 1. Clean Antigravity Context Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Terminal, null, tint = Color(session.provider.accentHex), modifier = Modifier.size(16.dp))
                Text(
                    session.title,
                    color = DesktopColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = if (isCliReady) Color(session.provider.accentHex).copy(alpha = 0.14f) else DesktopColors.ErrorContainer,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isCliReady) Color(session.provider.accentHex).copy(alpha = 0.4f) else DesktopColors.ErrorRed.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isCliReady) DesktopColors.SuccessGreen else DesktopColors.ErrorRed)
                        )
                        Text(
                            "\u200E${session.provider.shortLabel}",
                            color = DesktopColors.TextPrimary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                Surface(
                    color = if (session.transportMode == HarnessTransportMode.ACP_PERSISTENT) DesktopColors.SelectedCardBg else DesktopColors.SurfaceVariant,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        1.dp,
                        if (session.transportMode == HarnessTransportMode.ACP_PERSISTENT) DesktopColors.BrandIndigo.copy(alpha = 0.45f) else DesktopColors.BorderSubtle
                    )
                ) {
                    Text(
                        session.transportMode.label,
                        color = if (session.transportMode == HarnessTransportMode.ACP_PERSISTENT) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (!session.cliSessionId.isNullOrBlank()) {
                    Text(
                        "\u200E#${session.cliSessionId.take(8)}",
                        color = DesktopColors.TextMuted,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (autoHealStatus.isActive) {
                    Surface(
                        color = DesktopColors.SelectedCardBg,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.6.dp, color = DesktopColors.BrandIndigoLight)
                            Text(
                                "Auto-Heal ${autoHealStatus.attempt}/${autoHealStatus.maxAttempts}",
                                color = DesktopColors.BrandIndigoLight,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
                Surface(
                    color = if (showMemoryDrawer) DesktopColors.SelectedCardBg else DesktopColors.SurfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable { showMemoryDrawer = !showMemoryDrawer }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Psychology, null, tint = if (showMemoryDrawer) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary, modifier = Modifier.size(12.dp))
                        Text(
                            "الذاكرة (${memories.size})",
                            color = if (showMemoryDrawer) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                            fontSize = 10.5.sp
                        )
                    }
                }
                Surface(
                    color = DesktopColors.SurfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable { showGuideModal = true }
                ) {
                    Box(modifier = Modifier.padding(5.dp)) {
                        Icon(Icons.Default.HelpOutline, "دليل التحكم الآمن", tint = DesktopColors.TextSecondary, modifier = Modifier.size(14.dp))
                    }
                }
                Surface(
                    color = if (showTraceDrawer) DesktopColors.SelectedCardBg else DesktopColors.SurfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable { showTraceDrawer = !showTraceDrawer }
                ) {
                    Text(
                        "Trace (${traceEvents.size})",
                        color = if (showTraceDrawer) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                if (session.workspacePath.isNotBlank()) {
                    Surface(
                        color = if (showChangesDrawer) DesktopColors.SelectedCardBg else DesktopColors.SurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (gitChanges.isNotEmpty()) DesktopColors.WarningAmber.copy(alpha = 0.5f) else DesktopColors.BorderSubtle),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable {
                                onRefreshGitChanges()
                                showChangesDrawer = !showChangesDrawer
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                "${gitChanges.size} تغييرات",
                                color = if (gitChanges.isNotEmpty()) DesktopColors.WarningAmber else DesktopColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                if (session.workspacePath.isNotBlank() && session.linkedRepoFullName.isNotBlank()) {
                    DesktopOutlinedButton(
                        text = "رفع وبناء",
                        icon = Icons.Default.CloudUpload,
                        enabled = !session.isRunning,
                        onClick = onPushAndBuildLinkedRepo
                    )
                    AnimatedGradientButton(
                        text = "بناء وإصلاح تلقائي",
                        icon = Icons.Default.AutoAwesome,
                        height = 30.dp,
                        enabled = !session.isRunning,
                        onClick = onPushAndAutoHeal
                    )
                }
                DesktopOutlinedButton(
                    text = "جلسة جديدة",
                    icon = Icons.Default.Add,
                    onClick = onNewSession
                )
                DesktopOutlinedButton(
                    text = "إعدادات CLI",
                    icon = Icons.Default.Settings,
                    onClick = onOpenCliSettings
                )
            }
        }

        HorizontalDivider(color = DesktopColors.BorderSubtle, thickness = 1.dp)

        AnimatedVisibility(visible = showChangesDrawer && session.workspacePath.isNotBlank()) {
            Surface(
                color = DesktopColors.Surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (gitChanges.isEmpty()) "لا توجد تعديلات غير مرفوعة (Clean Working Tree)" else "الملفات المعدلة في مساحة العمل (${gitChanges.size})",
                            color = DesktopColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (gitChanges.isNotEmpty() && !session.isRunning) {
                                Text(
                                    "تراجع عن الكل",
                                    color = DesktopColors.ErrorRed,
                                    fontSize = 11.sp,
                                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).clickable { onRevertAllChanges() }
                                )
                            }
                            Text(
                                "تحديث",
                                color = DesktopColors.BrandIndigoLight,
                                fontSize = 11.sp,
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).clickable { onRefreshGitChanges() }
                            )
                        }
                    }
                    if (gitChanges.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            gitChanges.take(16).forEach { ch ->
                                val badgeColor = when (ch.statusCode) {
                                    "M" -> DesktopColors.WarningAmber
                                    "A", "??" -> DesktopColors.SuccessGreen
                                    "D" -> DesktopColors.ErrorRed
                                    else -> DesktopColors.BrandIndigoLight
                                }
                                Surface(
                                    color = DesktopColors.SurfaceVariant,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable {
                                            val prefix = if (composerText.isBlank()) "" else "$composerText "
                                            onComposerTextChange("${prefix}@${ch.path} ")
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(ch.statusCode, color = badgeColor, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text("\u200E${ch.path}", color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                                        Icon(
                                            Icons.Default.Visibility,
                                            "معاينة الفروقات",
                                            tint = DesktopColors.BrandIndigoLight,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .pointerHoverIcon(PointerIcon.Hand)
                                                .clickable {
                                                    uiScope.launch {
                                                        val diff = onInspectFileDiff(ch)
                                                        previewDiffTarget = ch to diff
                                                    }
                                                }
                                        )
                                        if (!session.isRunning) {
                                            Icon(
                                                Icons.Default.Undo,
                                                "تراجع عن الملف",
                                                tint = DesktopColors.TextMuted,
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .pointerHoverIcon(PointerIcon.Hand)
                                                    .clickable { onRevertFile(ch) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = DesktopColors.BorderSubtle, thickness = 1.dp)
                }
            }
        }

        AnimatedVisibility(visible = showMemoryDrawer) {
            HarnessMemoryDrawer(
                memories = memories,
                isMemoryEnabled = isMemoryEnabled,
                workspacePath = session.workspacePath,
                onToggleMemoryEnabled = onToggleMemoryEnabled,
                onAddMemory = onAddMemory,
                onDeleteMemory = onDeleteMemory,
                onClearWorkspaceMemories = onClearWorkspaceMemories
            )
        }

        AnimatedVisibility(visible = showTraceDrawer) {
            Surface(
                color = DesktopColors.Surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "سجل التتبع والتدقيق (Observability & Audit Log)",
                            color = DesktopColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = if (isAuditLogEnabled) DesktopColors.SuccessContainer.copy(alpha = 0.6f) else DesktopColors.SurfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (isAuditLogEnabled) DesktopColors.SuccessGreen.copy(alpha = 0.4f) else DesktopColors.BorderSubtle),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { onToggleAuditLog() }
                            ) {
                                Text(
                                    if (isAuditLogEnabled) "التسجيل المحلي: مفعّل" else "التسجيل المحلي: متوقف",
                                    color = if (isAuditLogEnabled) DesktopColors.SuccessGreen else DesktopColors.TextMuted,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            if (traceEvents.isNotEmpty()) {
                                Text(
                                    "نسخ",
                                    color = DesktopColors.BrandIndigoLight,
                                    fontSize = 11.sp,
                                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).clickable {
                                        val dump = traceEvents.joinToString("\n") {
                                            "[${it.timestamp}] ${it.provider}/${it.transport} ${it.eventType}: ${it.detail}" +
                                                (it.durationMs?.let { d -> " (${d}ms)" } ?: "")
                                        }
                                        onCopyText(dump)
                                    }
                                )
                                Text(
                                    "مسح",
                                    color = DesktopColors.TextMuted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).clickable { onClearTraceEvents() }
                                )
                            }
                        }
                    }
                    if (traceEvents.isEmpty()) {
                        Text("لا توجد أحداث مسجلة بعد.", color = DesktopColors.TextMuted, fontSize = 11.sp)
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 130.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            traceEvents.takeLast(8).reversed().forEach { ev ->
                                val lvlColor = when (ev.level) {
                                    TraceLevel.SUCCESS -> DesktopColors.SuccessGreen
                                    TraceLevel.WARN -> DesktopColors.WarningAmber
                                    TraceLevel.ERROR -> DesktopColors.ErrorRed
                                    TraceLevel.INFO -> DesktopColors.BrandIndigoLight
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("\u200E${ev.eventType}", color = lvlColor, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text("\u200E${ev.detail}", color = DesktopColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (ev.durationMs != null) {
                                        Text("\u200E${ev.durationMs}ms", color = DesktopColors.TextMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = DesktopColors.BorderSubtle, thickness = 1.dp)
                }
            }
        }

        // 2. Center Timeline / Empty Hero
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (session.items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 680.dp)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    BuildBoxLogoTile(size = 46.dp, cornerRadius = 12.dp, useMonogram = false)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "وكيل BuildBox الذكي (Native CLI Harness)",
                            color = DesktopColors.TextPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "شغّل Antigravity CLI و Codex CLI و OpenCode CLI مباشرة على مجلد مشروعك في ويندوز مع البث الحي للخطوات والربط التلقائي مع GitHub Actions.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 13.sp
                        )
                        Surface(
                            color = DesktopColors.SurfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DesktopColors.BorderSubtle)
                        ) {
                            Text(
                                "معايرة التحكم: وضع Safe للاستكشاف فقط، وضع Ask للموافقة قبل أي تعديل، وزر التراجع متاح دائماً لأي ملف معدّل.",
                                color = DesktopColors.TextMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Live CLI Providers Status Strip
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CliProvider.entries.forEach { prov ->
                            val st = cliStatuses[prov]
                            val installed = st?.isInstalled == true
                            val selected = session.provider == prov
                            Surface(
                                color = if (selected) DesktopColors.SelectedCardBg else DesktopColors.Surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) Color(prov.accentHex) else DesktopColors.Border
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { onSelectProvider(prov) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (installed) DesktopColors.SuccessGreen else DesktopColors.ErrorRed)
                                    )
                                    Column {
                                        Text(prov.shortLabel, color = DesktopColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            if (installed) (st?.version?.take(18) ?: "مثبّت") else "غير مثبّت",
                                            color = if (installed) DesktopColors.TextSecondary else DesktopColors.ErrorRed,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = DesktopColors.SurfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DesktopColors.Border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable(enabled = !isDetectingClis) { onRefreshClis() }
                        ) {
                            Box(modifier = Modifier.padding(10.dp)) {
                                if (isDetectingClis) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = DesktopColors.BrandIndigoLight)
                                } else {
                                    Icon(Icons.Default.Refresh, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Quick Prompt Starter Chips
                    val quickPrompts = listOf(
                        "افحص المشروع واكتشف سبب أي أخطاء بناء محتملة واقترح الإصلاح" to Icons.Default.Build,
                        "لخّص بنية الملفات والتقنيات المستخدمة في هذا المجلد" to Icons.Default.AutoAwesome,
                        "راجع ملفات GitHub Actions (.github/workflows) وتأكد من جاهزيتها" to Icons.Default.Terminal,
                        "أضف اختبارات وحدة أو حسّن معالجة الأخطاء في المشروع" to Icons.Default.Security
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickPrompts.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { (promptText, icon) ->
                                    Surface(
                                        color = DesktopColors.Surface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, DesktopColors.Border),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .clickable { onComposerTextChange(promptText) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(icon, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(15.dp))
                                            Text(promptText, color = DesktopColors.TextSecondary, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(Modifier.height(8.dp)) }
                    items(
                        items = groupedEntries,
                        key = { it.key },
                        contentType = { entry ->
                            when (entry) {
                                is GroupedTimelineEntry.ActivityGroup -> "activity_group"
                                is GroupedTimelineEntry.SingleItem -> entry.item::class.simpleName ?: "item"
                            }
                        }
                    ) { entry ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()) {
                                when (entry) {
                                    is GroupedTimelineEntry.ActivityGroup -> ActivityGroupCard(
                                        group = entry,
                                        onCopyText = onCopyText
                                    )
                                    is GroupedTimelineEntry.SingleItem -> when (val item = entry.item) {
                                        is AgentTimelineItem.UserPromptItem -> UserPromptCard(item, onEditAndRetryPrompt)
                                        is AgentTimelineItem.ThoughtItem -> OperationalStatusCard(item)
                                        is AgentTimelineItem.ToolCallItem -> EnhancedToolCallCard(item, onCopyText = onCopyText)
                                        is AgentTimelineItem.AgentMessageItem -> AgentMessageCard(
                                            item = item,
                                            transportMode = session.transportMode,
                                            onCopyText = onCopyText,
                                            onFeedback = onFeedbackMessage,
                                            onRetryLast = { onRecoveryAction(FailureRecoveryAction.RETRY_LAST) },
                                            onNewSession = onNewSession
                                        )
                                        is AgentTimelineItem.SystemNoticeItem -> SystemNoticeCard(item, onRecoveryAction)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(10.dp)) }
                }

                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(listState),
                    style = desktopScrollbarStyle(),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 8.dp, horizontal = 4.dp)
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToBottom,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                ) {
                    Surface(
                        color = DesktopColors.SurfaceVariant,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, DesktopColors.BrandIndigo.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable {
                                uiScope.launch {
                                    if (groupedEntries.isNotEmpty()) {
                                        listState.animateScrollToItem(groupedEntries.lastIndex)
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(14.dp))
                            Text("الانتقال للأسفل", color = DesktopColors.TextPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 2b. Interactive ACP Concrete Permission Approval Card + Mid-Run Steerable Bar
        session.pendingPermission?.let { perm ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                ConcreteApprovalCard(
                    perm = perm,
                    onResolvePermission = onResolvePermission
                )
            }
        }
        if (session.isRunning) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                val queueSnap by HarnessEventQueue.snapshot.collectAsState()
                SteerableRunBar(
                    hasDraftText = composerText.isNotBlank(),
                    pendingQueueCount = queueSnap.pendingCount,
                    queuedTasks = queueSnap.pendingTasks,
                    onMoveQueueTaskUp = { HarnessEventQueue.moveTaskUp(it) },
                    onRemoveQueueTask = { HarnessEventQueue.removeTask(it) },
                    onAction = { action ->
                        val draft = composerText.trim()
                        when (action) {
                            SteeredPromptAction.QUEUE -> {
                                if (draft.isNotEmpty()) {
                                    HarnessEventQueue.enqueue(HarnessTaskPriority.URGENT_USER, draft)
                                    onComposerTextChange("")
                                }
                            }
                            SteeredPromptAction.STEER -> {
                                if (draft.isNotEmpty()) {
                                    HarnessEventQueue.enqueue(HarnessTaskPriority.URGENT_USER, "[STEER] $draft")
                                    onComposerTextChange("")
                                }
                            }
                            SteeredPromptAction.STOP_AND_SEND -> {
                                onStopProcess()
                                if (draft.isNotEmpty()) {
                                    onSendPrompt(draft)
                                }
                            }
                        }
                    }
                )
            }
        }

        if (gitChanges.isNotEmpty() && !showChangesDrawer) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                HarnessPendingEditsBar(
                    changesCount = gitChanges.size,
                    isRunning = session.isRunning,
                    onReviewChanges = {
                        onRefreshGitChanges()
                        showChangesDrawer = true
                    },
                    onRevertAll = onRevertAllChanges
                )
            }
        }

        // 2c. Slash Commands Palette when typing '/'
        val trimmedCmd = composerText.trimStart()
        val slashCommands = listOf(
            Triple("/fix", "فحص أخطاء البناء والترجمة في المشروع وإصلاحها مباشرة", "افحص أخطاء البناء (Compilation / Gradle) في المشروع وأصلحها بالكامل ثم تحقق من النتيجة."),
            Triple("/review", "مراجعة جودة الكود واكتشاف المشاكل المحتملة", "راجع ملفات المشروع وحدد أي أخطاء منطقية أو تحسينات مطلوبة مع تنفيذ الإصلاحات الآمنة."),
            Triple("/workflow", "فحص وإصلاح ملفات GitHub Actions Workflows", "راجع ملفات .github/workflows وتأكد من صحة أوامر البناء والـ JDK وإصدارات الإضافات."),
            Triple("/tests", "إضافة اختبارات وحدة (Unit Tests) للمكونات الرئيسية", "أضف اختبارات وحدة نظيفة وشاملة لأهم الوظائف في المشروع وتحقق من تشغيلها."),
            Triple("/new", "بدء جلسة وكيل جديدة ونظيفة", "__NEW_SESSION__")
        ).filter { trimmedCmd.startsWith("/") && it.first.startsWith(trimmedCmd.takeWhile { ch -> !ch.isWhitespace() }, ignoreCase = true) }

        AnimatedVisibility(visible = slashCommands.isNotEmpty() && !session.isRunning) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = DesktopColors.SurfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, DesktopColors.Border),
                    modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        slashCommands.forEach { (cmd, desc, expansion) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable {
                                        if (expansion == "__NEW_SESSION__") {
                                            onComposerTextChange("")
                                            onNewSession()
                                        } else {
                                            onComposerTextChange(expansion)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(desc, color = DesktopColors.TextPrimary, fontSize = 12.sp)
                                Text("\u200E$cmd", color = DesktopColors.BrandIndigoLight, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // 3. Antigravity Unified Floating Bottom Composer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = DesktopColors.ComposerSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    1.dp,
                    if (session.isRunning) Color(session.provider.accentHex).copy(alpha = 0.55f) else DesktopColors.Border
                ),
                modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Top Context Strip inside composer: Workspace Folder + Linked GitHub Repo + Continue Session
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Local Workspace Folder Selector
                        Surface(
                            color = DesktopColors.SurfaceVariant.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable {
                                    onPickWorkspaceFolder()?.let { dir ->
                                        onSetWorkspacePath(dir.absolutePath)
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.FolderOpen, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(13.dp))
                                Text(
                                    text = if (session.workspacePath.isBlank()) "اختر مجلد المشروع المحلي" else File(session.workspacePath).name,
                                    color = DesktopColors.TextPrimary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Linked GitHub Repo Dropdown
                        Box {
                            Surface(
                                color = DesktopColors.SurfaceVariant.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { showRepoMenu = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.CloudUpload, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = if (session.linkedRepoFullName.isBlank()) "ربط بمستودع GitHub" else "\u200E${session.linkedRepoFullName}",
                                        color = DesktopColors.TextSecondary,
                                        fontSize = 11.5.sp,
                                        fontFamily = if (session.linkedRepoFullName.isBlank()) FontFamily.Default else FontFamily.Monospace,
                                        maxLines = 1
                                    )
                                    Icon(Icons.Default.KeyboardArrowDown, null, tint = DesktopColors.TextMuted, modifier = Modifier.size(14.dp))
                                }
                            }
                            DropdownMenu(
                                expanded = showRepoMenu,
                                onDismissRequest = { showRepoMenu = false },
                                modifier = Modifier.background(DesktopColors.SurfaceVariant)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("بدون مستودع مرتبط", color = DesktopColors.TextSecondary, fontSize = 12.sp) },
                                    onClick = {
                                        onSelectLinkedRepo(null)
                                        showRepoMenu = false
                                    }
                                )
                                repos.take(15).forEach { repo ->
                                    DropdownMenuItem(
                                        text = { Text("\u200E${repo.fullName}", color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                                        onClick = {
                                            onSelectLinkedRepo(repo)
                                            showRepoMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        // Attach File Context (@file)
                        Surface(
                            color = DesktopColors.SurfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable {
                                    onPickContextFile()?.let { file ->
                                        val rel = if (session.workspacePath.isNotBlank()) {
                                            runCatching {
                                                File(session.workspacePath).toPath().relativize(file.toPath()).toString().replace('\\', '/')
                                            }.getOrDefault(file.name)
                                        } else {
                                            file.absolutePath
                                        }
                                        val sep = if (composerText.isBlank() || composerText.endsWith(" ")) "" else " "
                                        onComposerTextChange("$composerText$sep@$rel ")
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Add, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(13.dp))
                                Text("إرفاق ملف", color = DesktopColors.TextSecondary, fontSize = 11.sp)
                            }
                        }

                        // Continue Session Toggle
                        Surface(
                            color = if (session.continueSession) DesktopColors.SelectedCardBg else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (session.continueSession) DesktopColors.BrandIndigo.copy(alpha = 0.5f) else DesktopColors.BorderSubtle
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable { onToggleContinueSession() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.History,
                                    null,
                                    tint = if (session.continueSession) DesktopColors.BrandIndigoLight else DesktopColors.TextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    "متابعة السياق",
                                    color = if (session.continueSession) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    // Multi-line Prompt Input
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp, max = 140.dp)
                    ) {
                        if (composerText.isEmpty()) {
                            Text(
                                text = "اكتب مهمتك للوكيل (${session.provider.shortLabel})... Enter للإرسال، Shift+Enter لسطر جديد",
                                color = DesktopColors.TextMuted,
                                fontSize = 13.5.sp
                            )
                        }
                        BasicTextField(
                            value = composerText,
                            onValueChange = {
                                HarnessEventQueue.markUserTyping(it.isNotBlank())
                                onComposerTextChange(it)
                            },
                            textStyle = TextStyle(
                                color = DesktopColors.TextPrimary,
                                fontSize = 13.5.sp
                            ),
                            cursorBrush = SolidColor(DesktopColors.BrandIndigoLight),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Enter && !ev.isShiftPressed) {
                                        if (!session.isRunning && composerText.isNotBlank()) {
                                            onSendPrompt(composerText.trim())
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                }
                        )
                    }

                    // Bottom Controls Strip inside composer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // CLI Provider Selector
                            Box {
                                Surface(
                                    color = DesktopColors.SurfaceVariant,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, Color(session.provider.accentHex).copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { showProviderMenu = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (isCliReady) DesktopColors.SuccessGreen else DesktopColors.ErrorRed)
                                        )
                                        Text(session.provider.shortLabel, color = DesktopColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                        Icon(Icons.Default.KeyboardArrowDown, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(14.dp))
                                    }
                                }
                                DropdownMenu(
                                    expanded = showProviderMenu,
                                    onDismissRequest = { showProviderMenu = false },
                                    modifier = Modifier.background(DesktopColors.SurfaceVariant)
                                ) {
                                    CliProvider.entries.forEach { prov ->
                                        val st = cliStatuses[prov]
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(if (st?.isInstalled == true) DesktopColors.SuccessGreen else DesktopColors.ErrorRed)
                                                    )
                                                    Column {
                                                        Text(prov.displayName, color = DesktopColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                        Text(
                                                            if (st?.isInstalled == true) st.version else "غير مثبّت (${prov.binaryName})",
                                                            color = DesktopColors.TextSecondary,
                                                            fontSize = 10.sp
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                onSelectProvider(prov)
                                                showProviderMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Model Selector
                            Box {
                                Surface(
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { showModelMenu = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            "\u200E${session.model.ifBlank { "auto" }}",
                                            color = DesktopColors.TextSecondary,
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Icon(Icons.Default.KeyboardArrowDown, null, tint = DesktopColors.TextMuted, modifier = Modifier.size(14.dp))
                                    }
                                }
                                DropdownMenu(
                                    expanded = showModelMenu,
                                    onDismissRequest = { showModelMenu = false },
                                    modifier = Modifier.background(DesktopColors.SurfaceVariant)
                                ) {
                                    availableModels.forEach { m ->
                                        DropdownMenuItem(
                                            text = { Text("\u200E$m", color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                                            onClick = {
                                                onSelectModel(m)
                                                showModelMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Permission Mode Selector
                            Box {
                                val permColor = when (session.permissionMode) {
                                    HarnessPermissionMode.SAFE_READ_ONLY -> DesktopColors.SuccessGreen
                                    HarnessPermissionMode.WORKSPACE_AUTO -> DesktopColors.BrandIndigoLight
                                    HarnessPermissionMode.FULL_BYPASS -> DesktopColors.WarningAmber
                                }
                                Surface(
                                    color = permColor.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, permColor.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { showPermissionMenu = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Default.Security, null, tint = permColor, modifier = Modifier.size(12.dp))
                                        Text(session.permissionMode.shortTitle, color = permColor, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                        Icon(Icons.Default.KeyboardArrowDown, null, tint = permColor, modifier = Modifier.size(14.dp))
                                    }
                                }
                                DropdownMenu(
                                    expanded = showPermissionMenu,
                                    onDismissRequest = { showPermissionMenu = false },
                                    modifier = Modifier.background(DesktopColors.SurfaceVariant)
                                ) {
                                    HarnessPermissionMode.entries.forEach { mode ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(mode.title, color = DesktopColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                    Text(mode.subtitle, color = DesktopColors.TextSecondary, fontSize = 10.sp)
                                                }
                                            },
                                            onClick = {
                                                onSelectPermissionMode(mode)
                                                showPermissionMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Send / Stop Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (session.totalTokensText.isNotBlank()) {
                                Text(
                                    "\u200E${session.totalTokensText}",
                                    color = DesktopColors.TextMuted,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            if (session.isRunning) {
                                Surface(
                                    color = DesktopColors.ErrorRed,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { onStopProcess() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Stop, "إيقاف", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                            } else {
                                val canSend = composerText.isNotBlank()
                                Surface(
                                    color = if (canSend) DesktopColors.Primary else DesktopColors.SurfaceVariant,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .pointerHoverIcon(if (canSend) PointerIcon.Hand else PointerIcon.Default)
                                        .clickable(enabled = canSend) {
                                            onSendPrompt(composerText.trim())
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.ArrowUpward,
                                            "إرسال",
                                            tint = if (canSend) DesktopColors.OnPrimary else DesktopColors.TextMuted,
                                            modifier = Modifier.size(17.dp)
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

    if (showGuideModal) {
        HarnessCapabilitiesGuideModal(onDismiss = { showGuideModal = false })
    }
    previewDiffTarget?.let { (chg, diff) ->
        HarnessDiffPreviewDialog(
            fileChange = chg,
            diffText = diff,
            onRevert = { onRevertFile(chg) },
            onAttachComment = { commentNote ->
                val prefix = if (composerText.isBlank()) "" else "\n"
                onComposerTextChange(composerText + prefix + "@diff(${chg.path}): $commentNote")
            },
            onDismiss = { previewDiffTarget = null }
        )
    }
}

@Composable
private fun UserPromptCard(
    item: AgentTimelineItem.UserPromptItem,
    onEditAndRetry: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        Surface(
            color = DesktopColors.SurfaceVariant,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            modifier = Modifier.widthIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SelectionContainer {
                    Text(item.text, color = DesktopColors.TextPrimary, fontSize = 13.5.sp)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "\u200E${item.provider.shortLabel}",
                        color = Color(item.provider.accentHex),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    if (item.workspacePath.isNotBlank()) {
                        Text(
                            "\u200E${File(item.workspacePath).name}",
                            color = DesktopColors.TextMuted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Icon(
                        Icons.Default.Edit,
                        "تعديل وإعادة الإرسال",
                        tint = DesktopColors.TextMuted,
                        modifier = Modifier
                            .size(13.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable { onEditAndRetry(item.text) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolCallTimelineCard(item: AgentTimelineItem.ToolCallItem) {
    var expanded by remember { mutableStateOf(false) }
    val (statusColor, statusIcon) = when (item.status) {
        ToolCallStatus.RUNNING -> DesktopColors.WarningAmber to null
        ToolCallStatus.SUCCESS -> DesktopColors.SuccessGreen to Icons.Default.CheckCircle
        ToolCallStatus.FAILED -> DesktopColors.ErrorRed to Icons.Default.Cancel
    }

    Surface(
        color = DesktopColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable { if (item.outputPreview.isNotBlank()) expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (statusIcon == null) {
                        CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.8.dp, color = statusColor)
                    } else {
                        Icon(statusIcon, null, tint = statusColor, modifier = Modifier.size(14.dp))
                    }
                    Text(
                        "\u200E${item.toolName}",
                        color = DesktopColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp
                    )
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
                if (item.outputPreview.isNotBlank()) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        null,
                        tint = DesktopColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded && item.outputPreview.isNotBlank()) {
                Surface(
                    color = DesktopColors.Background,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) {
                    SelectionContainer {
                        Text(
                            item.outputPreview,
                            color = DesktopColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AgentMessageCard(
    item: AgentTimelineItem.AgentMessageItem,
    transportMode: HarnessTransportMode,
    onCopyText: (String) -> Unit,
    onFeedback: (String, MessageFeedback, String) -> Unit,
    onRetryLast: () -> Unit,
    onNewSession: () -> Unit
) {
    ContextMenuArea(
        items = {
            listOf(
                ContextMenuItem("نسخ الرد") { onCopyText(item.text) },
                ContextMenuItem("إعادة المحاولة") { onRetryLast() },
                ContextMenuItem("جلسة جديدة") { onNewSession() }
            )
        }
    ) {
        Surface(
            color = DesktopColors.Surface.copy(alpha = 0.72f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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
                        if (item.isStreaming) {
                            PulsingStatusDot(Color(item.provider.accentHex), size = 7.dp)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(item.provider.accentHex))
                            )
                        }
                        Text(
                            "\u200E${item.provider.shortLabel}",
                            color = DesktopColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        if (item.model.isNotBlank() && item.model != "auto") {
                            Text(
                                "\u200E· ${item.model}",
                                color = DesktopColors.TextMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp
                            )
                        }
                        if (!item.isStreaming && item.text.isNotBlank()) {
                            Surface(
                                color = DesktopColors.SurfaceVariant,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, DesktopColors.BorderSubtle)
                            ) {
                                Text(
                                    if (item.sources.isNotEmpty()) "مستند على ${item.sources.size} أدوات/ملفات" else if (transportMode == HarnessTransportMode.ACP_PERSISTENT) "بث ACP" else "بث JSON",
                                    color = DesktopColors.TextMuted,
                                    fontSize = 9.5.sp,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (item.text.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!item.isStreaming) {
                                Icon(
                                    Icons.Default.ThumbUp,
                                    "مفيد",
                                    tint = if (item.feedback == MessageFeedback.HELPFUL) DesktopColors.SuccessGreen else DesktopColors.TextMuted,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { onFeedback(item.id, MessageFeedback.HELPFUL, "helpful") }
                                )
                                Icon(
                                    Icons.Default.ThumbDown,
                                    "يحتاج تحسين",
                                    tint = if (item.feedback == MessageFeedback.NEEDS_WORK) DesktopColors.WarningAmber else DesktopColors.TextMuted,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { onFeedback(item.id, MessageFeedback.NEEDS_WORK, "needs_work") }
                                )
                            }
                            Icon(
                                Icons.Default.ContentCopy,
                                "نسخ الرد",
                                tint = DesktopColors.TextMuted,
                                modifier = Modifier
                                    .size(15.dp)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { onCopyText(item.text) }
                            )
                        }
                    }
                }

                HarnessMarkdownText(
                    markdown = item.text,
                    isStreaming = item.isStreaming,
                    onCopyCode = onCopyText
                )

                if (item.sources.isNotEmpty() && !item.isStreaming) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item.sources.take(8).forEach { src ->
                            Surface(
                                color = DesktopColors.Background,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, DesktopColors.BorderSubtle)
                            ) {
                                Text(
                                    "\u200E$src",
                                    color = DesktopColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                if (item.feedback != MessageFeedback.NONE) {
                    Text(
                        "تم حفظ تقييمك محلياً — سيساعد ذلك في تحسين توجيهات الوكيل.",
                        color = DesktopColors.TextMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemNoticeCard(
    item: AgentTimelineItem.SystemNoticeItem,
    onRecoveryAction: (FailureRecoveryAction) -> Unit
) {
    Surface(
        color = if (item.isError) DesktopColors.ErrorContainer else DesktopColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (item.isError) DesktopColors.ErrorRed.copy(alpha = 0.45f) else DesktopColors.Border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                item.title,
                color = if (item.isError) DesktopColors.ErrorRed else DesktopColors.BrandIndigoLight,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
            if (item.detail.isNotBlank()) {
                SelectionContainer {
                    Text(
                        item.detail,
                        color = DesktopColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            if (item.nextStepHint.isNotBlank()) {
                Text(
                    item.nextStepHint,
                    color = DesktopColors.TextPrimary,
                    fontSize = 11.5.sp
                )
            }
            if (item.recoveryAction != FailureRecoveryAction.NONE) {
                val actionLabel = when (item.recoveryAction) {
                    FailureRecoveryAction.RETRY_LAST -> "إعادة المحاولة"
                    FailureRecoveryAction.SWITCH_SAFE_MODE -> "التبديل إلى Safe Mode"
                    FailureRecoveryAction.OPEN_CLI_SETTINGS -> "فتح إعدادات CLI"
                    FailureRecoveryAction.NONE -> ""
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DesktopOutlinedButton(
                        text = actionLabel,
                        icon = Icons.Default.Refresh,
                        onClick = { onRecoveryAction(item.recoveryAction) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ThoughtTimelineCard(item: AgentTimelineItem.ThoughtItem) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = DesktopColors.Surface.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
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
                    Icon(Icons.Default.AutoAwesome, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(14.dp))
                    Text("سلسلة التفكير (Reasoning)", color = DesktopColors.TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    null,
                    tint = DesktopColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                SelectionContainer {
                    Text(
                        item.text,
                        color = DesktopColors.TextSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}
