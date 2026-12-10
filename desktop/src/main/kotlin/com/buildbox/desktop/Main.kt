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
import kotlinx.coroutines.delay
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

    val windowState = rememberWindowState(
        size = DpSize(1320.dp, 840.dp),
        position = WindowPosition(Alignment.Center)
    )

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
    var expandedSidebarRepo by remember { mutableStateOf<String?>(null) }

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
                        // Antigravity Project-Tree Sidebar (248dp)
                        Column(
                            modifier = Modifier
                                .width(248.dp)
                                .fillMaxHeight()
                                .background(DesktopColors.SidebarBg)
                                .padding(horizontal = 10.dp, vertical = 10.dp),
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
                                    val toolItems = listOf(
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
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    items(repos.take(12), key = { it.fullName }) { repo ->
                                        val isCurrent = selectedRepo?.fullName == repo.fullName
                                        val isExpanded = expandedSidebarRepo == repo.fullName || isCurrent
                                        Column {
                                            Surface(
                                                color = if (isCurrent) DesktopColors.SurfaceVariant.copy(alpha = 0.6f) else Color.Transparent,
                                                shape = RoundedCornerShape(7.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .pointerHoverIcon(PointerIcon.Hand)
                                                    .clickable {
                                                        selectedRepo = repo
                                                        config = config.copy(lastRepoFullName = repo.fullName)
                                                        client.saveConfig(config)
                                                        expandedSidebarRepo = if (expandedSidebarRepo == repo.fullName) null else repo.fullName
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(
                                                            if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                                                            null,
                                                            tint = if (isCurrent) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            repo.name,
                                                            color = if (isCurrent) DesktopColors.TextPrimary else DesktopColors.TextSecondary,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 11.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        repo.updatedAt.take(10).takeLast(5),
                                                        color = DesktopColors.TextMuted,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                            if (isExpanded) {
                                                Column(
                                                    modifier = Modifier.padding(start = 18.dp, top = 2.dp, bottom = 4.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    val subLinks = listOf(
                                                        Triple("مساحة العمل", DesktopTab.HOME, DesktopColors.BrandIndigoLight),
                                                        Triple("السجلات والبناء", DesktopTab.RUNS, DesktopColors.SuccessGreen),
                                                        Triple("الإصدارات (Releases)", DesktopTab.RELEASES, DesktopColors.WarningAmber),
                                                        Triple("المواقع (Pages)", DesktopTab.PAGES, DesktopColors.TextSecondary)
                                                    )
                                                    subLinks.forEach { (label, targetTab, dotColor) ->
                                                        val subActive = isCurrent && selectedTab == targetTab
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(if (subActive) DesktopColors.SelectedCardBg else Color.Transparent)
                                                                .pointerHoverIcon(PointerIcon.Hand)
                                                                .clickable {
                                                                    selectedRepo = repo
                                                                    selectedTab = targetTab
                                                                }
                                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                label,
                                                                color = if (subActive) DesktopColors.TextPrimary else DesktopColors.TextMuted,
                                                                fontSize = 11.sp
                                                            )
                                                            Box(
                                                                modifier = Modifier.size(5.dp).clip(CircleShape).background(dotColor.copy(alpha = 0.85f))
                                                            )
                                                        }
                                                    }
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
                                        onOpenUrl = ::openUrlInBrowser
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

            // 3. Bottom IDE Status Bar (26dp)
            HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(DesktopColors.Surface)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isLoggedIn) DesktopColors.SuccessGreen else DesktopColors.WarningAmber)
                        )
                        Text(
                            text = if (isLoggedIn) "متصل بـ GitHub Actions" else "غير متصل بـ GitHub",
                            color = DesktopColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    if (isLoggedIn) {
                        selectedRepo?.let { r ->
                            Text(
                                text = "branch: ${r.defaultBranch}",
                                color = DesktopColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = "${repos.size} repos synced",
                            color = DesktopColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "v${BuildDesktopConfig.APP_VERSION}",
                        color = DesktopColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                    Text(
                        "UTF-8",
                        color = DesktopColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                    Text(
                        "RTL/AR",
                        color = DesktopColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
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
                onDismiss = { showSettingsModal = false }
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
