package com.buildbox.desktop

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.awt.dnd.DropTargetEvent
import java.io.File
import java.net.URI
import javax.swing.JFileChooser
import javax.swing.UIManager
import javax.swing.filechooser.FileNameExtensionFilter

fun main() = application {
    try {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    } catch (_: Exception) {
    }

    val startupConfig = remember { GitHubDesktopClient().loadConfig() }
    val windowState = rememberWindowState(
        size = DpSize(startupConfig.windowWidth.dp, startupConfig.windowHeight.dp),
        position = if (startupConfig.windowX >= 0 && startupConfig.windowY >= 0) {
            WindowPosition(startupConfig.windowX.dp, startupConfig.windowY.dp)
        } else {
            WindowPosition(Alignment.Center)
        }
    )
    LaunchedEffect(windowState.size, windowState.position) {
        delay(500L)
        val w = windowState.size.width.value.toInt().coerceIn(1060, 3840)
        val h = windowState.size.height.value.toInt().coerceIn(680, 2160)
        val pos = windowState.position
        val latest = GitHubDesktopClient().loadConfig()
        val nextX = if (pos is WindowPosition.Absolute) pos.x.value.toInt() else latest.windowX
        val nextY = if (pos is WindowPosition.Absolute) pos.y.value.toInt() else latest.windowY
        if (latest.windowWidth != w || latest.windowHeight != h || latest.windowX != nextX || latest.windowY != nextY) {
            GitHubDesktopClient().saveConfig(
                latest.copy(windowWidth = w, windowHeight = h, windowX = nextX, windowY = nextY)
            )
        }
    }

    val logoBitmap = remember { loadBuildBoxLogo() }
    val logoPainter = remember(logoBitmap) { logoBitmap?.let { BitmapPainter(it) } }

    var isDraggingFileOverWindow by remember { mutableStateOf(false) }
    var droppedProjectFile by remember { mutableStateOf<File?>(null) }
    var showCommandPaletteTrigger by remember { mutableStateOf(0) }
    var tabShortcutTrigger by remember { mutableStateOf<Pair<DesktopTab, Int>?>(null) }
    var escapeTrigger by remember { mutableStateOf(0) }

    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "BuildBox Desktop — مصنع التطبيقات والمواقع",
        icon = logoPainter,
        undecorated = true,
        transparent = true,
        onPreviewKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown) {
                when {
                    event.isCtrlPressed && event.key == Key.K -> {
                        showCommandPaletteTrigger++
                        true
                    }
                    event.isCtrlPressed && event.key == Key.One -> {
                        tabShortcutTrigger = DesktopTab.HOME to (tabShortcutTrigger?.second?.plus(1) ?: 1)
                        true
                    }
                    event.isCtrlPressed && event.key == Key.Two -> {
                        tabShortcutTrigger = DesktopTab.UPDATE_PROJECT to (tabShortcutTrigger?.second?.plus(1) ?: 1)
                        true
                    }
                    event.isCtrlPressed && event.key == Key.Three -> {
                        tabShortcutTrigger = DesktopTab.REPOS to (tabShortcutTrigger?.second?.plus(1) ?: 1)
                        true
                    }
                    event.isCtrlPressed && event.key == Key.Four -> {
                        tabShortcutTrigger = DesktopTab.RUNS to (tabShortcutTrigger?.second?.plus(1) ?: 1)
                        true
                    }
                    event.isCtrlPressed && event.key == Key.Five -> {
                        tabShortcutTrigger = DesktopTab.PAGES to (tabShortcutTrigger?.second?.plus(1) ?: 1)
                        true
                    }
                    event.isCtrlPressed && event.key == Key.Six -> {
                        tabShortcutTrigger = DesktopTab.SETTINGS to (tabShortcutTrigger?.second?.plus(1) ?: 1)
                        true
                    }
                    event.key == Key.Escape -> {
                        escapeTrigger++
                        false
                    }
                    else -> false
                }
            } else false
        }
    ) {
        LaunchedEffect(Unit) {
            window.minimumSize = java.awt.Dimension(1060, 680)
            window.dropTarget = DropTarget(window, DnDConstants.ACTION_COPY, object : DropTargetAdapter() {
                override fun dragEnter(dtde: DropTargetDragEvent) {
                    if (dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        dtde.acceptDrag(DnDConstants.ACTION_COPY)
                        isDraggingFileOverWindow = true
                    } else {
                        dtde.rejectDrag()
                    }
                }
                override fun dragExit(dte: DropTargetEvent) {
                    isDraggingFileOverWindow = false
                }
                override fun drop(dtde: DropTargetDropEvent) {
                    isDraggingFileOverWindow = false
                    try {
                        if (dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                            dtde.acceptDrop(DnDConstants.ACTION_COPY)
                            @Suppress("UNCHECKED_CAST")
                            val files = dtde.transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File>
                            val picked = files?.firstOrNull { it.isDirectory || it.extension.equals("zip", ignoreCase = true) }
                            if (picked != null) {
                                droppedProjectFile = picked
                            }
                            dtde.dropComplete(true)
                        } else {
                            dtde.rejectDrop()
                        }
                    } catch (_: Exception) {
                        dtde.dropComplete(false)
                    }
                }
            })
        }

        var isMaximized by remember { mutableStateOf(false) }
        var savedBounds by remember { mutableStateOf<java.awt.Rectangle?>(null) }
        fun toggleMaximize() {
            if (!isMaximized) {
                savedBounds = window.bounds
                val gc = window.graphicsConfiguration
                val bounds = gc.bounds
                val insets = Toolkit.getDefaultToolkit().getScreenInsets(gc)
                window.setBounds(
                    bounds.x + insets.left,
                    bounds.y + insets.top,
                    bounds.width - insets.left - insets.right,
                    bounds.height - insets.top - insets.bottom
                )
                isMaximized = true
            } else {
                savedBounds?.let { window.bounds = it }
                isMaximized = false
            }
        }
        val winShape = if (isMaximized) RoundedCornerShape(0.dp) else RoundedCornerShape(10.dp)

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = DesktopColors.Primary,
                    onPrimary = DesktopColors.OnPrimary,
                    secondary = DesktopColors.BrandIndigoLight,
                    background = DesktopColors.Background,
                    surface = DesktopColors.Surface,
                    surfaceVariant = DesktopColors.SurfaceVariant,
                    onBackground = DesktopColors.TextPrimary,
                    onSurface = DesktopColors.TextPrimary,
                    outline = DesktopColors.Border,
                    error = DesktopColors.ErrorRed
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = winShape,
                    color = DesktopColors.Background,
                    border = if (isMaximized) null else BorderStroke(1.dp, DesktopColors.Border)
                ) {
                    BuildBoxDesktopApp(
                        droppedProjectFile = droppedProjectFile,
                        isDraggingOver = isDraggingFileOverWindow,
                        onConsumeDroppedFile = { droppedProjectFile = null },
                        isMaximized = isMaximized,
                        onMinimize = { windowState.isMinimized = true },
                        onToggleMaximize = ::toggleMaximize,
                        onCloseApp = ::exitApplication,
                        windowDraggableWrapper = { content ->
                            @OptIn(ExperimentalFoundationApi::class)
                            WindowDraggableArea(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier.combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                        onDoubleClick = { toggleMaximize() }
                                    )
                                ) {
                                    content()
                                }
                            }
                        },
                        commandPaletteTrigger = showCommandPaletteTrigger,
                        tabShortcutTrigger = tabShortcutTrigger,
                        escapeTrigger = escapeTrigger
                    )
                }
            }
        }
    }
}

@Composable
fun BuildBoxDesktopApp(
    droppedProjectFile: File? = null,
    isDraggingOver: Boolean = false,
    onConsumeDroppedFile: () -> Unit = {},
    isMaximized: Boolean = false,
    onMinimize: () -> Unit = {},
    onToggleMaximize: () -> Unit = {},
    onCloseApp: () -> Unit = {},
    windowDraggableWrapper: @Composable (@Composable () -> Unit) -> Unit = { it() },
    commandPaletteTrigger: Int = 0,
    tabShortcutTrigger: Pair<DesktopTab, Int>? = null,
    escapeTrigger: Int = 0
) {
    val client = remember { GitHubDesktopClient() }
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(client.loadConfig()) }
    LaunchedEffect(config.enableHarnessAuditLog) {
        HarnessObservability.isAuditEnabled = config.enableHarnessAuditLog
    }
    var tokenInput by remember { mutableStateOf(config.token) }
    var oauthClientIdInput by remember {
        mutableStateOf(config.oauthClientId.ifBlank { BuildDesktopConfig.OAUTH_CLIENT_ID })
    }
    var oauthPrompt by remember { mutableStateOf<OAuthDevicePrompt?>(null) }
    var availableUpdate by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var showUpdateModal by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf<Int?>(null) }
    var showWhatsNewModal by remember { mutableStateOf(false) }
    var previousVersionForWhatsNew by remember { mutableStateOf("") }
    var whatsNewRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var isLoadingWhatsNew by remember { mutableStateOf(false) }
    var showCommandPalette by remember { mutableStateOf(false) }
    var showSettingsModal by remember { mutableStateOf(false) }
    var settingsModalSection by remember { mutableStateOf("general") }
    var expandedSidebarRepo by remember { mutableStateOf<String?>(null) }

    // AI Agent Harness State
    var cliStatuses by remember { mutableStateOf<Map<CliProvider, CliStatus>>(emptyMap()) }
    var isDetectingClis by remember { mutableStateOf(false) }
    var activeCliProcess by remember { mutableStateOf<Process?>(null) }
    val acpClients = remember { mutableMapOf<String, AcpClient>() }
    DisposableEffect(Unit) {
        onDispose {
            acpClients.values.forEach { it.close() }
            acpClients.clear()
        }
    }
    var harnessComposerText by remember { mutableStateOf("") }
    var agentSessions by remember {
        mutableStateOf(
            AgentSessionStore.loadSessions().ifEmpty {
                listOf(
                    AgentSession(
                        id = "session-${System.currentTimeMillis()}",
                        title = "جلسة الوكيل الرئيسية",
                        provider = CliProvider.fromIdOrName(config.defaultCliProvider),
                        permissionMode = HarnessPermissionMode.fromName(config.defaultPermissionMode),
                        model = config.defaultAgentModel.ifBlank { "auto" },
                        linkedRepoFullName = config.lastRepoFullName
                    )
                )
            }
        )
    }
    var activeAgentSessionId by remember { mutableStateOf(agentSessions.first().id) }
    val activeAgentSession = agentSessions.firstOrNull { it.id == activeAgentSessionId } ?: agentSessions.first()
    var gitChanges by remember { mutableStateOf<List<WorkspaceFileChange>>(emptyList()) }
    var traceEvents by remember { mutableStateOf<List<HarnessTraceEvent>>(emptyList()) }
    var autoHealStatus by remember { mutableStateOf(AutoHealStatus()) }

    fun recordTrace(
        sess: AgentSession,
        eventType: String,
        detail: String,
        durationMs: Long? = null,
        level: TraceLevel = TraceLevel.INFO
    ) {
        val ev = HarnessObservability.record(
            sessionId = sess.id,
            provider = sess.provider,
            transport = sess.transportMode,
            eventType = eventType,
            detail = detail,
            durationMs = durationMs,
            level = level
        )
        traceEvents = (traceEvents + ev).takeLast(120)
    }

    fun refreshGitChanges(path: String = activeAgentSession.workspacePath) {
        scope.launch {
            gitChanges = AgentSessionStore.inspectGitChanges(path)
        }
    }

    LaunchedEffect(activeAgentSession.id, activeAgentSession.workspacePath) {
        refreshGitChanges(activeAgentSession.workspacePath)
    }

    LaunchedEffect(agentSessions) {
        if (agentSessions.none { it.isRunning }) {
            AgentSessionStore.saveSessions(agentSessions)
        }
    }

    fun updateActiveSession(transform: (AgentSession) -> AgentSession) {
        val targetId = activeAgentSession.id
        agentSessions = agentSessions.map { if (it.id == targetId) transform(it) else it }
    }

    fun refreshCliStatuses() {
        scope.launch {
            isDetectingClis = true
            cliStatuses = CliHarnessRunner.detectAllClis(config)
            isDetectingClis = false
        }
    }

    LaunchedEffect(config.agyExecutablePath, config.codexExecutablePath, config.opencodeExecutablePath) {
        refreshCliStatuses()
    }

    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var repos by remember { mutableStateOf<List<RepoItem>>(emptyList()) }
    var selectedRepo by remember { mutableStateOf<RepoItem?>(null) }
    var selectedTab by remember { mutableStateOf(DesktopTab.HOME) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var toasts by remember { mutableStateOf<List<ToastMessage>>(emptyList()) }

    fun pushToast(text: String, type: ToastType = ToastType.INFO) {
        val toast = ToastMessage(id = System.nanoTime(), text = text, type = type)
        toasts = (toasts + toast).takeLast(3)
        scope.launch {
            delay(4000L)
            toasts = toasts.filterNot { it.id == toast.id }
        }
    }

    fun acpKeyFor(sess: AgentSession): String = "${sess.id}:${sess.provider.name}:${sess.workspacePath}"

    fun resolveActivePermission(requestId: String, optionId: String?) {
        val sess = activeAgentSession
        val permTitle = sess.pendingPermission?.toolTitle ?: requestId
        recordTrace(
            sess,
            "permission.decision",
            "$permTitle -> ${optionId ?: "cancelled"}",
            level = if (optionId != null) TraceLevel.SUCCESS else TraceLevel.WARN
        )
        val clientAcp = acpClients[acpKeyFor(sess)]
        clientAcp?.resolvePermission(requestId, optionId)
        updateActiveSession { it.copy(pendingPermission = null) }
    }

    fun stopActiveCliProcess() {
        val sess = activeAgentSession
        acpClients[acpKeyFor(sess)]?.let { acp ->
            acp.sendCancel()
            acp.resolvePermission(sess.pendingPermission?.requestId.orEmpty(), null)
        }
        val proc = activeCliProcess
        if (proc != null) {
            try {
                proc.descendants().forEach { it.destroyForcibly() }
                proc.destroyForcibly()
            } catch (_: Exception) {
            }
            activeCliProcess = null
        }
        updateActiveSession { sess ->
            sess.copy(
                isRunning = false,
                items = sess.items.map { item ->
                    if (item is AgentTimelineItem.AgentMessageItem && item.isStreaming) {
                        item.copy(isStreaming = false)
                    } else if (item is AgentTimelineItem.ToolCallItem && item.status == ToolCallStatus.RUNNING) {
                        item.copy(status = ToolCallStatus.FAILED, outputPreview = "تم إيقاف التنفيذ بواسطة المستخدم.")
                    } else item
                }
            )
        }
        pushToast("تم إيقاف تنفيذ الوكيل.", ToastType.INFO)
    }

    fun createNewAgentSession(
        workspacePath: String = activeAgentSession.workspacePath,
        linkedRepoFullName: String = selectedRepo?.fullName ?: activeAgentSession.linkedRepoFullName
    ) {
        val next = AgentSession(
            id = "session-${System.nanoTime()}",
            title = "جلسة ${agentSessions.size + 1}",
            provider = CliProvider.fromIdOrName(config.defaultCliProvider),
            permissionMode = HarnessPermissionMode.fromName(config.defaultPermissionMode),
            model = config.defaultAgentModel.ifBlank { "auto" },
            workspacePath = workspacePath,
            linkedRepoFullName = linkedRepoFullName
        )
        agentSessions = listOf(next) + agentSessions
        activeAgentSessionId = next.id
    }

    suspend fun runAgentPromptAwait(
        promptText: String,
        displayPrompt: String = promptText.trim()
    ): Boolean {
        val cleanPrompt = promptText.trim()
        if (cleanPrompt.isEmpty() || activeAgentSession.isRunning) return false

        val sessSnapshot = activeAgentSession
        val status = cliStatuses[sessSnapshot.provider]
        val exePath = status?.resolvedPath?.takeIf { it.isNotBlank() }
            ?: CliHarnessRunner.resolveExecutable(
                sessSnapshot.provider.binaryName,
                CliHarnessRunner.customPathFor(sessSnapshot.provider, config)
            )

        if (exePath.isNullOrBlank()) {
            recordTrace(sessSnapshot, "cli.missing", "${sessSnapshot.provider.binaryName} not found", level = TraceLevel.ERROR)
            updateActiveSession { s ->
                s.copy(
                    items = s.items + AgentTimelineItem.SystemNoticeItem(
                        id = "err-${System.nanoTime()}",
                        title = "${sessSnapshot.provider.displayName} غير مثبّت",
                        detail = "لم يتم العثور على ${sessSnapshot.provider.binaryName}. ثبّته بالأمر: ${sessSnapshot.provider.installCommand} أو حدد المسار من إعدادات CLI.",
                        isError = true
                    )
                )
            }
            pushToast("${sessSnapshot.provider.shortLabel} غير مثبّت على الجهاز", ToastType.ERROR)
            return false
        }

        harnessComposerText = ""
        val turnStartMs = System.currentTimeMillis()
        val userItemId = "usr-${System.nanoTime()}"
        val msgItemId = "msg-${System.nanoTime()}"
        val thoughtItemId = "thought-${System.nanoTime()}"
        val turnSources = java.util.Collections.synchronizedSet(linkedSetOf<String>())
        val nowStr = java.time.LocalTime.now().toString().take(8)
        val autoTitle = if (sessSnapshot.items.isEmpty()) displayPrompt.take(34) else sessSnapshot.title

        // KV-cache-friendly tail status block appended strictly at the end
        val promptWithTail = cleanPrompt + HarnessObservability.buildTailStatusContext(
            session = sessSnapshot,
            gitChangesCount = gitChanges.size,
            autoHeal = autoHealStatus
        )

        recordTrace(sessSnapshot, "turn.start", displayPrompt.take(100))

        updateActiveSession { s ->
            s.copy(
                title = autoTitle,
                isRunning = true,
                updatedAt = System.currentTimeMillis(),
                items = s.items + listOf(
                    AgentTimelineItem.UserPromptItem(
                        id = userItemId,
                        text = displayPrompt,
                        timestamp = nowStr,
                        provider = sessSnapshot.provider,
                        workspacePath = sessSnapshot.workspacePath
                    ),
                    AgentTimelineItem.AgentMessageItem(
                        id = msgItemId,
                        text = "",
                        isStreaming = true,
                        provider = sessSnapshot.provider,
                        model = sessSnapshot.model
                    )
                )
            )
        }

        fun handleHarnessEvent(ev: HarnessStreamEvent) {
            scope.launch(Dispatchers.Main) {
                when (ev) {
                    is HarnessStreamEvent.SessionStarted -> {
                        updateActiveSession { s -> s.copy(cliSessionId = ev.cliSessionId) }
                    }
                    is HarnessStreamEvent.TransportChanged -> {
                        recordTrace(sessSnapshot, "transport.selected", ev.mode.label)
                        updateActiveSession { s -> s.copy(transportMode = ev.mode) }
                    }
                    is HarnessStreamEvent.ThoughtDelta -> {
                        updateActiveSession { s ->
                            val hasThought = s.items.any { it.id == thoughtItemId }
                            val nextItems = if (hasThought) {
                                s.items.map { item ->
                                    if (item is AgentTimelineItem.ThoughtItem && item.id == thoughtItemId) {
                                        item.copy(text = item.text + ev.text)
                                    } else item
                                }
                            } else {
                                val msgIdx = s.items.indexOfLast { it.id == msgItemId }
                                val tItem = AgentTimelineItem.ThoughtItem(id = thoughtItemId, text = ev.text)
                                if (msgIdx >= 0) s.items.toMutableList().apply { add(msgIdx, tItem) } else s.items + tItem
                            }
                            s.copy(items = nextItems)
                        }
                    }
                    is HarnessStreamEvent.TextDelta -> {
                        updateActiveSession { s ->
                            s.copy(
                                items = s.items.map { item ->
                                    if (item is AgentTimelineItem.AgentMessageItem && item.id == msgItemId) {
                                        val nextText = if (ev.isReplace) ev.text else item.text + ev.text
                                        item.copy(text = nextText)
                                    } else item
                                }
                            )
                        }
                    }
                    is HarnessStreamEvent.ToolStarted -> {
                        val srcLabel = if (ev.detail.isNotBlank()) "${ev.toolName}: ${ev.detail.take(40)}" else ev.toolName
                        turnSources.add(srcLabel)
                        recordTrace(sessSnapshot, "tool.start", "${ev.toolName} ${ev.detail}".trim())
                        val toolId = "tool-${ev.callId}"
                        updateActiveSession { s ->
                            val already = s.items.any { it.id == toolId }
                            val nextItems = if (already) {
                                s.items.map {
                                    if (it is AgentTimelineItem.ToolCallItem && it.id == toolId) {
                                        it.copy(toolName = ev.toolName, detail = ev.detail.ifBlank { it.detail })
                                    } else it
                                }
                            } else {
                                val msgIdx = s.items.indexOfLast { it.id == msgItemId }
                                val newTool = AgentTimelineItem.ToolCallItem(
                                    id = toolId,
                                    toolName = ev.toolName,
                                    detail = ev.detail,
                                    status = ToolCallStatus.RUNNING
                                )
                                if (msgIdx >= 0) s.items.toMutableList().apply { add(msgIdx, newTool) } else s.items + newTool
                            }
                            s.copy(items = nextItems)
                        }
                    }
                    is HarnessStreamEvent.ToolFinished -> {
                        recordTrace(
                            sessSnapshot,
                            "tool.end",
                            ev.callId,
                            level = if (ev.success) TraceLevel.SUCCESS else TraceLevel.ERROR
                        )
                        val toolId = "tool-${ev.callId}"
                        updateActiveSession { s ->
                            s.copy(
                                items = s.items.map { item ->
                                    if (item is AgentTimelineItem.ToolCallItem && item.id == toolId) {
                                        item.copy(
                                            status = if (ev.success) ToolCallStatus.SUCCESS else ToolCallStatus.FAILED,
                                            outputPreview = ev.outputPreview
                                        )
                                    } else item
                                }
                            )
                        }
                    }
                    is HarnessStreamEvent.UsageReported -> {
                        recordTrace(sessSnapshot, "usage.reported", ev.summary)
                        updateActiveSession { s -> s.copy(totalTokensText = ev.summary) }
                    }
                    is HarnessStreamEvent.ErrorNotice -> {
                        recordTrace(sessSnapshot, "agent.notice", ev.message, level = TraceLevel.WARN)
                        val classified = HarnessObservability.classifyFailure(ev.message, sessSnapshot.provider)
                        updateActiveSession { s ->
                            s.copy(
                                items = s.items + AgentTimelineItem.SystemNoticeItem(
                                    id = "err-${System.nanoTime()}",
                                    title = classified.title,
                                    detail = classified.detail,
                                    isError = true,
                                    nextStepHint = classified.nextStepHint,
                                    recoveryAction = classified.recoveryAction
                                )
                            )
                        }
                    }
                }
            }
        }

        var turnSucceeded = false
        var acpAttemptedAndDone = false
        val acpCmd = CliHarnessRunner.buildAcpLaunchCommand(
            provider = sessSnapshot.provider,
            executablePath = exePath,
            acpCommandPath = status?.acpCommandPath.orEmpty(),
            workspacePath = sessSnapshot.workspacePath
        )

        if (acpCmd != null) {
            val key = acpKeyFor(sessSnapshot)
            val acp = acpClients.getOrPut(key) {
                AcpClient(
                    provider = sessSnapshot.provider,
                    launchCommand = acpCmd,
                    workspacePath = sessSnapshot.workspacePath
                )
            }
            acp.permissionMode = sessSnapshot.permissionMode
            acp.onStreamEvent = ::handleHarnessEvent
            acp.onPermissionRequested = { req ->
                scope.launch(Dispatchers.Main) {
                    recordTrace(sessSnapshot, "permission.request", req.toolTitle, level = TraceLevel.WARN)
                    updateActiveSession { it.copy(pendingPermission = req) }
                }
            }

            val connRes = acp.ensureConnected()
            if (connRes.isSuccess) {
                val sidRes = acp.ensureSession(if (sessSnapshot.continueSession) sessSnapshot.cliSessionId else null)
                if (sidRes.isSuccess) {
                    val sid = sidRes.getOrThrow()
                    acp.setMode(sessSnapshot.permissionMode)
                    handleHarnessEvent(HarnessStreamEvent.TransportChanged(HarnessTransportMode.ACP_PERSISTENT))
                    handleHarnessEvent(HarnessStreamEvent.SessionStarted(sid))
                    val promptRes = acp.sendPrompt(sid, promptWithTail, sessSnapshot.model)
                    acpAttemptedAndDone = true
                    turnSucceeded = promptRes.isSuccess
                    promptRes.onFailure { err ->
                        handleHarnessEvent(HarnessStreamEvent.ErrorNotice(err.message ?: "توقفت جولة ACP"))
                    }
                } else {
                    acp.close()
                    acpClients.remove(key)
                }
            } else {
                acp.close()
                acpClients.remove(key)
            }
        }

        if (!acpAttemptedAndDone) {
            handleHarnessEvent(HarnessStreamEvent.TransportChanged(HarnessTransportMode.HEADLESS_FALLBACK))
            val result = CliHarnessRunner.runPromptStreaming(
                provider = sessSnapshot.provider,
                executablePath = exePath,
                prompt = promptWithTail,
                model = sessSnapshot.model,
                permissionMode = sessSnapshot.permissionMode,
                workspacePath = sessSnapshot.workspacePath,
                continueSession = sessSnapshot.continueSession,
                cliSessionId = sessSnapshot.cliSessionId,
                onProcessStarted = { proc ->
                    scope.launch(Dispatchers.Main) { activeCliProcess = proc }
                },
                onEvent = ::handleHarnessEvent
            )
            turnSucceeded = result.getOrNull() == 0
            result.onFailure { err ->
                handleHarnessEvent(HarnessStreamEvent.ErrorNotice(err.message ?: "فشل تشغيل الوكيل"))
            }
        }

        val elapsed = System.currentTimeMillis() - turnStartMs
        recordTrace(
            sessSnapshot,
            "turn.end",
            if (turnSucceeded) "completed" else "failed_or_interrupted",
            durationMs = elapsed,
            level = if (turnSucceeded) TraceLevel.SUCCESS else TraceLevel.WARN
        )

        activeCliProcess = null
        refreshGitChanges(sessSnapshot.workspacePath)
        updateActiveSession { s ->
            s.copy(
                isRunning = false,
                pendingPermission = null,
                items = s.items.map { item ->
                    if (item is AgentTimelineItem.AgentMessageItem && item.id == msgItemId) {
                        item.copy(isStreaming = false, sources = turnSources.toList())
                    } else item
                }
            )
        }
        return turnSucceeded
    }

    fun runAgentPrompt(promptText: String) {
        scope.launch {
            runAgentPromptAwait(promptText)
        }
    }

    fun openWhatsNewModal(prevVersion: String = "") {
        previousVersionForWhatsNew = prevVersion
        showWhatsNewModal = true
        if (whatsNewRelease == null && !isLoadingWhatsNew) {
            scope.launch {
                isLoadingWhatsNew = true
                client.fetchReleaseByVersion(config.token.ifBlank { null }, BuildDesktopConfig.APP_VERSION)
                    .onSuccess { rel -> whatsNewRelease = rel }
                isLoadingWhatsNew = false
            }
        }
    }

    fun dismissWhatsNewModal() {
        showWhatsNewModal = false
        if (config.lastSeenVersion != BuildDesktopConfig.APP_VERSION) {
            val updated = config.copy(lastSeenVersion = BuildDesktopConfig.APP_VERSION)
            config = updated
            client.saveConfig(updated)
        }
    }

    fun performUpdateCheck(silent: Boolean) {
        scope.launch {
            isCheckingUpdate = true
            client.checkForUpdates(config.token.ifBlank { null }).onSuccess { rel ->
                if (rel != null && client.isNewerVersion(rel.version)) {
                    availableUpdate = rel
                    if (!silent) showUpdateModal = true
                } else {
                    availableUpdate = null
                    if (!silent) pushToast("أنت تستخدم أحدث إصدار (v${BuildDesktopConfig.APP_VERSION}).", ToastType.SUCCESS)
                }
            }.onFailure { err ->
                if (!silent) pushToast(err.message ?: "تعذر فحص التحديثات", ToastType.ERROR)
            }
            isCheckingUpdate = false
        }
    }

    fun installAvailableUpdate(rel: AppReleaseInfo) {
        val url = rel.installerExeUrl ?: rel.portableZipUrl
        val name = rel.installerExeName ?: rel.portableZipName
        if (url == null || name == null) {
            openUrlInBrowser(rel.htmlUrl)
            return
        }
        scope.launch {
            updateProgress = 0
            client.downloadUpdateAsset(url, name, config.token.ifBlank { null }) { pct ->
                updateProgress = pct
            }.onSuccess { file ->
                updateProgress = null
                showUpdateModal = false
                client.launchUpdateAndExit(file) { dir ->
                    pushToast("تم تحميل التحديث في: ${file.absolutePath}", ToastType.SUCCESS)
                    try {
                        if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dir)
                    } catch (_: Exception) {}
                }
            }.onFailure { err ->
                updateProgress = null
                pushToast(err.message ?: "فشل تحميل التحديث", ToastType.ERROR)
            }
        }
    }

    fun refreshRepos() {
        val tok = config.token
        if (tok.isBlank()) return
        scope.launch {
            isBusy = true
            client.listRepos(tok).onSuccess { list ->
                repos = list
                if (selectedRepo == null) {
                    selectedRepo = list.firstOrNull()
                }
                pushToast("تمت مزامنة ${list.size} مستودعاً.", ToastType.SUCCESS)
            }.onFailure {
                pushToast(it.message ?: "تعذر تحديث المستودعات", ToastType.ERROR)
            }
            isBusy = false
        }
    }

    val isLoggedIn = profile != null || config.token.isNotBlank()

    LaunchedEffect(commandPaletteTrigger) {
        if (commandPaletteTrigger > 0 && isLoggedIn) {
            showCommandPalette = !showCommandPalette
        }
    }

    LaunchedEffect(tabShortcutTrigger) {
        tabShortcutTrigger?.let { (tab, _) ->
            if (isLoggedIn) {
                selectedTab = tab
                showCommandPalette = false
            }
        }
    }

    LaunchedEffect(escapeTrigger) {
        if (escapeTrigger > 0) {
            when {
                showCommandPalette -> showCommandPalette = false
                showWhatsNewModal -> dismissWhatsNewModal()
                showUpdateModal && updateProgress == null -> showUpdateModal = false
                selectedTab == DesktopTab.AGENT_HARNESS && activeAgentSession.isRunning -> stopActiveCliProcess()
            }
        }
    }

    LaunchedEffect(Unit) {
        val currentVer = BuildDesktopConfig.APP_VERSION
        val seenVer = config.lastSeenVersion.trim()
        val hadConfig = client.hasExistingConfigFile()
        val isUpdated = if (seenVer.isBlank()) hadConfig else client.isNewerVersion(currentVer, seenVer)
        if (isUpdated) {
            openWhatsNewModal(seenVer)
        } else if (!hadConfig && seenVer.isBlank()) {
            val initCfg = config.copy(lastSeenVersion = currentVer)
            config = initCfg
            client.saveConfig(initCfg)
        }
        performUpdateCheck(silent = true)
        if (config.token.isNotBlank()) {
            isBusy = true
            client.verifyToken(config.token).onSuccess { p ->
                profile = p
                client.listRepos(config.token).onSuccess { list ->
                    repos = list
                    selectedRepo = list.firstOrNull { it.fullName == config.lastRepoFullName }
                        ?: list.firstOrNull()
                }
            }.onFailure { err ->
                statusMessage = err.message
            }
            isBusy = false
        }
    }

    var externalProjectPath by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(droppedProjectFile) {
        droppedProjectFile?.let { file ->
            externalProjectPath = file.absolutePath
            if (selectedTab != DesktopTab.HOME && selectedTab != DesktopTab.UPDATE_PROJECT && selectedTab != DesktopTab.PAGES) {
                selectedTab = DesktopTab.HOME
            }
            pushToast("تم التقاط المشروع: ${file.name}", ToastType.SUCCESS)
            onConsumeDroppedFile()
        }
    }


    // Background Folder Watch Mode Loop
    val watchSignatures = remember { mutableMapOf<String, Pair<Int, Long>>() }
    LaunchedEffect(config.watchRules, config.token) {
        val activeRules = config.watchRules.filter { it.enabled }
        if (activeRules.isEmpty() || config.token.isBlank()) return@LaunchedEffect
        activeRules.forEach { r ->
            if (!watchSignatures.containsKey(r.id)) {
                watchSignatures[r.id] = client.computeDirectorySignature(File(r.localPath))
            }
        }
        while (true) {
            delay(4000L)
            config.watchRules.filter { it.enabled }.forEach { rule ->
                val dir = File(rule.localPath)
                if (dir.exists()) {
                    val sig = client.computeDirectorySignature(dir)
                    val prev = watchSignatures[rule.id]
                    if (prev != null && sig != prev) {
                        watchSignatures[rule.id] = sig
                        if (rule.autoPush) {
                            val parts = rule.repoFullName.split("/")
                            if (parts.size == 2) {
                                pushToast("تم رصد تعديل في ${dir.name} — جاري الرفع التلقائي...", ToastType.INFO)
                                scope.launch {
                                    client.pushProject(
                                        token = config.token,
                                        owner = parts[0],
                                        repo = parts[1],
                                        branch = rule.branch,
                                        sourcePath = dir,
                                        outputType = if (rule.skipCi) null else rule.outputType,
                                        isPagesOnly = false,
                                        skipCi = rule.skipCi,
                                        customCommitMessage = "Auto-sync via BuildBox Watch Mode",
                                        onLog = {}
                                    ).onSuccess {
                                        val now = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())
                                        val updated = config.watchRules.map {
                                            if (it.id == rule.id) it.copy(lastTriggeredAt = now) else it
                                        }
                                        config = config.copy(watchRules = updated)
                                        client.saveConfig(config)
                                        pushToast("تم رفع تحديث ${rule.repoFullName} تلقائياً!", ToastType.SUCCESS)
                                    }.onFailure { err ->
                                        pushToast("فشل الرفع التلقائي: ${err.message}", ToastType.ERROR)
                                    }
                                }
                            }
                        } else {
                            pushToast("تم رصد تعديل جديد في ${dir.name} (${rule.repoFullName})", ToastType.INFO)
                        }
                    } else if (prev == null) {
                        watchSignatures[rule.id] = sig
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(DesktopColors.Background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Native Windows Obsidian Titlebar (38dp)
            windowDraggableWrapper {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .background(DesktopColors.Surface)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Breadcrumb / App Identity
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        BuildBoxLogoTile(size = 20.dp, cornerRadius = 4.dp, useMonogram = true)
                        if (isLoggedIn) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "BuildBox",
                                    color = DesktopColors.TextPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                                Text("/", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                                Text(
                                    selectedRepo?.name ?: selectedTab.title,
                                    color = DesktopColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                selectedRepo?.let { r ->
                                    Surface(
                                        color = DesktopColors.SurfaceVariant,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, DesktopColors.Border)
                                    ) {
                                        Text(
                                            r.defaultBranch,
                                            color = DesktopColors.BrandIndigoLight,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.5.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                "BuildBox Desktop — مصنع التطبيقات والمواقع",
                                color = DesktopColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Center Command Bar (Ctrl+K) when logged in
                    if (isLoggedIn) {
                        Surface(
                            color = DesktopColors.Background,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, DesktopColors.Border),
                            modifier = Modifier
                                .width(310.dp)
                                .height(25.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable { showCommandPalette = true }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Search, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(13.dp))
                                    Text(
                                        "ابحث عن مشروع، أمر، أو سجل بناء...",
                                        color = DesktopColors.TextSecondary,
                                        fontSize = 11.5.sp,
                                        maxLines = 1
                                    )
                                }
                                DesktopKbdBadge("Ctrl+K")
                            }
                        }
                    }

                    // Left side in RTL: Status + Window Controls
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isLoggedIn) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 1.8.dp,
                                        color = DesktopColors.BrandIndigoLight
                                    )
                                }
                                availableUpdate?.let { rel ->
                                    Surface(
                                        color = DesktopColors.UpdatePillBlue,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .clickable { showUpdateModal = true }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        ) {
                                            Icon(Icons.Default.SystemUpdateAlt, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                            Text(
                                                "تحديث ${rel.tagName}",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                                profile?.let { p ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(DesktopColors.SuccessGreen)
                                        )
                                        Text(
                                            "\u200E@${p.login}",
                                            color = DesktopColors.TextSecondary,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            WindowControlIcon(
                                icon = Icons.Default.Minimize,
                                hoverBg = DesktopColors.SurfaceVariant,
                                hoverTint = DesktopColors.TextPrimary,
                                onClick = onMinimize
                            )
                            WindowControlIcon(
                                icon = if (isMaximized) Icons.Default.FilterNone else Icons.Default.CropSquare,
                                hoverBg = DesktopColors.SurfaceVariant,
                                hoverTint = DesktopColors.TextPrimary,
                                onClick = onToggleMaximize
                            )
                            WindowControlIcon(
                                icon = Icons.Default.Close,
                                hoverBg = DesktopColors.ErrorRed.copy(alpha = 0.2f),
                                hoverTint = DesktopColors.ErrorRed,
                                onClick = onCloseApp
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // 2. Main Workbench Body
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (!isLoggedIn) {
                    ConnectGitHubDesktopScreen(
                        hasBuiltInOAuth = oauthClientIdInput.isNotBlank(),
                        oauthPrompt = oauthPrompt,
                        tokenInput = tokenInput,
                        onTokenChange = { tokenInput = it },
                        isConnecting = isBusy,
                        statusMessage = statusMessage,
                        onStartOAuth = {
                            val cid = oauthClientIdInput.trim()
                            if (cid.isBlank()) {
                                statusMessage = "لعمل تسجيل الدخول المباشر عبر المتصفح، أضف OAUTH_CLIENT_ID في Secrets مستودع BuildBox-Desktop وأعد البناء، أو استخدم خيار الرمز الشخصي (PAT)."
                                return@ConnectGitHubDesktopScreen
                            }
                            scope.launch {
                                isBusy = true
                                client.startOAuthDeviceFlow(cid).onSuccess { prompt ->
                                    oauthPrompt = prompt
                                    copyToClipboard(prompt.userCode)
                                    openUrlInBrowser(prompt.verificationUri)
                                    statusMessage = "تم نسخ الرمز ${prompt.userCode} وفتح GitHub للموافقة..."
                                    client.pollOAuthDeviceToken(cid, prompt).onSuccess { newToken ->
                                        tokenInput = newToken
                                        oauthPrompt = null
                                        client.verifyToken(newToken).onSuccess { p ->
                                            profile = p
                                            config = config.copy(token = newToken, oauthClientId = cid)
                                            client.saveConfig(config)
                                            client.listRepos(newToken).onSuccess { list ->
                                                repos = list
                                                selectedRepo = list.firstOrNull()
                                            }
                                            pushToast("مرحباً @${p.login}!", ToastType.SUCCESS)
                                            selectedTab = DesktopTab.HOME
                                        }
                                    }.onFailure { err ->
                                        oauthPrompt = null
                                        statusMessage = err.message
                                    }
                                }.onFailure { err ->
                                    statusMessage = err.message
                                }
                                isBusy = false
                            }
                        },
                        onLoginWithToken = {
                            scope.launch {
                                isBusy = true
                                client.verifyToken(tokenInput.trim()).onSuccess { p ->
                                    profile = p
                                    config = config.copy(token = tokenInput.trim())
                                    client.saveConfig(config)
                                    client.listRepos(config.token).onSuccess { list ->
                                        repos = list
                                        selectedRepo = list.firstOrNull()
                                    }
                                    pushToast("مرحباً @${p.login}!", ToastType.SUCCESS)
                                    selectedTab = DesktopTab.HOME
                                }.onFailure { err ->
                                    statusMessage = err.message
                                }
                                isBusy = false
                            }
                        },
                        onCopyCode = {
                            copyToClipboard(it)
                            pushToast("تم نسخ الرمز $it", ToastType.SUCCESS)
                        },
                        onOpenUrl = { openUrlInBrowser(it) }
                    )
                } else {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Antigravity / Claude Clean Sidebar (238dp)
                        Column(
                            modifier = Modifier
                                .width(238.dp)
                                .fillMaxHeight()
                                .background(DesktopColors.SidebarBg)
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // + New Build / Project Pill Button
                                Surface(
                                    color = DesktopColors.SurfaceVariant.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, DesktopColors.Border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { selectedTab = DesktopTab.HOME }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Add, null, tint = DesktopColors.TextPrimary, modifier = Modifier.size(16.dp))
                                        Text(
                                            "مشروع / بناء جديد",
                                            color = DesktopColors.TextPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                // Top Workspace Tools
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val activeWatchCount = config.watchRules.count { it.enabled }
                                    val runningAgentsCount = agentSessions.count { it.isRunning }
                                    val toolItems = listOf(
                                        Triple(DesktopTab.AGENT_HARNESS, Icons.Default.Terminal, if (runningAgentsCount > 0) "حي" else null),
                                        Triple(DesktopTab.AUTOMATIONS, Icons.Default.Visibility, if (activeWatchCount > 0) activeWatchCount.toString() else null),
                                        Triple(DesktopTab.TEMPLATES, Icons.Default.AutoAwesome, null),
                                        Triple(DesktopTab.UPDATE_PROJECT, Icons.Default.DriveFolderUpload, null),
                                        Triple(DesktopTab.RELEASES, Icons.Default.NewReleases, null),
                                        Triple(DesktopTab.SECRETS, Icons.Default.Key, null),
                                        Triple(DesktopTab.REPOS, Icons.Default.FolderCopy, if (repos.isNotEmpty()) repos.size.toString() else null)
                                    )
                                    toolItems.forEach { (tab, icon, badge) ->
                                        SidebarNavItem(
                                            tab = tab,
                                            icon = icon,
                                            selected = selectedTab == tab,
                                            badgeCount = badge,
                                            onClick = { selectedTab = tab }
                                        )
                                    }
                                }

                                HorizontalDivider(color = DesktopColors.BorderSubtle, thickness = 1.dp)

                                // Agent Sessions Quick Switcher
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("جلسات الوكيل", color = DesktopColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "+ جديد",
                                        color = DesktopColors.BrandIndigoLight,
                                        fontSize = 11.sp,
                                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).clickable {
                                            createNewAgentSession()
                                            selectedTab = DesktopTab.AGENT_HARNESS
                                        }
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    agentSessions.take(4).forEach { sess ->
                                        val isSessSelected = selectedTab == DesktopTab.AGENT_HARNESS && activeAgentSession.id == sess.id
                                        Surface(
                                            color = if (isSessSelected) DesktopColors.SurfaceVariant.copy(alpha = 0.72f) else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .pointerHoverIcon(PointerIcon.Hand)
                                                .clickable {
                                                    activeAgentSessionId = sess.id
                                                    selectedTab = DesktopTab.AGENT_HARNESS
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                if (sess.isRunning) {
                                                    CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.6.dp, color = Color(sess.provider.accentHex))
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(sess.provider.accentHex))
                                                    )
                                                }
                                                Text(
                                                    sess.title,
                                                    color = if (isSessSelected) DesktopColors.TextPrimary else DesktopColors.TextSecondary,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = DesktopColors.BorderSubtle, thickness = 1.dp)

                                // Projects Tree Section
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("المشاريع", color = DesktopColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "عرض الكل",
                                        color = DesktopColors.BrandIndigoLight,
                                        fontSize = 11.sp,
                                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).clickable { selectedTab = DesktopTab.REPOS }
                                    )
                                }

                                LazyColumn(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    items(repos.take(14), key = { it.fullName }) { repo ->
                                        val isCurrent = selectedRepo?.fullName == repo.fullName
                                        Surface(
                                            color = if (isCurrent) DesktopColors.SurfaceVariant.copy(alpha = 0.72f) else Color.Transparent,
                                            shape = RoundedCornerShape(9.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(9.dp))
                                                .pointerHoverIcon(PointerIcon.Hand)
                                                .clickable {
                                                    selectedRepo = repo
                                                    config = config.copy(lastRepoFullName = repo.fullName)
                                                    client.saveConfig(config)
                                                    if (selectedTab == DesktopTab.REPOS) selectedTab = DesktopTab.RUNS
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        if (isCurrent) Icons.Default.FolderOpen else Icons.Default.Folder,
                                                        null,
                                                        tint = if (isCurrent) DesktopColors.BrandIndigoLight else DesktopColors.TextMuted,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        repo.name,
                                                        color = if (isCurrent) DesktopColors.TextPrimary else DesktopColors.TextSecondary,
                                                        fontSize = 12.sp,
                                                        fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (isCurrent) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(DesktopColors.BrandIndigoLight)
                                                    )
                                                } else {
                                                    Text(
                                                        repo.updatedAt.take(10).takeLast(5),
                                                        color = DesktopColors.TextMuted,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Bottom Settings & User Strip (opens Antigravity Floating Settings Modal)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HorizontalDivider(color = DesktopColors.BorderSubtle, thickness = 1.dp)
                                Surface(
                                    color = if (showSettingsModal) DesktopColors.SurfaceVariant else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { showSettingsModal = true }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Default.Settings, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(16.dp))
                                            Text("الإعدادات", color = DesktopColors.TextPrimary, fontSize = 12.5.sp)
                                        }
                                        Text(
                                            "v${BuildDesktopConfig.APP_VERSION}",
                                            color = DesktopColors.TextMuted,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }

                        VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

                        // Main Content Area
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(DesktopColors.Background)) {
                            AnimatedContent(
                                targetState = Pair(selectedTab, config.layoutMode),
                                transitionSpec = {
                                    fadeIn(tween(150)) togetherWith fadeOut(tween(100))
                                }
                            ) { (tab, layoutMode) ->
                                when (tab) {
                                    DesktopTab.AGENT_HARNESS -> AgentHarnessScreen(
                                        session = activeAgentSession,
                                        cliStatuses = cliStatuses,
                                        isDetectingClis = isDetectingClis,
                                        repos = repos,
                                        composerText = harnessComposerText,
                                        onComposerTextChange = { harnessComposerText = it },
                                        onSendPrompt = ::runAgentPrompt,
                                        onStopProcess = ::stopActiveCliProcess,
                                        onResolvePermission = ::resolveActivePermission,
                                        onNewSession = { createNewAgentSession() },
                                        onSelectProvider = { prov ->
                                            updateActiveSession { it.copy(provider = prov, model = "auto", cliSessionId = null) }
                                        },
                                        onSelectModel = { model ->
                                            updateActiveSession { it.copy(model = model) }
                                        },
                                        onSelectPermissionMode = { mode ->
                                            updateActiveSession { it.copy(permissionMode = mode) }
                                            acpClients[acpKeyFor(activeAgentSession)]?.let { acp ->
                                                acp.permissionMode = mode
                                                scope.launch { acp.setMode(mode) }
                                            }
                                        },
                                        onToggleContinueSession = {
                                            updateActiveSession { it.copy(continueSession = !it.continueSession) }
                                        },
                                        onPickWorkspaceFolder = { pickFileOrDirectory(selectFolder = true) },
                                        onPickContextFile = { pickFileOrDirectory(selectFolder = false) },
                                        onSetWorkspacePath = { path ->
                                            updateActiveSession { it.copy(workspacePath = path) }
                                        },
                                        onSelectLinkedRepo = { repo ->
                                            updateActiveSession { it.copy(linkedRepoFullName = repo?.fullName.orEmpty()) }
                                        },
                                        onPushAndBuildLinkedRepo = {
                                            val repoObj = repos.firstOrNull { it.fullName == activeAgentSession.linkedRepoFullName }
                                                ?: selectedRepo
                                            val wsPath = activeAgentSession.workspacePath
                                            if (repoObj == null || wsPath.isBlank()) {
                                                pushToast("اختر مجلد المشروع ومستودع GitHub أولاً.", ToastType.ERROR)
                                            } else {
                                                val dir = File(wsPath)
                                                if (!dir.exists() || !dir.isDirectory) {
                                                    pushToast("مسار المجلد المحلي غير صالح.", ToastType.ERROR)
                                                } else {
                                                    scope.launch {
                                                        isBusy = true
                                                        pushToast("جاري رفع تعديلات الوكيل إلى ${repoObj.name}...", ToastType.INFO)
                                                        client.pushProject(
                                                            token = config.token,
                                                            owner = repoObj.owner,
                                                            repo = repoObj.name,
                                                            branch = repoObj.defaultBranch,
                                                            sourcePath = dir,
                                                            outputType = null,
                                                            isPagesOnly = false,
                                                            skipCi = false,
                                                            customCommitMessage = "AI Harness (${activeAgentSession.provider.shortLabel}): ${activeAgentSession.title}",
                                                            onLog = {}
                                                        ).onSuccess {
                                                            selectedRepo = repoObj
                                                            pushToast("تم الرفع بنجاح وبدء البناء على GitHub!", ToastType.SUCCESS)
                                                            selectedTab = DesktopTab.RUNS
                                                        }.onFailure { err ->
                                                            pushToast(err.message ?: "فشل الرفع", ToastType.ERROR)
                                                        }
                                                        isBusy = false
                                                    }
                                                }
                                            }
                                        },
                                        onPushAndAutoHeal = {
                                            val repoObj = repos.firstOrNull { it.fullName == activeAgentSession.linkedRepoFullName }
                                                ?: selectedRepo
                                            val wsPath = activeAgentSession.workspacePath
                                            if (repoObj == null || wsPath.isBlank()) {
                                                pushToast("اختر مجلد المشروع ومستودع GitHub أولاً.", ToastType.ERROR)
                                            } else {
                                                val dir = File(wsPath)
                                                if (!dir.exists() || !dir.isDirectory) {
                                                    pushToast("مسار المجلد المحلي غير صالح.", ToastType.ERROR)
                                                } else if (!autoHealStatus.isActive) {
                                                    scope.launch {
                                                        val maxAttempts = 3
                                                        isBusy = true
                                                        try {
                                                            for (attempt in 1..maxAttempts) {
                                                                autoHealStatus = AutoHealStatus(
                                                                    isActive = true,
                                                                    attempt = attempt,
                                                                    maxAttempts = maxAttempts,
                                                                    lastSummary = "Pushing & monitoring attempt $attempt/$maxAttempts"
                                                                )
                                                                recordTrace(activeAgentSession, "auto_heal.attempt", "$attempt/$maxAttempts -> ${repoObj.fullName}")
                                                                updateActiveSession { s ->
                                                                    s.copy(
                                                                        items = s.items + AgentTimelineItem.SystemNoticeItem(
                                                                            id = "heal-push-${System.nanoTime()}",
                                                                            title = "حلقة الإصلاح التلقائي (Auto-Heal $attempt/$maxAttempts)",
                                                                            detail = "جاري رفع التعديلات إلى ${repoObj.fullName} ومراقبة GitHub Actions..."
                                                                        )
                                                                    )
                                                                }
                                                                val uploadRes = client.pushProject(
                                                                    token = config.token,
                                                                    owner = repoObj.owner,
                                                                    repo = repoObj.name,
                                                                    branch = repoObj.defaultBranch,
                                                                    sourcePath = dir,
                                                                    outputType = null,
                                                                    isPagesOnly = false,
                                                                    skipCi = false,
                                                                    customCommitMessage = "AI Harness Auto-Heal #$attempt (${activeAgentSession.provider.shortLabel})",
                                                                    onLog = {}
                                                                )
                                                                if (uploadRes.isFailure) {
                                                                    pushToast(uploadRes.exceptionOrNull()?.message ?: "فشل الرفع", ToastType.ERROR)
                                                                    break
                                                                }
                                                                selectedRepo = repoObj
                                                                delay(5000L)
                                                                var finishedRun: WorkflowRunItem? = null
                                                                for (poll in 0 until 36) {
                                                                    val runsRes = client.listWorkflowRuns(config.token, repoObj.owner, repoObj.name)
                                                                    val latest = runsRes.getOrNull()?.firstOrNull()
                                                                    if (latest != null && latest.status.equals("completed", ignoreCase = true)) {
                                                                        finishedRun = latest
                                                                        break
                                                                    }
                                                                    delay(5000L)
                                                                }
                                                                val run = finishedRun
                                                                if (run == null) {
                                                                    pushToast("البناء ما زال قيد التنفيذ — راقبه من تبويب السجلات.", ToastType.INFO)
                                                                    break
                                                                } else if (run.conclusion == "success") {
                                                                    pushToast("نجح البناء على GitHub (#${run.runNumber})!", ToastType.SUCCESS)
                                                                    recordTrace(activeAgentSession, "auto_heal.success", "Run #${run.runNumber}", level = TraceLevel.SUCCESS)
                                                                    updateActiveSession { s ->
                                                                        s.copy(
                                                                            items = s.items + AgentTimelineItem.SystemNoticeItem(
                                                                                id = "heal-ok-${System.nanoTime()}",
                                                                                title = "نجح البناء #${run.runNumber} (Auto-Heal)",
                                                                                detail = "اكتمل بناء ${repoObj.fullName} بنجاح بدون أخطاء."
                                                                            )
                                                                        )
                                                                    }
                                                                    break
                                                                } else if (attempt < maxAttempts) {
                                                                    pushToast("فشل البناء #${run.runNumber} — جاري إصلاح الخطأ تلقائياً ($attempt/$maxAttempts)...", ToastType.INFO)
                                                                    val rawLog = client.fetchRunLogText(config.token, repoObj.owner, repoObj.name, run.id).getOrNull().orEmpty()
                                                                    val analyzed = DesktopLogAnalyzer.analyze(rawLog, repoObj.fullName)
                                                                    val safePrompt = HarnessObservability.wrapUntrustedCiLog(analyzed.aiFixPrompt, repoObj.fullName, run.runNumber)
                                                                    val fixed = runAgentPromptAwait(
                                                                        promptText = safePrompt,
                                                                        displayPrompt = "إصلاح تلقائي لفشل البناء #${run.runNumber} (${analyzed.categoryTitle})"
                                                                    )
                                                                    if (!fixed) {
                                                                        recordTrace(activeAgentSession, "auto_heal.aborted", "Agent turn failed", level = TraceLevel.ERROR)
                                                                        break
                                                                    }
                                                                } else {
                                                                    recordTrace(activeAgentSession, "auto_heal.circuit_breaker", "Reached max attempts ($maxAttempts)", level = TraceLevel.ERROR)
                                                                    updateActiveSession { s ->
                                                                        s.copy(
                                                                            items = s.items + AgentTimelineItem.SystemNoticeItem(
                                                                                id = "heal-cb-${System.nanoTime()}",
                                                                                title = "توقف قاطع الدائرة (Circuit Breaker)",
                                                                                detail = "وصلت حلقة الإصلاح التلقائي إلى الحد الأقصى ($maxAttempts محاولات). راجع السجل #${run.runNumber} يدوياً.",
                                                                                isError = true
                                                                            )
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        } finally {
                                                            autoHealStatus = AutoHealStatus()
                                                            isBusy = false
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        gitChanges = gitChanges,
                                        onRefreshGitChanges = { refreshGitChanges() },
                                        autoHealStatus = autoHealStatus,
                                        traceEvents = traceEvents,
                                        isAuditLogEnabled = config.enableHarnessAuditLog,
                                        onToggleAuditLog = {
                                            val next = !config.enableHarnessAuditLog
                                            config = config.copy(enableHarnessAuditLog = next)
                                            client.saveConfig(config)
                                            HarnessObservability.isAuditEnabled = next
                                            pushToast(if (next) "تم تفعيل التسجيل المحلي للمراقبة." else "تم إيقاف التسجيل المحلي للمراقبة.", ToastType.INFO)
                                        },
                                        onClearTraceEvents = { traceEvents = emptyList() },
                                        onFeedbackMessage = { msgId, fb, note ->
                                            updateActiveSession { s ->
                                                s.copy(items = s.items.map { item ->
                                                    if (item is AgentTimelineItem.AgentMessageItem && item.id == msgId) {
                                                        item.copy(feedback = fb, feedbackNote = note)
                                                    } else item
                                                })
                                            }
                                            HarnessObservability.recordFeedback(activeAgentSession.id, msgId, activeAgentSession.provider, fb, note)
                                        },
                                        onRevertFile = { ch ->
                                            val ws = activeAgentSession.workspacePath
                                            if (ws.isNotBlank()) {
                                                scope.launch {
                                                    AgentSessionStore.revertWorkspaceFile(ws, ch.path, ch.statusCode)
                                                        .onSuccess { msg ->
                                                            recordTrace(activeAgentSession, "git.revert_file", ch.path, level = TraceLevel.SUCCESS)
                                                            refreshGitChanges(ws)
                                                            pushToast(msg, ToastType.SUCCESS)
                                                        }
                                                        .onFailure { err ->
                                                            pushToast(err.message ?: "تعذر التراجع عن الملف", ToastType.ERROR)
                                                        }
                                                }
                                            }
                                        },
                                        onRevertAllChanges = {
                                            val ws = activeAgentSession.workspacePath
                                            if (ws.isNotBlank()) {
                                                scope.launch {
                                                    AgentSessionStore.revertAllWorkspaceChanges(ws)
                                                        .onSuccess { msg ->
                                                            recordTrace(activeAgentSession, "git.revert_all", ws, level = TraceLevel.WARN)
                                                            refreshGitChanges(ws)
                                                            pushToast(msg, ToastType.SUCCESS)
                                                        }
                                                        .onFailure { err ->
                                                            pushToast(err.message ?: "تعذر التراجع عن التعديلات", ToastType.ERROR)
                                                        }
                                                }
                                            }
                                        },
                                        onRecoveryAction = { act ->
                                            when (act) {
                                                FailureRecoveryAction.RETRY_LAST -> {
                                                    val lastUserPrompt = activeAgentSession.items
                                                        .filterIsInstance<AgentTimelineItem.UserPromptItem>()
                                                        .lastOrNull()?.text
                                                    if (!lastUserPrompt.isNullOrBlank() && !activeAgentSession.isRunning) {
                                                        runAgentPrompt(lastUserPrompt)
                                                    }
                                                }
                                                FailureRecoveryAction.SWITCH_SAFE_MODE -> {
                                                    updateActiveSession { it.copy(permissionMode = HarnessPermissionMode.SAFE_READ_ONLY) }
                                                    pushToast("تم التبديل إلى وضع القراءة الآمنة (Safe Mode).", ToastType.INFO)
                                                }
                                                FailureRecoveryAction.OPEN_CLI_SETTINGS -> {
                                                    settingsModalSection = "cli_agents"
                                                    showSettingsModal = true
                                                }
                                                FailureRecoveryAction.NONE -> {}
                                            }
                                        },
                                        onEditAndRetryPrompt = { text ->
                                            harnessComposerText = text
                                        },
                                        onRefreshClis = ::refreshCliStatuses,
                                        onOpenCliSettings = {
                                            settingsModalSection = "cli_agents"
                                            showSettingsModal = true
                                        },
                                        onCopyText = ::copyToClipboard
                                    )

                                    DesktopTab.HOME -> {
                                        if (layoutMode == InterfaceLayoutMode.QUICK_WORKSPACE) {
                                            AntigravityQuickWorkspaceScreen(
                                                profile = profile,
                                                client = client,
                                                token = config.token,
                                                repos = repos,
                                                selectedRepo = selectedRepo,
                                                externalPath = externalProjectPath,
                                                onClearExternalPath = { externalProjectPath = null },
                                                onRepoCreatedOrSelected = { repo ->
                                                    selectedRepo = repo
                                                    config = config.copy(lastRepoFullName = repo.fullName)
                                                    client.saveConfig(config)
                                                    refreshRepos()
                                                },
                                                onOpenTab = { selectedTab = it },
                                                onShowToast = ::pushToast,
                                                onPickFile = { pickFileOrDirectory(selectFolder = false) },
                                                onPickFolder = { pickFileOrDirectory(selectFolder = true) },
                                                sanitizeRepoName = ::sanitizeRepoName
                                            )
                                        } else {
                                            HomeUploadTab(
                                                externalPath = externalProjectPath,
                                                onClearExternalPath = { externalProjectPath = null },
                                                client = client,
                                                token = config.token,
                                                repos = repos,
                                                selectedRepo = selectedRepo,
                                                onRefreshRepos = { refreshRepos() },
                                                onRepoCreatedOrSelected = { repo ->
                                                    selectedRepo = repo
                                                    config = config.copy(lastRepoFullName = repo.fullName)
                                                    client.saveConfig(config)
                                                    refreshRepos()
                                                },
                                                onGoToRuns = { selectedTab = DesktopTab.RUNS },
                                                onShowToast = ::pushToast,
                                                onPickFile = { pickFileOrDirectory(selectFolder = false) },
                                                onPickFolder = { pickFileOrDirectory(selectFolder = true) },
                                                sanitizeRepoName = ::sanitizeRepoName
                                            )
                                        }
                                    }

                                    DesktopTab.UPDATE_PROJECT -> UpdateExistingProjectTab(
                                        externalPath = externalProjectPath,
                                        onClearExternalPath = { externalProjectPath = null },
                                        client = client,
                                        token = config.token,
                                        repos = repos,
                                        selectedRepo = selectedRepo,
                                        onSelectRepo = { repo ->
                                            selectedRepo = repo
                                            config = config.copy(lastRepoFullName = repo.fullName)
                                            client.saveConfig(config)
                                        },
                                        onRefreshRepos = { refreshRepos() },
                                        onGoToRuns = { selectedTab = DesktopTab.RUNS },
                                        onShowToast = ::pushToast,
                                        onPickFile = { pickFileOrDirectory(selectFolder = false) },
                                        onPickFolder = { pickFileOrDirectory(selectFolder = true) }
                                    )

                                    DesktopTab.TEMPLATES -> TemplatesTab(
                                        client = client,
                                        token = config.token,
                                        onRepoCreatedOrSelected = { repo ->
                                            selectedRepo = repo
                                            config = config.copy(lastRepoFullName = repo.fullName)
                                            client.saveConfig(config)
                                            refreshRepos()
                                        },
                                        onGoToRuns = { selectedTab = DesktopTab.RUNS },
                                        onShowToast = ::pushToast,
                                        sanitizeRepoName = ::sanitizeRepoName
                                    )

                                    DesktopTab.AUTOMATIONS -> AutomationsWatchTab(
                                        repos = repos,
                                        selectedRepo = selectedRepo,
                                        watchRules = config.watchRules,
                                        onAddRule = { newRule ->
                                            val updated = config.watchRules + newRule
                                            config = config.copy(watchRules = updated)
                                            client.saveConfig(config)
                                            pushToast("تم تفعيل مراقبة المجلد!", ToastType.SUCCESS)
                                        },
                                        onToggleRule = { id ->
                                            val updated = config.watchRules.map {
                                                if (it.id == id) it.copy(enabled = !it.enabled) else it
                                            }
                                            config = config.copy(watchRules = updated)
                                            client.saveConfig(config)
                                        },
                                        onDeleteRule = { id ->
                                            val updated = config.watchRules.filterNot { it.id == id }
                                            config = config.copy(watchRules = updated)
                                            client.saveConfig(config)
                                            pushToast("تم حذف قاعدة المراقبة.", ToastType.INFO)
                                        },
                                        onTriggerRuleNow = { rule ->
                                            val parts = rule.repoFullName.split("/")
                                            val dir = File(rule.localPath)
                                            if (parts.size == 2 && dir.exists()) {
                                                scope.launch {
                                                    pushToast("جاري رفع ${dir.name} إلى ${rule.repoFullName}...", ToastType.INFO)
                                                    client.pushProject(
                                                        token = config.token,
                                                        owner = parts[0],
                                                        repo = parts[1],
                                                        branch = rule.branch,
                                                        sourcePath = dir,
                                                        outputType = if (rule.skipCi) null else rule.outputType,
                                                        isPagesOnly = false,
                                                        skipCi = rule.skipCi,
                                                        customCommitMessage = "Manual sync via BuildBox Watch Mode",
                                                        onLog = {}
                                                    ).onSuccess {
                                                        pushToast("تم الرفع بنجاح!", ToastType.SUCCESS)
                                                    }.onFailure { err ->
                                                        pushToast(err.message ?: "فشل الرفع", ToastType.ERROR)
                                                    }
                                                }
                                            }
                                        },
                                        onPickFolder = { pickFileOrDirectory(selectFolder = true) }
                                    )

                                    DesktopTab.REPOS -> ReposTab(
                                        client = client,
                                        token = config.token,
                                        repos = repos,
                                        isLoading = isBusy,
                                        selectedRepo = selectedRepo,
                                        onSelectRepo = { repo ->
                                            selectedRepo = repo
                                            config = config.copy(lastRepoFullName = repo.fullName)
                                            client.saveConfig(config)
                                        },
                                        onOpenRuns = { repo ->
                                            selectedRepo = repo
                                            selectedTab = DesktopTab.RUNS
                                        },
                                        onGoToUpdateProject = { repo ->
                                            selectedRepo = repo
                                            config = config.copy(lastRepoFullName = repo.fullName)
                                            client.saveConfig(config)
                                            selectedTab = DesktopTab.UPDATE_PROJECT
                                        },
                                        onGoToHome = { selectedTab = DesktopTab.HOME },
                                        onShowToast = ::pushToast,
                                        onPickFolder = { pickFileOrDirectory(selectFolder = true) },
                                        onOpenUrl = ::openUrlInBrowser
                                    )

                                    DesktopTab.RUNS -> RunsAndLogsTab(
                                        client = client,
                                        token = config.token,
                                        repo = selectedRepo,
                                        downloadsDir = File(config.downloadsDir.ifBlank { client.defaultDownloadsDir().absolutePath }),
                                        onShowToast = ::pushToast,
                                        onCopyText = ::copyToClipboard,
                                        onOpenUrl = ::openUrlInBrowser,
                                        onAutoFixWithAgent = { errInfo ->
                                            val linkedName = selectedRepo?.fullName ?: activeAgentSession.linkedRepoFullName
                                            if (linkedName.isNotBlank()) {
                                                updateActiveSession { it.copy(linkedRepoFullName = linkedName) }
                                            }
                                            harnessComposerText = errInfo.aiFixPrompt
                                            selectedTab = DesktopTab.AGENT_HARNESS
                                            if (activeAgentSession.workspacePath.isNotBlank() && !activeAgentSession.isRunning) {
                                                runAgentPrompt(errInfo.aiFixPrompt)
                                            } else {
                                                pushToast("تم تجهيز برومبت الإصلاح في الوكيل — اختر مجلد المشروع واضغط إرسال.", ToastType.INFO)
                                            }
                                        }
                                    )

                                    DesktopTab.RELEASES -> ReleasesManagerTab(
                                        client = client,
                                        token = config.token,
                                        repo = selectedRepo,
                                        onShowToast = ::pushToast,
                                        onOpenUrl = ::openUrlInBrowser,
                                        onCopyText = ::copyToClipboard
                                    )

                                    DesktopTab.SECRETS -> SecretsAndKeystoreTab(
                                        client = client,
                                        token = config.token,
                                        repo = selectedRepo,
                                        downloadsDir = File(config.downloadsDir.ifBlank { client.defaultDownloadsDir().absolutePath }),
                                        onShowToast = ::pushToast
                                    )

                                    DesktopTab.PAGES -> PagesTab(
                                        client = client,
                                        token = config.token,
                                        ownerLogin = profile?.login.orEmpty(),
                                        repos = repos,
                                        selectedRepo = selectedRepo,
                                        onSelectRepo = { selectedRepo = it },
                                        onShowToast = ::pushToast,
                                        onPickFolder = { pickFileOrDirectory(selectFolder = true) },
                                        onCopyText = ::copyToClipboard,
                                        onOpenUrl = ::openUrlInBrowser,
                                        sanitizeRepoName = ::sanitizeRepoName
                                    )

                                    DesktopTab.SETTINGS -> SettingsTab(
                                        profile = profile,
                                        tokenInput = tokenInput,
                                        onTokenChange = { tokenInput = it },
                                        oauthClientIdInput = oauthClientIdInput,
                                        onOAuthClientIdChange = { oauthClientIdInput = it },
                                        oauthPrompt = oauthPrompt,
                                        onStartOAuth = {
                                            val cid = oauthClientIdInput.trim()
                                            if (cid.isBlank()) {
                                                pushToast("أدخل OAuth Client ID أولاً.", ToastType.ERROR)
                                                return@SettingsTab
                                            }
                                            scope.launch {
                                                isBusy = true
                                                client.startOAuthDeviceFlow(cid).onSuccess { prompt ->
                                                    oauthPrompt = prompt
                                                    copyToClipboard(prompt.userCode)
                                                    openUrlInBrowser(prompt.verificationUri)
                                                    pushToast("تم نسخ الرمز ${prompt.userCode} وفتح المتصفح.", ToastType.INFO)
                                                    client.pollOAuthDeviceToken(cid, prompt).onSuccess { newToken ->
                                                        tokenInput = newToken
                                                        oauthPrompt = null
                                                        client.verifyToken(newToken).onSuccess { p ->
                                                            profile = p
                                                            config = config.copy(token = newToken, oauthClientId = cid)
                                                            client.saveConfig(config)
                                                            refreshRepos()
                                                            pushToast("تم ربط حساب ‎@${p.login}!", ToastType.SUCCESS)
                                                        }
                                                    }.onFailure { err ->
                                                        oauthPrompt = null
                                                        pushToast(err.message ?: "فشل OAuth", ToastType.ERROR)
                                                    }
                                                }.onFailure { err ->
                                                    pushToast(err.message ?: "فشل بدء OAuth", ToastType.ERROR)
                                                }
                                                isBusy = false
                                            }
                                        },
                                        availableUpdate = availableUpdate,
                                        isCheckingUpdate = isCheckingUpdate,
                                        updateProgress = updateProgress,
                                        onCheckUpdates = { performUpdateCheck(silent = false) },
                                        onOpenUpdateModal = { showUpdateModal = true },
                                        onOpenWhatsNew = { openWhatsNewModal("") },
                                        downloadsDir = config.downloadsDir,
                                        onPickDownloadsDir = { dir ->
                                            config = config.copy(downloadsDir = dir)
                                            client.saveConfig(config)
                                            pushToast("تم تحديث مجلد التنزيلات.", ToastType.SUCCESS)
                                        },
                                        onSaveAndVerify = {
                                            scope.launch {
                                                isBusy = true
                                                client.verifyToken(tokenInput.trim()).onSuccess { p ->
                                                    profile = p
                                                    config = config.copy(token = tokenInput.trim(), oauthClientId = oauthClientIdInput.trim())
                                                    client.saveConfig(config)
                                                    refreshRepos()
                                                    pushToast("تم حفظ الإعدادات بنجاح!", ToastType.SUCCESS)
                                                }.onFailure { err ->
                                                    pushToast(err.message ?: "فشل التحقق", ToastType.ERROR)
                                                }
                                                isBusy = false
                                            }
                                        },
                                        onLogout = {
                                            client.clearSession()
                                            config = client.loadConfig()
                                            tokenInput = ""
                                            profile = null
                                            repos = emptyList()
                                            selectedRepo = null
                                            statusMessage = null
                                            pushToast("تم تسجيل الخروج.", ToastType.INFO)
                                        },
                                        onPickFolder = { pickFileOrDirectory(selectFolder = true) },
                                        onCopyText = ::copyToClipboard,
                                        onOpenUrl = ::openUrlInBrowser
                                    )
                                }
                            }
                        }
                    }
                }
            }

        }

        // Ctrl+K Command Palette Overlay (Screen 7)
        AnimatedVisibility(
            visible = showCommandPalette && isLoggedIn,
            enter = fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.96f),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.96f)
        ) {
            CommandPaletteOverlay(
                repos = repos,
                onDismiss = { showCommandPalette = false },
                onSelectTab = { tab ->
                    selectedTab = tab
                    showCommandPalette = false
                },
                onSelectRepo = { repo ->
                    selectedRepo = repo
                    config = config.copy(lastRepoFullName = repo.fullName)
                    client.saveConfig(config)
                    showCommandPalette = false
                    pushToast("تم التبديل إلى ${repo.name}", ToastType.INFO)
                },
                onRefreshRepos = {
                    showCommandPalette = false
                    refreshRepos()
                },
                onCheckUpdates = {
                    showCommandPalette = false
                    performUpdateCheck(silent = false)
                },
                onOpenWhatsNew = {
                    showCommandPalette = false
                    openWhatsNewModal("")
                }
            )
        }

        // What's New After Update Modal
        AnimatedVisibility(
            visible = showWhatsNewModal,
            enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.96f),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.96f)
        ) {
            WhatsNewModalDialog(
                previousVersion = previousVersionForWhatsNew,
                release = whatsNewRelease,
                isLoading = isLoadingWhatsNew,
                onDismiss = { dismissWhatsNewModal() },
                onOpenReleasesPage = {
                    val url = whatsNewRelease?.htmlUrl
                        ?: "https://github.com/${BuildDesktopConfig.UPDATE_REPO}/releases"
                    openUrlInBrowser(url)
                }
            )
        }

        // App Update Modal (Screen 8)
        AnimatedVisibility(
            visible = showUpdateModal && availableUpdate != null,
            enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.96f),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.96f)
        ) {
            availableUpdate?.let { rel ->
                AppUpdateModalDialog(
                    release = rel,
                    updateProgress = updateProgress,
                    onDismiss = { if (updateProgress == null) showUpdateModal = false },
                    onInstall = { installAvailableUpdate(rel) },
                    onOpenGitHub = { openUrlInBrowser(rel.htmlUrl) }
                )
            }
        }

        // Full-Window Drag & Drop Overlay
        AnimatedVisibility(
            visible = isDraggingOver && isLoggedIn,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DesktopColors.Background.copy(alpha = 0.84f))
                    .border(2.dp, DesktopColors.BrandIndigoLight, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = DesktopColors.Surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight),
                    shadowElevation = 24.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.CloudUpload, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(40.dp))
                        Text("أفلت مجلد المشروع أو ملف ZIP هنا", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("سيتم فحص نوع المشروع وتجهيزه للرفع تلقائياً", color = DesktopColors.TextSecondary, fontSize = 12.5.sp)
                    }
                }
            }
        }

        if (showSettingsModal) {
            AntigravitySettingsModal(
                config = config,
                profile = profile,
                availableUpdate = availableUpdate,
                isCheckingUpdates = isCheckingUpdate,
                onCheckUpdates = { performUpdateCheck(silent = false) },
                onOpenUpdateDialog = { showSettingsModal = false; showUpdateModal = true },
                onSaveConfig = { updated ->
                    config = updated
                    tokenInput = updated.token
                    oauthClientIdInput = updated.oauthClientId
                    client.saveConfig(updated)
                    pushToast("تم حفظ الإعدادات بنجاح!", ToastType.SUCCESS)
                },
                onStartOAuth = {
                    showSettingsModal = false
                    selectedTab = DesktopTab.SETTINGS
                },
                onLogout = {
                    client.clearSession()
                    config = client.loadConfig()
                    tokenInput = ""
                    profile = null
                    repos = emptyList()
                    selectedRepo = null
                    showSettingsModal = false
                    pushToast("تم تسجيل الخروج.", ToastType.INFO)
                },
                onPickDownloadsDir = { pickFileOrDirectory(selectFolder = true) },
                onShowWhatsNew = { showSettingsModal = false; openWhatsNewModal("") },
                onDismiss = {
                    settingsModalSection = "general"
                    showSettingsModal = false
                },
                cliStatuses = cliStatuses,
                initialSection = settingsModalSection,
                onRefreshClis = ::refreshCliStatuses,
                onCopyText = { txt ->
                    copyToClipboard(txt)
                    pushToast("تم النسخ إلى الحافظة", ToastType.SUCCESS)
                }
            )
        }

        // Floating Obsidian Toast Stack (Screen 7)
        ToastHostOverlay(
            toasts = toasts,
            onDismiss = { id -> toasts = toasts.filterNot { it.id == id } },
            modifier = Modifier.align(Alignment.BottomStart)
        )
    }
}

@Composable
private fun SidebarNavItem(
    tab: DesktopTab,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: String? = null,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) DesktopColors.SurfaceVariant else Color.Transparent,
        animationSpec = tween(120)
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) DesktopColors.TextPrimary else DesktopColors.TextSecondary,
        animationSpec = tween(120)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .then(
                if (selected) Modifier.border(1.dp, DesktopColors.Border, RoundedCornerShape(6.dp))
                else Modifier
            )
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(vertical = 6.dp)
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(DesktopColors.Primary)
            )
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    icon,
                    contentDescription = tab.title,
                    tint = if (selected) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = tab.title,
                    color = textColor,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 12.5.sp
                )
            }
            if (badgeCount != null) {
                Text(
                    text = badgeCount,
                    color = DesktopColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            } else {
                Text(
                    text = tab.shortcut,
                    color = DesktopColors.TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun CommandPaletteOverlay(
    repos: List<RepoItem>,
    onDismiss: () -> Unit,
    onSelectTab: (DesktopTab) -> Unit,
    onSelectRepo: (RepoItem) -> Unit,
    onRefreshRepos: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenWhatsNew: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    data class PaletteEntry(
        val label: String,
        val shortcut: String,
        val icon: ImageVector,
        val accent: Boolean = false,
        val onRun: () -> Unit
    )

    val commands = remember(repos) {
        listOf(
            PaletteEntry("استوديو البناء السحابي (مشروع جديد)", "Ctrl+1", Icons.Default.Bolt, accent = true) { onSelectTab(DesktopTab.HOME) },
            PaletteEntry("تحديث مشروع محدد وإكمال العمل عليه", "Ctrl+2", Icons.Default.DriveFolderUpload, accent = true) { onSelectTab(DesktopTab.UPDATE_PROJECT) },
            PaletteEntry("مستودعات GitHub والمشاريع", "Ctrl+3", Icons.Default.FolderCopy) { onSelectTab(DesktopTab.REPOS) },
            PaletteEntry("سجلات البناء والطرفية", "Ctrl+4", Icons.Default.Terminal) { onSelectTab(DesktopTab.RUNS) },
            PaletteEntry("إدارة المواقع (GitHub Pages)", "Ctrl+5", Icons.Default.Public) { onSelectTab(DesktopTab.PAGES) },
            PaletteEntry("الإعدادات", "Ctrl+6", Icons.Default.Settings) { onSelectTab(DesktopTab.SETTINGS) },
            PaletteEntry("مزامنة المستودعات الآن", "Sync", Icons.Default.Refresh) { onRefreshRepos() },
            PaletteEntry("فحص تحديثات BuildBox", "Update", Icons.Default.SystemUpdate) { onCheckUpdates() },
            PaletteEntry("عرض ما الجديد في هذا الإصدار", "Notes", Icons.Default.NewReleases) { onOpenWhatsNew() }
        ) + repos.take(12).map { r ->
            PaletteEntry("تبديل المشروع: ${r.name}", if (r.isPrivate) "Private" else "Public", Icons.Default.Code) {
                onSelectRepo(r)
            }
        }
    }

    val filtered = remember(query, commands) {
        if (query.isBlank()) commands.take(8)
        else commands.filter { it.label.contains(query, ignoreCase = true) }.take(10)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            shadowElevation = 28.dp,
            modifier = Modifier
                .padding(top = 84.dp)
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .clickable(enabled = false) {}
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DesktopColors.Background.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Search, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(18.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("اكتب أمراً أو اسم مشروع...", color = DesktopColors.TextSecondary, fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = DesktopColors.TextPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(DesktopColors.BrandIndigoLight),
                            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                        )
                    }
                    DesktopKbdBadge("ESC")
                }

                HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (query.isBlank()) "الأوامر والمشاريع المقترحة" else "نتائج البحث (${filtered.size})",
                        color = DesktopColors.TextSecondary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    if (filtered.isEmpty()) {
                        Text(
                            "لا توجد نتائج مطابقة.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    } else {
                        filtered.forEach { item ->
                            Surface(
                                color = if (item.accent && query.isBlank()) DesktopColors.SurfaceVariant else Color.Transparent,
                                shape = RoundedCornerShape(6.dp),
                                border = if (item.accent && query.isBlank()) BorderStroke(1.dp, DesktopColors.Border) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable(onClick = item.onRun)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            item.icon,
                                            contentDescription = null,
                                            tint = if (item.accent) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(item.label, color = DesktopColors.TextPrimary, fontSize = 12.5.sp)
                                    }
                                    DesktopKbdBadge(item.shortcut)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun pickFileOrDirectory(selectFolder: Boolean): File? {
    val isWindows = System.getProperty("os.name").lowercase().contains("win")
    if (!selectFolder) {
        return try {
            val fd = java.awt.FileDialog(null as java.awt.Frame?, "اختر ملف ZIP للمشروع", java.awt.FileDialog.LOAD).apply {
                file = "*.zip"
                setFilenameFilter { _, name -> name.endsWith(".zip", ignoreCase = true) }
                isVisible = true
            }
            val dir = fd.directory
            val file = fd.file
            if (dir != null && file != null) File(dir, file) else null
        } catch (_: Exception) {
            null
        }
    }

    if (isWindows) {
        try {
            val psScript = """
                Add-Type -AssemblyName System.Windows.Forms
                [System.Windows.Forms.Application]::EnableVisualStyles()
                [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
                ${'$'}dlg = New-Object System.Windows.Forms.FolderBrowserDialog
                ${'$'}dlg.Description = 'Select Project Folder'
                ${'$'}dlg.UseDescriptionForTitle = ${'$'}true
                ${'$'}dlg.ShowNewFolderButton = ${'$'}true
                if (${'$'}dlg.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) {
                    Write-Output ${'$'}dlg.SelectedPath
                }
            """.trimIndent()
            val proc = ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-Command", psScript)
                .redirectErrorStream(false)
                .start()
            val selected = proc.inputStream.bufferedReader(Charsets.UTF_8).readText().trim()
            proc.waitFor()
            if (selected.isNotBlank()) return File(selected)
            return null
        } catch (_: Exception) {
        }
    }

    return try {
        javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName())
        val chooser = JFileChooser().apply {
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            dialogTitle = "اختر مجلد المشروع"
        }
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
    } catch (_: Exception) {
        null
    }
}

private fun sanitizeRepoName(raw: String): String {
    return raw.trim()
        .replace(Regex("""[^A-Za-z0-9._-]+"""), "-")
        .trim('-')
}

private fun copyToClipboard(text: String) {
    try {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    } catch (_: Exception) {
    }
}

private fun openUrlInBrowser(url: String) {
    try {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().browse(URI(url))
        }
    } catch (_: Exception) {
    }
}

@Composable
private fun WindowControlIcon(
    icon: ImageVector,
    hoverBg: Color,
    hoverTint: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isHovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(if (isHovered) hoverBg else Color.Transparent, tween(120))
    val tint by animateColorAsState(if (isHovered) hoverTint else DesktopColors.TextSecondary, tween(120))

    Box(
        modifier = Modifier
            .size(width = 28.dp, height = 24.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(interaction)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
    }
}
