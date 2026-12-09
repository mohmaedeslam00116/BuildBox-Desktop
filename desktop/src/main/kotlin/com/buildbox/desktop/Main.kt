package com.buildbox.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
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
        size = DpSize(1180.dp, 780.dp),
        position = WindowPosition(Alignment.Center)
    )

    val logoBitmap = remember { loadBuildBoxLogo() }
    val logoPainter = remember(logoBitmap) { logoBitmap?.let { BitmapPainter(it) } }

    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "BuildBox Desktop — مصنع التطبيقات والمواقع",
        icon = logoPainter
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = DesktopColors.BrandIndigo,
                    secondary = DesktopColors.BrandTeal,
                    background = DesktopColors.Background,
                    surface = DesktopColors.Surface,
                    surfaceVariant = DesktopColors.SurfaceVariant,
                    onBackground = DesktopColors.TextPrimary,
                    onSurface = DesktopColors.TextPrimary,
                    onPrimary = Color.White,
                    error = DesktopColors.ErrorRed
                )
            ) {
                BuildBoxDesktopApp()
            }
        }
    }
}

@Composable
fun BuildBoxDesktopApp() {
    val client = remember { GitHubDesktopClient() }
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(client.loadConfig()) }
    var tokenInput by remember { mutableStateOf(config.token) }
    var oauthClientIdInput by remember {
        mutableStateOf(config.oauthClientId.ifBlank { BuildDesktopConfig.OAUTH_CLIENT_ID })
    }
    var oauthPrompt by remember { mutableStateOf<OAuthDevicePrompt?>(null) }
    var availableUpdate by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf<Int?>(null) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var repos by remember { mutableStateOf<List<RepoItem>>(emptyList()) }
    var selectedRepo by remember { mutableStateOf<RepoItem?>(null) }
    var selectedTab by remember { mutableStateOf(DesktopTab.HOME) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    fun performUpdateCheck(silent: Boolean) {
        scope.launch {
            isCheckingUpdate = true
            client.checkForUpdates(config.token.ifBlank { null }).onSuccess { rel ->
                if (rel != null && client.isNewerVersion(rel.version)) {
                    availableUpdate = rel
                    if (!silent) statusMessage = "يتوفر إصدار جديد: ${rel.tagName}"
                } else {
                    availableUpdate = null
                    if (!silent) statusMessage = "أنت تستخدم أحدث إصدار (${BuildDesktopConfig.APP_VERSION})."
                }
            }.onFailure { err ->
                if (!silent) statusMessage = err.message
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
            statusMessage = "جاري تحميل التحديث $name..."
            client.downloadUpdateAsset(url, name, config.token.ifBlank { null }) { pct ->
                updateProgress = pct
            }.onSuccess { file ->
                updateProgress = null
                client.launchUpdateAndExit(file) { dir ->
                    statusMessage = "تم تحميل التحديث في: ${file.absolutePath}"
                    try {
                        if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dir)
                    } catch (_: Exception) {}
                }
            }.onFailure { err ->
                updateProgress = null
                statusMessage = err.message
            }
        }
    }

    LaunchedEffect(Unit) {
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
                statusMessage = "تم تحديث ${list.size} مستودعاً."
            }.onFailure {
                statusMessage = it.message
            }
            isBusy = false
        }
    }

    if (profile == null && config.token.isBlank() && !isBusy) {
        ConnectGitHubDesktopScreen(
            hasBuiltInOAuth = oauthClientIdInput.isNotBlank(),
            oauthPrompt = oauthPrompt,
            tokenInput = tokenInput,
            onTokenChange = { tokenInput = it },
            statusMessage = statusMessage,
            onStartOAuth = {
                val cid = oauthClientIdInput.trim()
                if (cid.isBlank()) {
                    statusMessage = "اضغط على «إنشاء Token جاهز» بالأسفل أو أضف OAUTH_CLIENT_ID في أسرار المستودع."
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
                                statusMessage = "تم تسجيل الدخول بحساب @${p.login} بنجاح!"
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
                        statusMessage = "تم تسجيل الدخول بحساب @${p.login} بنجاح!"
                        selectedTab = DesktopTab.HOME
                    }.onFailure { err ->
                        statusMessage = err.message
                    }
                    isBusy = false
                }
            }
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(DesktopColors.Background)
    ) {
        // RTL Navigation Rail
        NavigationRail(
            modifier = Modifier
                .fillMaxHeight()
                .width(104.dp)
                .background(DesktopColors.Surface),
            containerColor = DesktopColors.Surface,
            header = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 16.dp)
                ) {
                    val headerLogo = remember { loadBuildBoxLogo() }
                    if (headerLogo != null) {
                        androidx.compose.foundation.Image(
                            bitmap = headerLogo,
                            contentDescription = "BuildBox",
                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(DesktopColors.BrandIndigo),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.RocketLaunch, contentDescription = "BuildBox", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "BuildBox",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        "Windows",
                        color = DesktopColors.BrandTealLight,
                        fontSize = 10.sp
                    )
                }
            }
        ) {
            val navItems = listOf(
                DesktopTab.HOME to Icons.Default.CloudUpload,
                DesktopTab.REPOS to Icons.Default.FolderCopy,
                DesktopTab.RUNS to Icons.Default.Build,
                DesktopTab.PAGES to Icons.Default.Language,
                DesktopTab.SETTINGS to Icons.Default.Settings
            )
            navItems.forEach { (tab, icon) ->
                NavigationRailItem(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    icon = { Icon(icon, contentDescription = tab.title) },
                    label = { Text(tab.title, fontSize = 11.sp, maxLines = 1) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = DesktopColors.BrandIndigoLight,
                        indicatorColor = DesktopColors.BrandIndigo,
                        unselectedIconColor = DesktopColors.TextSecondary,
                        unselectedTextColor = DesktopColors.TextSecondary
                    )
                )
            }
        }

        VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

        // Main Content Area
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Top Status Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DesktopColors.Surface)
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = selectedTab.title,
                        color = DesktopColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (profile != null) {
                            "متصل بحساب: @${profile!!.login} (${repos.size} مستودع)"
                        } else {
                            "غير متصل بـ GitHub — أضف Token من الإعدادات"
                        },
                        color = if (profile != null) DesktopColors.BrandTealLight else DesktopColors.WarningAmber,
                        fontSize = 12.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = DesktopColors.BrandIndigoLight
                        )
                    }
                    if (selectedRepo != null) {
                        Surface(
                            color = DesktopColors.SurfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DesktopColors.Border)
                        ) {
                            Text(
                                text = "المشروع النشط: ${selectedRepo!!.name}",
                                color = DesktopColors.TextPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { refreshRepos() },
                        enabled = config.token.isNotBlank() && !isBusy,
                        border = BorderStroke(1.dp, DesktopColors.Border)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تحديث", fontSize = 12.sp)
                    }
                }
            }

            availableUpdate?.let { rel ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DesktopColors.BrandIndigo.copy(alpha = 0.25f))
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = DesktopColors.BrandTealLight)
                        Text(
                            "يتوفر تحديث جديد (${rel.tagName}) — الإصدار الحالي ${BuildDesktopConfig.APP_VERSION}",
                            color = DesktopColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (updateProgress != null) {
                            Text("جاري التحميل ${updateProgress}%", color = DesktopColors.BrandTealLight, fontSize = 12.sp)
                        } else {
                            Button(
                                onClick = { installAvailableUpdate(rel) },
                                colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("تحديث الآن", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { openUrlInBrowser(rel.htmlUrl) }) {
                                Text("عرض الملاحظات", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DesktopColors.SurfaceVariant)
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(statusMessage!!, color = DesktopColors.TextPrimary, fontSize = 12.sp)
                    IconButton(onClick = { statusMessage = null }, modifier = Modifier.size(20.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = DesktopColors.TextSecondary)
                    }
                }
            }

            HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp)) {
                when (selectedTab) {
                    DesktopTab.HOME -> HomeUploadTab(
                        client = client,
                        token = config.token,
                        profile = profile,
                        onRepoCreatedOrSelected = { repo ->
                            selectedRepo = repo
                            config = config.copy(lastRepoFullName = repo.fullName)
                            client.saveConfig(config)
                            refreshRepos()
                        },
                        onGoToRuns = { selectedTab = DesktopTab.RUNS },
                        onNeedAuth = { selectedTab = DesktopTab.SETTINGS }
                    )

                    DesktopTab.REPOS -> ReposTab(
                        client = client,
                        token = config.token,
                        repos = repos,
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
                        onStatus = { statusMessage = it }
                    )

                    DesktopTab.RUNS -> RunsAndLogsTab(
                        client = client,
                        token = config.token,
                        repo = selectedRepo,
                        downloadsDir = File(config.downloadsDir.ifBlank { client.defaultDownloadsDir().absolutePath }),
                        onStatus = { statusMessage = it }
                    )

                    DesktopTab.PAGES -> PagesTab(
                        client = client,
                        token = config.token,
                        repos = repos,
                        selectedRepo = selectedRepo,
                        onSelectRepo = { selectedRepo = it },
                        onStatus = { statusMessage = it }
                    )

                    DesktopTab.SETTINGS -> SettingsTab(
                        tokenInput = tokenInput,
                        onTokenChange = { tokenInput = it },
                        oauthClientIdInput = oauthClientIdInput,
                        onOAuthClientIdChange = { oauthClientIdInput = it },
                        oauthPrompt = oauthPrompt,
                        availableUpdate = availableUpdate,
                        isCheckingUpdate = isCheckingUpdate,
                        updateProgress = updateProgress,
                        onCheckUpdates = { performUpdateCheck(silent = false) },
                        onInstallUpdate = { installAvailableUpdate(it) },
                        onStartOAuth = {
                            val cid = oauthClientIdInput.trim()
                            if (cid.isBlank()) {
                                statusMessage = "أدخل OAuth Client ID الخاص بتطبيق GitHub أولاً."
                                return@SettingsTab
                            }
                            scope.launch {
                                isBusy = true
                                client.startOAuthDeviceFlow(cid).onSuccess { prompt ->
                                    oauthPrompt = prompt
                                    copyToClipboard(prompt.userCode)
                                    openUrlInBrowser(prompt.verificationUri)
                                    statusMessage = "تم نسخ الرمز ${prompt.userCode} وفتح المتصفح للموافقة..."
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
                                            statusMessage = "تم تسجيل الدخول عبر OAuth بحساب @${p.login}!"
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
                        downloadsDir = config.downloadsDir,
                        onPickDownloadsDir = { dir ->
                            config = config.copy(downloadsDir = dir)
                            client.saveConfig(config)
                        },
                        onSaveAndVerify = {
                            scope.launch {
                                isBusy = true
                                client.verifyToken(tokenInput.trim()).onSuccess { p ->
                                    profile = p
                                    config = config.copy(
                                        token = tokenInput.trim(),
                                        oauthClientId = oauthClientIdInput.trim()
                                    )
                                    client.saveConfig(config)
                                    client.listRepos(config.token).onSuccess { list ->
                                        repos = list
                                        selectedRepo = list.firstOrNull()
                                    }
                                    statusMessage = "تم ربط حساب @${p.login} بنجاح!"
                                    selectedTab = DesktopTab.HOME
                                }.onFailure { err ->
                                    statusMessage = err.message
                                }
                                isBusy = false
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeUploadTab(
    client: GitHubDesktopClient,
    token: String,
    profile: UserProfile?,
    onRepoCreatedOrSelected: (RepoItem) -> Unit,
    onGoToRuns: () -> Unit,
    onNeedAuth: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var repoName by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(true) }
    var outputType by remember { mutableStateOf(BuildOutputType.WINDOWS_APP) }
    var skipCi by remember { mutableStateOf(false) }
    var selectedPath by remember { mutableStateOf("") }
    var uploadLogs by remember { mutableStateOf<List<String>>(emptyList()) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadDone by remember { mutableStateOf(false) }

    if (token.isBlank() || profile == null) {
        EmptyStateCard(
            icon = Icons.Default.Key,
            title = "يلزم ربط حساب GitHub أولاً",
            subtitle = "أدخل رمز Personal Access Token (PAT) في الإعدادات للبدء ببناء تطبيقات الأندرويد والويندوز.",
            buttonText = "الذهاب إلى الإعدادات",
            onClick = onNeedAuth
        )
        return
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Left Form Column
        Surface(
            modifier = Modifier.weight(1.2f).fillMaxHeight(),
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, DesktopColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "1. اختيار ملفات المشروع (.zip أو مجلد)",
                    color = DesktopColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = selectedPath,
                        onValueChange = { selectedPath = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("مسار ملف ZIP أو مجلد المشروع") },
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            pickFileOrDirectory(selectFolder = false)?.let {
                                selectedPath = it.absolutePath
                                if (repoName.isBlank()) {
                                    repoName = sanitizeRepoName(it.nameWithoutExtension)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.SurfaceVariant)
                    ) {
                        Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ملف ZIP")
                    }
                    Button(
                        onClick = {
                            pickFileOrDirectory(selectFolder = true)?.let {
                                selectedPath = it.absolutePath
                                if (repoName.isBlank()) {
                                    repoName = sanitizeRepoName(it.name)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.SurfaceVariant)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("مجلد")
                    }
                }

                Text(
                    "2. إعدادات المستودع على GitHub",
                    color = DesktopColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = repoName,
                        onValueChange = { repoName = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("اسم المستودع (بالإنجليزية)") },
                        singleLine = true
                    )
                    FilterChip(
                        selected = isPrivate,
                        onClick = { isPrivate = true },
                        label = { Text("خاص") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = !isPrivate,
                        onClick = { isPrivate = false },
                        label = { Text("عام") },
                        leadingIcon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                Text(
                    "3. نوع البناء المطلوب",
                    color = DesktopColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BuildOutputType.entries.forEach { type ->
                        val selected = outputType == type
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { outputType = type },
                            color = if (selected) DesktopColors.BrandIndigo.copy(alpha = 0.22f) else DesktopColors.SurfaceVariant,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) DesktopColors.BrandIndigoLight else DesktopColors.Border
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    type.label,
                                    color = DesktopColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    type.subtitle,
                                    color = DesktopColors.TextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "رفع الكود فقط بدون تشغيل البناء ([skip ci])",
                            color = DesktopColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "مفيد لحفظ تعديلات الكود دون استهلاك دقائق GitHub Actions.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Switch(checked = skipCi, onCheckedChange = { skipCi = it })
                }

                Button(
                    onClick = {
                        val file = File(selectedPath.trim())
                        val cleanName = sanitizeRepoName(repoName)
                        if (!file.exists()) {
                            uploadLogs = uploadLogs + "خطأ: المسار المحدد غير موجود."
                            return@Button
                        }
                        if (cleanName.isBlank()) {
                            uploadLogs = uploadLogs + "خطأ: أدخل اسم مستودع صالح بالإنجليزية."
                            return@Button
                        }
                        scope.launch {
                            isUploading = true
                            uploadDone = false
                            uploadLogs = listOf("بدء تجهيز المستودع: $cleanName...")
                            val repoResult = client.createRepo(
                                token = token,
                                name = cleanName,
                                isPrivate = isPrivate,
                                description = "Created with BuildBox Desktop"
                            )
                            val targetRepo = repoResult.getOrElse { err ->
                                // If repo already exists, try listing and picking it
                                val existing = client.listRepos(token).getOrNull()
                                    ?.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                                if (existing != null) {
                                    uploadLogs = uploadLogs + "المستودع موجود مسبقاً — سيتم الرفع إليه."
                                    existing
                                } else {
                                    uploadLogs = uploadLogs + "فشل: ${err.message}"
                                    isUploading = false
                                    return@launch
                                }
                            }
                            onRepoCreatedOrSelected(targetRepo)

                            client.pushProject(
                                token = token,
                                owner = targetRepo.owner,
                                repo = targetRepo.name,
                                branch = targetRepo.defaultBranch,
                                sourcePath = file,
                                outputType = outputType,
                                isPagesOnly = false,
                                skipCi = skipCi,
                                onLog = { msg -> uploadLogs = uploadLogs + msg }
                            ).onSuccess {
                                uploadDone = true
                            }.onFailure { err ->
                                uploadLogs = uploadLogs + "خطأ أثناء الرفع: ${err.message}"
                            }
                            isUploading = false
                        }
                    },
                    enabled = !isUploading && selectedPath.isNotBlank() && repoName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandIndigo),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isUploading) "جاري الرفع والتشغيل..." else "رفع وبدء البناء السحابي",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Right Live Console Column
        Surface(
            modifier = Modifier.weight(0.8f).fillMaxHeight(),
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, DesktopColors.Border)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "سجل الرفع الفوري",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    if (uploadDone) {
                        TextButton(onClick = onGoToRuns) {
                            Text("متابعة البناء ←", color = DesktopColors.BrandTealLight)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DesktopColors.Background)
                        .padding(12.dp)
                ) {
                    if (uploadLogs.isEmpty()) {
                        Text(
                            "اختر مجلداً أو ملف ZIP واضغط على زر الرفع لمتابعة تفاصيل العملية هنا.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(uploadLogs) { line ->
                                Text(
                                    text = "• $line",
                                    color = DesktopColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReposTab(
    client: GitHubDesktopClient,
    token: String,
    repos: List<RepoItem>,
    selectedRepo: RepoItem?,
    onSelectRepo: (RepoItem) -> Unit,
    onOpenRuns: (RepoItem) -> Unit,
    onStatus: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }

    if (token.isBlank()) {
        EmptyStateCard(
            icon = Icons.Default.FolderOff,
            title = "لا يوجد اتصال بـ GitHub",
            subtitle = "قم بتسجيل الدخول أولاً من تبويب الإعدادات.",
            buttonText = "حسناً",
            onClick = {}
        )
        return
    }

    val filtered = repos.filter {
        search.isBlank() || it.name.contains(search, ignoreCase = true) || it.description.contains(search, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("ابحث في مستودعاتك...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.fullName }) { repo ->
                val isSelected = selectedRepo?.fullName == repo.fullName
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectRepo(repo) },
                    color = if (isSelected) DesktopColors.BrandIndigo.copy(alpha = 0.16f) else DesktopColors.Surface,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) DesktopColors.BrandIndigoLight else DesktopColors.Border
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    repo.name,
                                    color = DesktopColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Surface(
                                    color = DesktopColors.SurfaceVariant,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        if (repo.isPrivate) "خاص" else "عام",
                                        color = DesktopColors.TextSecondary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (repo.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    repo.description,
                                    color = DesktopColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "الفرع: ${repo.defaultBranch} • آخر تحديث: ${repo.updatedAt}",
                                color = DesktopColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                pickFileOrDirectory(selectFolder = true)?.let { folder ->
                                    scope.launch {
                                        onStatus("جاري رفع الكود بدون تشغيل البناء [skip ci]...")
                                        client.pushProject(
                                            token = token,
                                            owner = repo.owner,
                                            repo = repo.name,
                                            branch = repo.defaultBranch,
                                            sourcePath = folder,
                                            outputType = null,
                                            isPagesOnly = false,
                                            skipCi = true,
                                            onLog = {}
                                        ).onSuccess {
                                            onStatus("تم تحديث كود ${repo.name} بنجاح [skip ci]")
                                        }.onFailure {
                                            onStatus("فشل التحديث: ${it.message}")
                                        }
                                    }
                                }
                            }) {
                                Text("تحديث الكود [skip ci]", fontSize = 12.sp)
                            }
                            Button(
                                onClick = { onOpenRuns(repo) },
                                colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal)
                            ) {
                                Text("السجلات", fontSize = 12.sp)
                            }
                            IconButton(onClick = { openUrlInBrowser(repo.htmlUrl) }) {
                                Icon(Icons.Default.OpenInNew, contentDescription = "فتح في المتصفح", tint = DesktopColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RunsAndLogsTab(
    client: GitHubDesktopClient,
    token: String,
    repo: RepoItem?,
    downloadsDir: File,
    onStatus: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var runs by remember { mutableStateOf<List<WorkflowRunItem>>(emptyList()) }
    var selectedRun by remember { mutableStateOf<WorkflowRunItem?>(null) }
    var artifacts by remember { mutableStateOf<List<ArtifactItem>>(emptyList()) }
    var analysis by remember { mutableStateOf<BuildErrorAnalysis?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    fun loadRuns() {
        if (token.isBlank() || repo == null) return
        scope.launch {
            isLoading = true
            client.listWorkflowRuns(token, repo.owner, repo.name).onSuccess {
                runs = it
            }.onFailure {
                onStatus(it.message ?: "تعذر جلب السجلات")
            }
            isLoading = false
        }
    }

    LaunchedEffect(repo?.fullName) {
        analysis = null
        artifacts = emptyList()
        selectedRun = null
        loadRuns()
    }

    if (repo == null) {
        EmptyStateCard(
            icon = Icons.Default.Build,
            title = "اختر مشروعاً أولاً",
            subtitle = "اختر أي مستودع من تبويب المشاريع لعرض عمليات البناء والمخرجات.",
            buttonText = "تحديث",
            onClick = { loadRuns() }
        )
        return
    }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // Runs List
        Surface(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, DesktopColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "عمليات البناء — ${repo.name}",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    IconButton(onClick = { loadRuns() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "تحديث", tint = DesktopColors.TextPrimary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (runs.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("لا توجد عمليات بناء مسجلة بعد.", color = DesktopColors.TextSecondary)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(runs, key = { it.id }) { run ->
                            val isSel = selectedRun?.id == run.id
                            val (statusColor, statusText) = when {
                                run.status != "completed" -> DesktopColors.WarningAmber to "قيد التنفيذ"
                                run.conclusion == "success" -> DesktopColors.SuccessGreen to "نجح"
                                run.conclusion == "failure" -> DesktopColors.ErrorRed to "فشل"
                                else -> DesktopColors.TextSecondary to (run.conclusion ?: run.status)
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedRun = run
                                        analysis = null
                                        artifacts = emptyList()
                                        scope.launch {
                                            if (run.conclusion == "success") {
                                                client.listArtifacts(token, repo.owner, repo.name, run.id)
                                                    .onSuccess { artifacts = it }
                                            } else if (run.conclusion == "failure") {
                                                client.fetchRunLogText(token, repo.owner, repo.name, run.id)
                                                    .onSuccess { raw ->
                                                        analysis = DesktopLogAnalyzer.analyze(raw, repo.name)
                                                    }
                                            }
                                        }
                                    },
                                color = if (isSel) DesktopColors.BrandIndigo.copy(alpha = 0.2f) else DesktopColors.SurfaceVariant,
                                border = BorderStroke(1.dp, if (isSel) DesktopColors.BrandIndigoLight else DesktopColors.Border),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(run.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("${run.createdAt} • ${run.headBranch}", color = DesktopColors.TextSecondary, fontSize = 11.sp)
                                    }
                                    Surface(
                                        color = statusColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            statusText,
                                            color = statusColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Details / Artifacts / Smart Error Extractor
        Surface(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, DesktopColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val run = selectedRun
                if (run == null) {
                    Text(
                        "اضغط على أي عملية بناء من القائمة لعرض الملفات الناتجة (APK / EXE) أو تحليل الأخطاء بالذكاء الاصطناعي.",
                        color = DesktopColors.TextSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(run.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        TextButton(onClick = { openUrlInBrowser(run.htmlUrl) }) {
                            Text("فتح على GitHub")
                        }
                    }

                    if (artifacts.isNotEmpty()) {
                        Text("الملفات الجاهزة للتحميل:", color = DesktopColors.BrandTealLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        artifacts.forEach { art ->
                            Surface(
                                color = DesktopColors.SurfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DesktopColors.Border)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(art.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("${art.sizeBytes / 1024} KB", color = DesktopColors.TextSecondary, fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                onStatus("جاري تحميل ${art.name}...")
                                                client.downloadArtifact(token, art, downloadsDir)
                                                    .onSuccess { file ->
                                                        onStatus("تم الحفظ في: ${file.absolutePath}")
                                                    }
                                                    .onFailure { err ->
                                                        onStatus("فشل التحميل: ${err.message}")
                                                    }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تحميل")
                                    }
                                }
                            }
                        }
                    }

                    analysis?.let { errInfo ->
                        Surface(
                            color = DesktopColors.ErrorRed.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DesktopColors.ErrorRed.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(errInfo.categoryTitle, color = DesktopColors.ErrorRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(errInfo.summaryArabic, color = DesktopColors.TextPrimary, fontSize = 12.sp)
                                Button(
                                    onClick = {
                                        copyToClipboard(errInfo.aiFixPrompt)
                                        onStatus("تم نسخ برومبت الإصلاح إلى الحافظة!")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandIndigo)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("نسخ برومبت الإصلاح للذكاء الاصطناعي")
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(DesktopColors.Background)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        errInfo.extractedLines.joinToString("\n"),
                                        color = DesktopColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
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
private fun PagesTab(
    client: GitHubDesktopClient,
    token: String,
    repos: List<RepoItem>,
    selectedRepo: RepoItem?,
    onSelectRepo: (RepoItem) -> Unit,
    onStatus: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pagesStatus by remember { mutableStateOf<PagesStatus?>(null) }
    var siteFolder by remember { mutableStateOf("") }
    var siteRepoName by remember { mutableStateOf(selectedRepo?.name ?: "") }

    LaunchedEffect(selectedRepo?.fullName) {
        if (token.isNotBlank() && selectedRepo != null) {
            siteRepoName = selectedRepo.name
            pagesStatus = client.getPagesStatus(token, selectedRepo.owner, selectedRepo.name)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, DesktopColors.Border)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("نشر موقع ثابت عبر GitHub Pages", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    "ارفع مجلد HTML/CSS/JS أو ملف ZIP لموقعك، وسيتم نشره تلقائياً على رابط github.io مجاني.",
                    color = DesktopColors.TextSecondary,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = siteRepoName,
                        onValueChange = { siteRepoName = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("اسم مستودع الموقع") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = siteFolder,
                        onValueChange = { siteFolder = it },
                        modifier = Modifier.weight(1.4f),
                        label = { Text("مسار مجلد الموقع أو ZIP") },
                        singleLine = true
                    )
                    Button(onClick = {
                        pickFileOrDirectory(selectFolder = true)?.let {
                            siteFolder = it.absolutePath
                            if (siteRepoName.isBlank()) siteRepoName = sanitizeRepoName(it.name)
                        }
                    }) {
                        Text("اختيار مجلد")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            val folder = File(siteFolder.trim())
                            val clean = sanitizeRepoName(siteRepoName)
                            if (token.isBlank() || !folder.exists() || clean.isBlank()) {
                                onStatus("تأكد من الاتصال بـ GitHub واختيار مجلد صحيح واسم مستودع.")
                                return@Button
                            }
                            scope.launch {
                                onStatus("جاري رفع ونشر الموقع...")
                                val repo = repos.firstOrNull { it.name.equals(clean, ignoreCase = true) }
                                    ?: client.createRepo(token, clean, isPrivate = false, description = "Static site via BuildBox Desktop").getOrNull()
                                if (repo == null) {
                                    onStatus("تعذر تجهيز المستودع.")
                                    return@launch
                                }
                                onSelectRepo(repo)
                                client.pushProject(
                                    token = token,
                                    owner = repo.owner,
                                    repo = repo.name,
                                    branch = repo.defaultBranch,
                                    sourcePath = folder,
                                    outputType = null,
                                    isPagesOnly = true,
                                    skipCi = false,
                                    onLog = {}
                                ).onSuccess {
                                    client.enableGitHubPages(token, repo.owner, repo.name, repo.defaultBranch)
                                        .onSuccess { url ->
                                            pagesStatus = PagesStatus(enabled = true, url = url, status = "building")
                                            onStatus("تم نشر الموقع على: $url")
                                        }
                                        .onFailure { onStatus(it.message ?: "فشل تفعيل Pages") }
                                }.onFailure { onStatus(it.message ?: "فشل رفع الملفات") }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal)
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("نشر وتفعيل GitHub Pages")
                    }

                    pagesStatus?.url?.let { liveUrl ->
                        OutlinedButton(onClick = { openUrlInBrowser(liveUrl) }) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("فتح الموقع: $liveUrl")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    tokenInput: String,
    onTokenChange: (String) -> Unit,
    oauthClientIdInput: String,
    onOAuthClientIdChange: (String) -> Unit,
    oauthPrompt: OAuthDevicePrompt?,
    availableUpdate: AppReleaseInfo?,
    isCheckingUpdate: Boolean,
    updateProgress: Int?,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: (AppReleaseInfo) -> Unit,
    onStartOAuth: () -> Unit,
    downloadsDir: String,
    onPickDownloadsDir: (String) -> Unit,
    onSaveAndVerify: () -> Unit
) {
    var showToken by remember { mutableStateOf(false) }

    Surface(
        color = DesktopColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DesktopColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("تسجيل الدخول السريع عبر GitHub OAuth", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = oauthClientIdInput,
                    onValueChange = onOAuthClientIdChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("GitHub OAuth Client ID") },
                    singleLine = true
                )
                Button(
                    onClick = onStartOAuth,
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ربط عبر المتصفح (OAuth)")
                }
            }

            if (oauthPrompt != null) {
                Surface(
                    color = DesktopColors.BrandIndigo.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("أدخل هذا الرمز في صفحة GitHub المفتوحة:", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                            Text(
                                oauthPrompt.userCode,
                                color = DesktopColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { copyToClipboard(oauthPrompt.userCode) }) {
                                Text("نسخ الرمز")
                            }
                            Button(onClick = { openUrlInBrowser(oauthPrompt.verificationUri) }) {
                                Text("فتح المتصفح")
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

            Text("إعدادات الحساب والتنزيلات", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)

            OutlinedTextField(
                value = tokenInput,
                onValueChange = onTokenChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("GitHub Personal Access Token (repo + workflow)") },
                singleLine = true,
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                        Icon(
                            if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null
                        )
                    }
                }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = downloadsDir,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.weight(1f),
                    label = { Text("مجلد حفظ ملفات APK / Windows EXE") },
                    singleLine = true
                )
                Button(onClick = {
                    pickFileOrDirectory(selectFolder = true)?.let { onPickDownloadsDir(it.absolutePath) }
                }) {
                    Text("تغيير المجلد")
                }
            }

            Button(
                onClick = onSaveAndVerify,
                enabled = tokenInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandIndigo),
                modifier = Modifier.height(46.dp)
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("حفظ والتحقق من الاتصال")
            }

            HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

            Text("تحديثات التطبيق (${BuildDesktopConfig.UPDATE_REPO})", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("الإصدار الحالي: ${BuildDesktopConfig.APP_VERSION}", color = DesktopColors.TextSecondary, fontSize = 13.sp)
                    if (availableUpdate != null) {
                        Text("الإصدار الجديد المتاح: ${availableUpdate.tagName}", color = DesktopColors.BrandTealLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onCheckUpdates, enabled = !isCheckingUpdate && updateProgress == null) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isCheckingUpdate) "جاري الفحص..." else "التحقق من التحديثات")
                    }
                    if (availableUpdate != null) {
                        Button(
                            onClick = { onInstallUpdate(availableUpdate) },
                            enabled = updateProgress == null,
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal)
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (updateProgress != null) "تحميل $updateProgress%" else "تثبيت التحديث")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    buttonText: String,
    onClick: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(44.dp))
                Text(title, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(subtitle, color = DesktopColors.TextSecondary, fontSize = 13.sp)
                Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandIndigo)) {
                    Text(buttonText)
                }
            }
        }
    }
}

private fun pickFileOrDirectory(selectFolder: Boolean): File? {
    val chooser = JFileChooser().apply {
        fileSelectionMode = if (selectFolder) JFileChooser.DIRECTORIES_ONLY else JFileChooser.FILES_ONLY
        if (!selectFolder) {
            fileFilter = FileNameExtensionFilter("ملفات المشاريع المضغوطة (ZIP)", "zip")
        }
        dialogTitle = if (selectFolder) "اختر مجلد المشروع" else "اختر ملف ZIP للمشروع"
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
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
private fun ConnectGitHubDesktopScreen(
    hasBuiltInOAuth: Boolean,
    oauthPrompt: OAuthDevicePrompt?,
    tokenInput: String,
    onTokenChange: (String) -> Unit,
    statusMessage: String?,
    onStartOAuth: () -> Unit,
    onLoginWithToken: () -> Unit
) {
    var showPatInput by remember { mutableStateOf(!hasBuiltInOAuth) }
    var showToken by remember { mutableStateOf(false) }
    val logo = remember { loadBuildBoxLogo() }

    Box(
        modifier = Modifier.fillMaxSize().background(DesktopColors.Background),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            modifier = Modifier.widthIn(max = 480.dp).padding(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(32.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (logo != null) {
                    androidx.compose.foundation.Image(
                        bitmap = logo,
                        contentDescription = "BuildBox",
                        modifier = Modifier.size(84.dp).clip(RoundedCornerShape(20.dp))
                    )
                }

                Text(
                    text = "BuildBox",
                    color = DesktopColors.TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "سجّل الدخول عبر GitHub لبدء بناء تطبيقاتك ومواقعك",
                    color = DesktopColors.TextSecondary,
                    fontSize = 13.sp
                )

                if (hasBuiltInOAuth) {
                    Button(
                        onClick = onStartOAuth,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0B1020)
                        )
                    ) {
                        Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("تسجيل الدخول عبر GitHub", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }

                if (oauthPrompt != null) {
                    Surface(
                        color = DesktopColors.BrandIndigo.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("أدخل هذا الرمز في صفحة GitHub:", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                            Text(
                                oauthPrompt.userCode,
                                color = DesktopColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { copyToClipboard(oauthPrompt.userCode) }) {
                                    Text("نسخ الرمز")
                                }
                                Button(onClick = { openUrlInBrowser(oauthPrompt.verificationUri) }) {
                                    Text("فتح المتصفح")
                                }
                            }
                        }
                    }
                }

                TextButton(onClick = { showPatInput = !showPatInput }) {
                    Text(
                        if (showPatInput) "إخفاء خيار Token المباشر" else "تسجيل الدخول برمز GitHub Token",
                        color = DesktopColors.BrandIndigoLight,
                        fontSize = 12.sp
                    )
                }

                if (showPatInput) {
                    OutlinedButton(
                        onClick = {
                            openUrlInBrowser("https://github.com/settings/tokens/new?scopes=repo,workflow&description=BuildBox-Desktop")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("إنشاء رمز Token جاهز من GitHub بنقرة واحدة", fontSize = 12.sp)
                    }

                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = onTokenChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("ألصق رمز GitHub Token هنا") },
                        singleLine = true,
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
                            }
                        }
                    )

                    Button(
                        onClick = onLoginWithToken,
                        enabled = tokenInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandIndigo)
                    ) {
                        Text("دخول إلى BuildBox", fontWeight = FontWeight.Bold)
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(statusMessage, color = DesktopColors.WarningAmber, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun loadBuildBoxLogo(): ImageBitmap? {
    return try {
        Thread.currentThread().contextClassLoader
            ?.getResourceAsStream("buildbox_logo.png")
            ?.use { loadImageBitmap(it) }
    } catch (_: Exception) {
        null
    }
}
