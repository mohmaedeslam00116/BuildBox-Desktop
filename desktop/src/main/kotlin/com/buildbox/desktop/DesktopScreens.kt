package com.buildbox.desktop

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Screen 1: Login & Connect GitHub (880dp Centered Split Card)
 */
@Composable
fun ConnectGitHubDesktopScreen(
    hasBuiltInOAuth: Boolean,
    oauthPrompt: OAuthDevicePrompt?,
    tokenInput: String,
    onTokenChange: (String) -> Unit,
    isConnecting: Boolean,
    statusMessage: String?,
    onStartOAuth: () -> Unit,
    onLoginWithToken: () -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var authTab by remember { mutableStateOf(if (hasBuiltInOAuth) 0 else 1) }
    var showToken by remember { mutableStateOf(false) }
    var remainingSeconds by remember(oauthPrompt) { mutableStateOf(oauthPrompt?.expiresIn ?: 900) }

    LaunchedEffect(oauthPrompt) {
        if (oauthPrompt != null) {
            authTab = 0
            remainingSeconds = oauthPrompt.expiresIn
            while (remainingSeconds > 0) {
                delay(1000L)
                remainingSeconds--
            }
        }
    }

    val loginScroll = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DesktopColors.Background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(loginScroll)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = DesktopColors.Surface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, DesktopColors.Border),
                shadowElevation = 24.dp,
                modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                ) {
                    // Right Brand Showcase Column (5 cols in RTL)
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .background(DesktopColors.SurfaceVariant.copy(alpha = 0.35f))
                            .padding(28.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BuildBoxLogoTile(size = 34.dp, cornerRadius = 6.dp, useMonogram = true)
                                Column {
                                    Text(
                                        "BuildBox Desktop",
                                        color = DesktopColors.TextPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "OBS-WB · v${BuildDesktopConfig.APP_VERSION}",
                                        color = DesktopColors.BrandIndigoLight,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Text(
                                "بيئة البناء السحابي لتطبيقاتك ومواقعك",
                                color = DesktopColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 26.sp
                            )
                            Text(
                                "ارفع مجلد مشروعك أو ملف ZIP مباشرة إلى GitHub Actions، وتابع السجلات، وحلّل الأخطاء بالعربية، وانشر على GitHub Pages.",
                                color = DesktopColors.TextSecondary,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlatformReadyRow("Android APK", "Debug & Release موقّع", DesktopColors.SuccessGreen)
                                PlatformReadyRow("Windows EXE", "نسخة محمولة ومثبّت WPF", DesktopColors.BrandIndigoLight)
                                PlatformReadyRow("GitHub Pages", "نشر مواقع ثابتة مجاناً", DesktopColors.BrandTealLight)
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, null, tint = DesktopColors.SuccessGreen, modifier = Modifier.size(14.dp))
                            Text(
                                "100% Local Credentials · Windows Storage",
                                color = DesktopColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }

                    VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

                    // Left Auth Action Column (7 cols in RTL)
                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .padding(28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "ربط حساب GitHub",
                                color = DesktopColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = DesktopColors.WarningContainer,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, DesktopColors.WarningAmber.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    "AUTH REQUIRED",
                                    color = DesktopColors.WarningAmber,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            "سجّل الدخول لتشغيل GitHub Actions، إدارة مستودعاتك، وتحميل ملفات البناء.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 12.5.sp
                        )

                        // Segmented Auth Method Switcher
                        Surface(
                            color = DesktopColors.Background,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DesktopColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                SegmentedTabButton(
                                    text = "رمز الجهاز (Device Flow)",
                                    selected = authTab == 0,
                                    modifier = Modifier.weight(1f),
                                    onClick = { authTab = 0 }
                                )
                                SegmentedTabButton(
                                    text = "رمز شخصي (PAT)",
                                    selected = authTab == 1,
                                    modifier = Modifier.weight(1f),
                                    onClick = { authTab = 1 }
                                )
                            }
                        }

                        if (authTab == 0) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                AnimatedGradientButton(
                                    text = if (isConnecting && oauthPrompt == null) "جاري الاتصال بـ GitHub..." else "تسجيل الدخول عبر المتصفح",
                                    icon = Icons.Default.Login,
                                    enabled = !isConnecting,
                                    height = 38.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = onStartOAuth
                                )

                                AnimatedVisibility(
                                    visible = oauthPrompt != null,
                                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                                    exit = fadeOut(tween(120)) + shrinkVertically(tween(120))
                                ) {
                                    oauthPrompt?.let { prompt ->
                                        val mins = remainingSeconds / 60
                                        val secs = remainingSeconds % 60
                                        Surface(
                                            color = DesktopColors.Background,
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight.copy(alpha = 0.6f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    PulsingStatusDot(DesktopColors.BrandIndigoLight)
                                                    Text(
                                                        "بانتظار إدخال الرمز في GitHub",
                                                        color = DesktopColors.BrandIndigoLight,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                Text(
                                                    prompt.userCode,
                                                    color = DesktopColors.TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 24.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                                Text(
                                                    "الوقت المتبقي: %02d:%02d".format(mins, secs),
                                                    color = DesktopColors.TextSecondary,
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    DesktopOutlinedButton(
                                                        text = "نسخ الرمز",
                                                        icon = Icons.Default.ContentCopy,
                                                        onClick = { onCopyCode(prompt.userCode) }
                                                    )
                                                    DesktopOutlinedButton(
                                                        text = "فتح المتصفح",
                                                        icon = Icons.Default.OpenInNew,
                                                        onClick = { onOpenUrl(prompt.verificationUri) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                DesktopOutlinedButton(
                                    text = "إنشاء رمز Token جاهز من GitHub بنقرة واحدة",
                                    icon = Icons.Default.OpenInNew,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        onOpenUrl("https://github.com/settings/tokens/new?scopes=repo,workflow&description=BuildBox-Desktop")
                                    }
                                )

                                DesktopTextField(
                                    value = tokenInput,
                                    onValueChange = onTokenChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = "GitHub Personal Access Token (ghp_...)",
                                    monospace = true,
                                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showToken = !showToken }) {
                                            Icon(
                                                if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = null,
                                                tint = DesktopColors.TextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                )

                                AnimatedGradientButton(
                                    text = if (isConnecting) "جاري التحقق..." else "دخول إلى BuildBox",
                                    icon = Icons.Default.VerifiedUser,
                                    enabled = tokenInput.isNotBlank() && !isConnecting,
                                    height = 38.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = onLoginWithToken
                                )
                            }
                        }

                        if (!statusMessage.isNullOrBlank()) {
                            Surface(
                                color = DesktopColors.WarningContainer,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, DesktopColors.WarningAmber.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    statusMessage,
                                    color = DesktopColors.TextPrimary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(loginScroll),
            style = desktopScrollbarStyle(),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 10.dp, horizontal = 4.dp)
        )
    }
}

@Composable
private fun SegmentedTabButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) DesktopColors.SurfaceVariant else Color.Transparent,
        shape = RoundedCornerShape(4.dp),
        border = if (selected) BorderStroke(1.dp, DesktopColors.Border) else null,
        modifier = modifier
            .height(30.dp)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = text,
                color = if (selected) DesktopColors.TextPrimary else DesktopColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlatformReadyRow(title: String, subtitle: String, accent: Color) {
    Surface(
        color = DesktopColors.Background.copy(alpha = 0.65f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, DesktopColors.Border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(title, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                Text(subtitle, color = DesktopColors.TextSecondary, fontSize = 11.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
                Text("جاهز", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Screen 2: Cloud Build Studio (Split-Pane: Form + Live Upload Console)
 */
@Composable
fun HomeUploadTab(
    externalPath: String? = null,
    onClearExternalPath: () -> Unit = {},
    client: GitHubDesktopClient,
    token: String,
    repos: List<RepoItem>,
    selectedRepo: RepoItem? = null,
    onRefreshRepos: () -> Unit = {},
    onRepoCreatedOrSelected: (RepoItem) -> Unit,
    onGoToRuns: () -> Unit,
    onShowToast: (String, ToastType) -> Unit,
    onPickFile: () -> File?,
    onPickFolder: () -> File?,
    sanitizeRepoName: (String) -> String
) {
    val scope = rememberCoroutineScope()
    var repoName by remember { mutableStateOf(selectedRepo?.name ?: "") }
    var isPrivate by remember { mutableStateOf(true) }
    var outputType by remember { mutableStateOf(BuildOutputType.WINDOWS_APP) }
    var skipCi by remember { mutableStateOf(false) }
    var selectedPath by remember { mutableStateOf("") }
    var uploadLogs by remember { mutableStateOf<List<String>>(emptyList()) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf(0f) }
    var uploadDone by remember { mutableStateOf(false) }
    var inspection by remember { mutableStateOf<ProjectInspection?>(null) }

    LaunchedEffect(externalPath) {
        if (!externalPath.isNullOrBlank()) {
            selectedPath = externalPath
            val f = File(externalPath)
            if (repoName.isBlank()) repoName = sanitizeRepoName(if (f.isFile) f.nameWithoutExtension else f.name)
            onClearExternalPath()
        }
    }

    val selectedFile = remember(selectedPath) {
        selectedPath.trim().takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    LaunchedEffect(selectedFile) {
        inspection = if (selectedFile != null) {
            runCatching { client.inspectProjectSource(selectedFile) }.getOrNull()
        } else null
        inspection?.let { info ->
            outputType = info.suggestedOutputType
        }
    }

    val cleanRepo = sanitizeRepoName(repoName)
    val existingRepoMatch = remember(cleanRepo, repos) {
        repos.firstOrNull { it.name.equals(cleanRepo, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DesktopToolbarHeader(
            title = "استوديو البناء السحابي",
            subtitle = selectedFile?.name ?: selectedRepo?.fullName ?: "جاهز لاختيار مشروع",
            badgeText = inspection?.detectedFramework,
            badgeColor = DesktopColors.BrandIndigoLight
        ) {
            DesktopOutlinedButton(
                text = "اختيار مجلد",
                icon = Icons.Default.FolderOpen,
                onClick = {
                    onPickFolder()?.let {
                        selectedPath = it.absolutePath
                        if (repoName.isBlank()) repoName = sanitizeRepoName(it.name)
                    }
                }
            )
            DesktopOutlinedButton(
                text = "مزامنة",
                icon = Icons.Default.Refresh,
                onClick = onRefreshRepos
            )
        }
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Form Pane (7 cols)
            val formScroll = rememberScrollState()
            Column(modifier = Modifier.weight(1.22f).fillMaxHeight()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(formScroll)
                        .padding(start = 20.dp, top = 18.dp, bottom = 20.dp, end = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "1. مصدر المشروع (.zip أو مجلد)",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )

                    Surface(
                        color = DesktopColors.Surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, DesktopColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable {
                                onPickFile()?.let {
                                    selectedPath = it.absolutePath
                                    if (repoName.isBlank()) repoName = sanitizeRepoName(it.nameWithoutExtension)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(26.dp))
                            Text(
                                "اسحب وأفلت مجلد المشروع أو ملف ZIP هنا، أو اضغط للاختيار",
                                color = DesktopColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "يدعم Android / Flutter / Compose Desktop / Electron / Web",
                                color = DesktopColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        DesktopTextField(
                            value = selectedPath,
                            onValueChange = { selectedPath = it },
                            modifier = Modifier.weight(1f),
                            label = "المسار المحلي للمشروع",
                            monospace = true
                        )
                        DesktopOutlinedButton(
                            text = "ملف ZIP",
                            icon = Icons.Default.FolderZip,
                            height = 38.dp,
                            onClick = {
                                onPickFile()?.let {
                                    selectedPath = it.absolutePath
                                    if (repoName.isBlank()) repoName = sanitizeRepoName(it.nameWithoutExtension)
                                }
                            }
                        )
                    }

                    AnimatedVisibility(visible = selectedFile != null) {
                        selectedFile?.let { f ->
                            val sizeMb = if (f.isFile) String.format(java.util.Locale.US, "%.2f MB", f.length() / (1024.0 * 1024.0)) else "مجلد مشروع"
                            Surface(
                                color = DesktopColors.TealContainer,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.CheckCircle, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(15.dp))
                                            Text("${f.name} ($sizeMb)", color = DesktopColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        inspection?.let { info ->
                                            Text(
                                                "النوع: ${info.detectedFramework} · ${info.fileCount} ملف" +
                                                    if (info.hasExistingWorkflow) " · Workflow جاهز" else "",
                                                color = DesktopColors.BrandTealLight,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    IconButton(onClick = { selectedPath = "" }, modifier = Modifier.size(22.dp)) {
                                        Icon(Icons.Default.Close, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

                    Text(
                        "2. إعدادات المستودع على GitHub",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        DesktopTextField(
                            value = repoName,
                            onValueChange = { repoName = it },
                            modifier = Modifier.weight(1f),
                            label = "اسم المستودع (بالإنجليزية)",
                            monospace = true
                        )
                        Surface(
                            color = DesktopColors.Surface,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, DesktopColors.Border)
                        ) {
                            Row(modifier = Modifier.padding(2.dp)) {
                                SegmentedTabButton(
                                    text = "خاص",
                                    selected = isPrivate,
                                    modifier = Modifier.width(64.dp),
                                    onClick = { isPrivate = true }
                                )
                                SegmentedTabButton(
                                    text = "عام",
                                    selected = !isPrivate,
                                    modifier = Modifier.width(64.dp),
                                    onClick = { isPrivate = false }
                                )
                            }
                        }
                    }

                    if (cleanRepo.isNotBlank()) {
                        Text(
                            text = if (existingRepoMatch != null) {
                                "✓ سيتم التحديث على المستودع الحالي (${existingRepoMatch.fullName})"
                            } else {
                                "✓ سيتم إنشاء مستودع جديد باسم $cleanRepo"
                            },
                            color = DesktopColors.SuccessGreen,
                            fontSize = 11.5.sp
                        )
                    }

                    HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

                    Text(
                        "3. هدف البناء (Build Target)",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BuildOutputType.entries.forEach { type ->
                            val typeIcon = when (type) {
                                BuildOutputType.APK_DEBUG -> Icons.Default.BugReport
                                BuildOutputType.APK_RELEASE -> Icons.Default.PhoneAndroid
                                BuildOutputType.WINDOWS_APP -> Icons.Default.DesktopWindows
                            }
                            AnimatedBuildBoxCard(
                                selected = outputType == type,
                                cornerRadius = 8.dp,
                                modifier = Modifier.weight(1f),
                                onClick = { outputType = type }
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(
                                        typeIcon,
                                        contentDescription = null,
                                        tint = if (outputType == type) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(type.label, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                    Text(type.subtitle, color = DesktopColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }

                    Surface(
                        color = DesktopColors.Surface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DesktopColors.Border)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("رفع الكود فقط بدون تشغيل البناء ([skip ci])", color = DesktopColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                Text("لحفظ التعديلات دون استهلاك دقائق GitHub Actions.", color = DesktopColors.TextSecondary, fontSize = 11.sp)
                            }
                            Switch(checked = skipCi, onCheckedChange = { skipCi = it })
                        }
                    }

                }
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(formScroll),
                    style = desktopScrollbarStyle(),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 8.dp, horizontal = 4.dp)
                )
            }
            HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)
            Surface(color = DesktopColors.Surface.copy(alpha = 0.65f)) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    AnimatedGradientButton(
                        text = if (isUploading) "جاري الرفع والتشغيل..." else "رفع وبدء البناء السحابي",
                        icon = Icons.Default.CloudUpload,
                        enabled = !isUploading && selectedFile != null && cleanRepo.isNotBlank(),
                        height = 38.dp,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val file = selectedFile ?: return@AnimatedGradientButton
                            scope.launch {
                                isUploading = true
                                uploadDone = false
                                uploadProgress = 0.1f
                                uploadLogs = listOf("بدء تجهيز المستودع: $cleanRepo...")
                                val targetRepo = existingRepoMatch ?: client.createRepo(
                                    token = token,
                                    name = cleanRepo,
                                    isPrivate = isPrivate,
                                    description = "Created with BuildBox Desktop"
                                ).getOrElse { err ->
                                    uploadLogs = uploadLogs + "فشل: ${err.message}"
                                    onShowToast(err.message ?: "تعذر إنشاء المستودع", ToastType.ERROR)
                                    isUploading = false
                                    return@launch
                                }
                                onRepoCreatedOrSelected(targetRepo)
                                uploadProgress = 0.35f
                                client.pushProject(
                                    token = token,
                                    owner = targetRepo.owner,
                                    repo = targetRepo.name,
                                    branch = targetRepo.defaultBranch,
                                    sourcePath = file,
                                    outputType = outputType,
                                    isPagesOnly = false,
                                    skipCi = skipCi,
                                    onLog = { msg ->
                                        uploadLogs = uploadLogs + msg
                                        if (uploadProgress < 0.92f) uploadProgress += 0.08f
                                    }
                                ).onSuccess {
                                    uploadProgress = 1f
                                    uploadDone = true
                                    onShowToast("تم رفع المشروع ${targetRepo.name} بنجاح!", ToastType.SUCCESS)
                                }.onFailure { err ->
                                    uploadLogs = uploadLogs + "خطأ أثناء الرفع: ${err.message}"
                                    onShowToast(err.message ?: "فشل الرفع", ToastType.ERROR)
                                }
                                isUploading = false
                            }
                        }
                    )
                }
            }
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // Live Upload Console Pane (5 cols)
            Column(
                modifier = Modifier
                    .weight(0.78f)
                    .fillMaxHeight()
                    .background(DesktopColors.Surface.copy(alpha = 0.4f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("سجل الرفع الفوري", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Surface(
                            color = DesktopColors.SuccessContainer,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, DesktopColors.SuccessGreen.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PulsingStatusDot(DesktopColors.SuccessGreen, size = 5.dp)
                                Text("مباشر", color = DesktopColors.SuccessGreen, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    AnimatedVisibility(visible = uploadDone) {
                        DesktopOutlinedButton(
                            text = "متابعة البناء ←",
                            onClick = onGoToRuns
                        )
                    }
                }

                if (isUploading || uploadDone) {
                    AnimatedShimmerProgressBar(progress = uploadProgress)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(DesktopColors.Background)
                        .border(1.dp, DesktopColors.Border, RoundedCornerShape(6.dp))
                        .padding(12.dp)
                ) {
                    if (uploadLogs.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Terminal, null, tint = DesktopColors.TextMuted, modifier = Modifier.size(28.dp))
                            Text(
                                "بانتظار بدء الرفع...",
                                color = DesktopColors.TextSecondary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    } else {
                        val logListState = rememberLazyListState()
                        LaunchedEffect(uploadLogs.size) {
                            if (uploadLogs.isNotEmpty()) {
                                logListState.animateScrollToItem(uploadLogs.lastIndex)
                            }
                        }
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = logListState,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.fillMaxSize().padding(end = 10.dp)
                            ) {
                                items(uploadLogs) { line ->
                                    Text(
                                        text = "> $line",
                                        color = if (line.contains("فشل") || line.contains("خطأ")) DesktopColors.ErrorRed else DesktopColors.TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            VerticalScrollbar(
                                adapter = rememberScrollbarAdapter(logListState),
                                style = desktopScrollbarStyle(),
                                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 3: Projects & Repositories (Master-Detail Split View)
 */
@Composable
fun ReposTab(
    client: GitHubDesktopClient,
    token: String,
    repos: List<RepoItem>,
    isLoading: Boolean,
    selectedRepo: RepoItem?,
    onSelectRepo: (RepoItem) -> Unit,
    onOpenRuns: (RepoItem) -> Unit,
    onGoToUpdateProject: (RepoItem) -> Unit = {},
    onGoToHome: () -> Unit = {},
    onShowToast: (String, ToastType) -> Unit,
    onPickFolder: () -> File?,
    onOpenUrl: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var repoFilter by remember { mutableStateOf("ALL") }
    var updatingRepoName by remember { mutableStateOf<String?>(null) }

    val filtered = repos.filter { repo ->
        val matchesSearch = search.isBlank() ||
            repo.name.contains(search, ignoreCase = true) ||
            repo.description.contains(search, ignoreCase = true)
        val matchesFilter = when (repoFilter) {
            "PRIVATE" -> repo.isPrivate
            "PUBLIC" -> !repo.isPrivate
            "PAGES" -> repo.hasPages
            else -> true
        }
        matchesSearch && matchesFilter
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DesktopToolbarHeader(
            title = "مستودعات GitHub",
            badgeText = "${repos.size} مستودع",
            badgeColor = DesktopColors.BrandIndigoLight
        ) {
            AnimatedGradientButton(
                text = "مستودع جديد",
                icon = Icons.Default.Add,
                height = 30.dp,
                onClick = onGoToHome
            )
        }
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Master List (5 cols)
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DesktopTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "بحث في المستودعات...",
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(16.dp)) },
                    trailingIcon = if (search.isNotBlank()) {
                        {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "مسح البحث", tint = DesktopColors.TextSecondary, modifier = Modifier.size(15.dp))
                            }
                        }
                    } else null
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val filters = listOf("ALL" to "الكل", "PRIVATE" to "خاص", "PUBLIC" to "عام", "PAGES" to "Pages")
                    filters.forEach { (key, label) ->
                        val active = repoFilter == key
                        Surface(
                            color = if (active) DesktopColors.SurfaceVariant else Color.Transparent,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, if (active) DesktopColors.BrandIndigoLight else DesktopColors.Border),
                            modifier = Modifier
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable { repoFilter = key }
                        ) {
                            Text(
                                text = label,
                                color = if (active) DesktopColors.TextPrimary else DesktopColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                if (isLoading && repos.isEmpty()) {
                    SkeletonListPlaceholder(count = 5)
                } else if (filtered.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("لا توجد مستودعات مطابقة.", color = DesktopColors.TextSecondary, fontSize = 12.5.sp)
                    }
                } else {
                    val reposListState = rememberLazyListState()
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            state = reposListState,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize().padding(end = 10.dp)
                        ) {
                            items(filtered, key = { it.fullName }) { repo ->
                                val isSelected = selectedRepo?.fullName == repo.fullName
                                Surface(
                                    color = if (isSelected) DesktopColors.SurfaceVariant else DesktopColors.Surface,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) DesktopColors.BrandIndigoLight.copy(alpha = 0.7f) else DesktopColors.Border
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { onSelectRepo(repo) }
                                ) {
                                    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .fillMaxHeight()
                                                    .background(DesktopColors.BrandIndigoLight)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.padding(12.dp).weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    repo.name,
                                                    color = DesktopColors.TextPrimary,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    if (repo.hasPages) {
                                                        Surface(color = DesktopColors.TealContainer, shape = RoundedCornerShape(4.dp)) {
                                                            Text("Pages", color = DesktopColors.BrandTealLight, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                                        }
                                                    }
                                                    Surface(
                                                        color = if (repo.isPrivate) DesktopColors.WarningContainer else DesktopColors.SuccessContainer,
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            if (repo.isPrivate) "خاص" else "عام",
                                                            color = if (repo.isPrivate) DesktopColors.WarningAmber else DesktopColors.SuccessGreen,
                                                            fontSize = 10.sp,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                "${repo.defaultBranch} · ${repo.updatedAt}",
                                                color = DesktopColors.TextSecondary,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        VerticalScrollbar(
                            adapter = rememberScrollbarAdapter(reposListState),
                            style = desktopScrollbarStyle(),
                            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                        )
                    }
                }
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // Detail Inspector (7 cols)
            Box(modifier = Modifier.weight(0.56f).fillMaxHeight().padding(20.dp)) {
                val repo = selectedRepo
                if (repo == null) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.FolderCopy, null, tint = DesktopColors.TextMuted, modifier = Modifier.size(36.dp))
                        Text("اختر مستودعاً من القائمة لعرض تفاصيله", color = DesktopColors.TextSecondary, fontSize = 13.sp)
                    }
                } else {
                    val isUpdatingThis = updatingRepoName == repo.fullName
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    repo.name,
                                    color = DesktopColors.TextPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                )
                                Text(
                                    repo.fullName,
                                    color = DesktopColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                                if (repo.description.isNotBlank()) {
                                    Text(repo.description, color = DesktopColors.TextSecondary, fontSize = 12.5.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DesktopOutlinedButton(
                                    text = "GitHub",
                                    icon = Icons.Default.OpenInNew,
                                    onClick = { onOpenUrl(repo.htmlUrl) }
                                )
                                AnimatedGradientButton(
                                    text = "بناء الآن / السجلات",
                                    icon = Icons.Default.Terminal,
                                    height = 32.dp,
                                    onClick = { onOpenRuns(repo) }
                                )
                            }
                        }

                        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            InspectorStatTile("الفرع الافتراضي", repo.defaultBranch, Modifier.weight(1f))
                            InspectorStatTile("الخصوصية", if (repo.isPrivate) "Private (خاص)" else "Public (عام)", Modifier.weight(1f))
                            InspectorStatTile("GitHub Pages", if (repo.hasPages) "مفعّل" else "غير مفعّل", Modifier.weight(1f))
                        }

                        AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("إجراءات سريعة على المستودع", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                                Text(
                                    "يمكنك دفع تحديث سريع للكود من مجلد محلي مع تخطي البناء التلقائي [skip ci] أو الانتقال مباشرة لسجلات GitHub Actions.",
                                    color = DesktopColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AnimatedGradientButton(
                                        text = "رفع تحديث / إكمال العمل",
                                        icon = Icons.Default.DriveFolderUpload,
                                        height = 32.dp,
                                        onClick = { onGoToUpdateProject(repo) }
                                    )
                                    DesktopOutlinedButton(
                                        text = if (isUpdatingThis) "جاري الرفع..." else "تحديث سريع [skip ci]",
                                        icon = Icons.Default.CloudUpload,
                                        enabled = !isUpdatingThis,
                                        onClick = {
                                            onPickFolder()?.let { folder ->
                                                scope.launch {
                                                    updatingRepoName = repo.fullName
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
                                                        onShowToast("تم تحديث كود ${repo.name} بنجاح [skip ci]", ToastType.SUCCESS)
                                                    }.onFailure {
                                                        onShowToast("فشل التحديث: ${it.message}", ToastType.ERROR)
                                                    }
                                                    updatingRepoName = null
                                                }
                                            }
                                        }
                                    )
                                    DesktopOutlinedButton(
                                        text = "فتح السجلات والمخرجات",
                                        icon = Icons.Default.ReceiptLong,
                                        onClick = { onOpenRuns(repo) }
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
private fun InspectorStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = DesktopColors.Surface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, DesktopColors.Border)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = DesktopColors.TextSecondary, fontSize = 11.sp)
            Text(value, color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
        }
    }
}

/**
 * Screen 4: Builds & Terminal Logs (+ Docked Arabic AI Error Analyzer)
 */
@Composable
fun RunsAndLogsTab(
    client: GitHubDesktopClient,
    token: String,
    repo: RepoItem?,
    downloadsDir: File,
    onShowToast: (String, ToastType) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onAutoFixWithAgent: ((BuildErrorAnalysis) -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    var runs by remember { mutableStateOf<List<WorkflowRunItem>>(emptyList()) }
    var selectedRun by remember { mutableStateOf<WorkflowRunItem?>(null) }
    var steps by remember { mutableStateOf<List<RunStepItem>>(emptyList()) }
    var artifacts by remember { mutableStateOf<List<ArtifactItem>>(emptyList()) }
    var analysis by remember { mutableStateOf<BuildErrorAnalysis?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    fun selectRun(run: WorkflowRunItem) {
        val currentRepo = repo ?: return
        selectedRun = run
        analysis = null
        artifacts = emptyList()
        steps = emptyList()
        scope.launch {
            steps = client.listRunSteps(token, currentRepo.owner, currentRepo.name, run.id)
            if (run.conclusion == "success") {
                client.listArtifacts(token, currentRepo.owner, currentRepo.name, run.id)
                    .onSuccess { artifacts = it }
            } else if (run.conclusion == "failure") {
                client.fetchRunLogText(token, currentRepo.owner, currentRepo.name, run.id)
                    .onSuccess { raw -> analysis = DesktopLogAnalyzer.analyze(raw, currentRepo.name) }
            }
        }
    }

    fun loadRuns() {
        if (token.isBlank() || repo == null) return
        scope.launch {
            isLoading = true
            client.listWorkflowRuns(token, repo.owner, repo.name).onSuccess {
                runs = it
                if (selectedRun == null && it.isNotEmpty()) {
                    selectRun(it.first())
                }
            }.onFailure {
                onShowToast(it.message ?: "تعذر جلب السجلات", ToastType.ERROR)
            }
            isLoading = false
        }
    }

    LaunchedEffect(repo?.fullName) {
        analysis = null
        artifacts = emptyList()
        steps = emptyList()
        selectedRun = null
        loadRuns()
    }

    LaunchedEffect(repo?.fullName, runs.any { it.status != "completed" }) {
        if (repo != null && runs.any { it.status != "completed" }) {
            while (true) {
                delay(8000L)
                client.listWorkflowRuns(token, repo.owner, repo.name).onSuccess { updated ->
                    runs = updated
                    selectedRun?.let { cur ->
                        updated.firstOrNull { it.id == cur.id }?.let { fresh ->
                            selectedRun = fresh
                            steps = client.listRunSteps(token, repo.owner, repo.name, fresh.id)
                            if (fresh.conclusion == "success" && artifacts.isEmpty()) {
                                client.listArtifacts(token, repo.owner, repo.name, fresh.id).onSuccess { artifacts = it }
                            } else if (fresh.conclusion == "failure" && analysis == null) {
                                client.fetchRunLogText(token, repo.owner, repo.name, fresh.id)
                                    .onSuccess { raw -> analysis = DesktopLogAnalyzer.analyze(raw, repo.name) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (repo == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AnimatedBuildBoxCard(modifier = Modifier.widthIn(max = 420.dp)) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Terminal, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(36.dp))
                    Text("اختر مشروعاً أولاً", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("اختر أي مستودع من تبويب المشاريع لعرض عمليات البناء والمخرجات.", color = DesktopColors.TextSecondary, fontSize = 12.5.sp)
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DesktopToolbarHeader(
            title = "سجلات البناء والطرفية",
            subtitle = repo.fullName,
            badgeText = selectedRun?.let { if (it.status != "completed") "Running" else it.conclusion ?: it.status },
            badgeColor = when {
                selectedRun == null -> DesktopColors.TextSecondary
                selectedRun!!.status != "completed" -> DesktopColors.WarningAmber
                selectedRun!!.conclusion == "success" -> DesktopColors.SuccessGreen
                else -> DesktopColors.ErrorRed
            }
        ) {
            DesktopOutlinedButton(
                text = "تحديث",
                icon = Icons.Default.Refresh,
                onClick = { loadRuns() }
            )
        }
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left Runs List (4 cols)
            Column(
                modifier = Modifier
                    .weight(0.36f)
                    .fillMaxHeight()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("سجل التشغيلات", color = DesktopColors.TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                if (isLoading && runs.isEmpty()) {
                    SkeletonListPlaceholder(count = 4)
                } else if (runs.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("لا توجد عمليات بناء مسجلة بعد.", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                    }
                } else {
                    val runsListState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = runsListState,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize().padding(end = 10.dp)
                        ) {
                            items(runs, key = { it.id }) { run ->
                                val isSel = selectedRun?.id == run.id
                                val isRunning = run.status != "completed"
                                val (statusColor, statusText) = when {
                                    isRunning -> DesktopColors.WarningAmber to "قيد التنفيذ"
                                    run.conclusion == "success" -> DesktopColors.SuccessGreen to "نجح"
                                    run.conclusion == "failure" -> DesktopColors.ErrorRed to "فشل"
                                    else -> DesktopColors.TextSecondary to (run.conclusion ?: run.status)
                                }
                                Surface(
                                    color = if (isSel) DesktopColors.SurfaceVariant else DesktopColors.Surface,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, if (isSel) DesktopColors.BrandIndigoLight.copy(alpha = 0.7f) else DesktopColors.Border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { selectRun(run) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                if (run.runNumber > 0) "${run.name} #${run.runNumber}" else run.name,
                                                color = DesktopColors.TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${run.headBranch} · ${run.createdAt}",
                                                color = DesktopColors.TextSecondary,
                                                fontSize = 10.5.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (isRunning) PulsingStatusDot(statusColor, size = 6.dp)
                                            else Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(statusColor))
                                            Text(statusText, color = statusColor, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                        VerticalScrollbar(
                            adapter = rememberScrollbarAdapter(runsListState),
                            style = desktopScrollbarStyle(),
                            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                        )
                    }
                }
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // Right Terminal, Steps, Artifacts & Arabic AI Error Analyzer (8 cols)
            val runDetailScroll = rememberScrollState()
            Box(modifier = Modifier.weight(0.64f).fillMaxHeight()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(runDetailScroll)
                        .padding(start = 18.dp, top = 16.dp, bottom = 18.dp, end = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val run = selectedRun
                    if (run == null) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Terminal, null, tint = DesktopColors.TextMuted, modifier = Modifier.size(36.dp))
                            Text(
                                "اختر عملية بناء من القائمة لعرض الخطوات والطرفية والمخرجات",
                                color = DesktopColors.TextSecondary,
                                fontSize = 12.5.sp
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(run.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    "#${run.runNumber} · ${run.headBranch} · ${run.event}",
                                    color = DesktopColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                            DesktopOutlinedButton(
                                text = "فتح على GitHub",
                                icon = Icons.Default.OpenInNew,
                                onClick = { onOpenUrl(run.htmlUrl) }
                            )
                        }

                        if (steps.isNotEmpty()) {
                            Surface(
                                color = DesktopColors.Surface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, DesktopColors.Border)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text("مراحل التنفيذ (Pipeline Steps)", color = DesktopColors.TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                    steps.take(10).forEach { step ->
                                        val (c, icon) = when {
                                            step.conclusion == "success" -> DesktopColors.SuccessGreen to Icons.Default.CheckCircle
                                            step.conclusion == "failure" -> DesktopColors.ErrorRed to Icons.Default.Cancel
                                            step.status == "in_progress" -> DesktopColors.WarningAmber to Icons.Default.HourglassTop
                                            else -> DesktopColors.TextSecondary to Icons.Default.RadioButtonUnchecked
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(icon, null, tint = c, modifier = Modifier.size(14.dp))
                                            Text(step.name, color = DesktopColors.TextPrimary, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                                }
                            }
                        }

                        if (artifacts.isNotEmpty()) {
                            Text("المخرجات الجاهزة للتحميل (Artifacts)", color = DesktopColors.BrandIndigoLight, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            artifacts.forEach { art ->
                                Surface(
                                    color = DesktopColors.Surface,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, DesktopColors.Border)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(art.name, color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                            Text("${String.format(java.util.Locale.US, "%.2f", art.sizeBytes / (1024.0 * 1024.0))} MB", color = DesktopColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        AnimatedGradientButton(
                                            text = "تحميل",
                                            icon = Icons.Default.Download,
                                            height = 30.dp,
                                            onClick = {
                                                scope.launch {
                                                    onShowToast("جاري تحميل ${art.name}...", ToastType.INFO)
                                                    client.downloadArtifact(token, art, downloadsDir)
                                                        .onSuccess { file -> onShowToast("تم الحفظ في: ${file.absolutePath}", ToastType.SUCCESS) }
                                                        .onFailure { err -> onShowToast("فشل التحميل: ${err.message}", ToastType.ERROR) }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        analysis?.let { errInfo ->
                            Surface(
                                color = DesktopColors.ErrorContainer,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, DesktopColors.ErrorRed.copy(alpha = 0.55f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.AutoAwesome, null, tint = DesktopColors.ErrorRed, modifier = Modifier.size(16.dp))
                                            Text("تحليل الخطأ بالعربية: ${errInfo.categoryTitle}", color = DesktopColors.ErrorRed, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                        }
                                    }
                                    Text(errInfo.summaryArabic, color = DesktopColors.TextPrimary, fontSize = 12.5.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (onAutoFixWithAgent != null) {
                                            AnimatedGradientButton(
                                                text = "إصلاح تلقائي بالوكيل (AI Harness)",
                                                icon = Icons.Default.AutoAwesome,
                                                height = 34.dp,
                                                onClick = { onAutoFixWithAgent(errInfo) }
                                            )
                                        }
                                        DesktopOutlinedButton(
                                            text = "نسخ برومبت الإصلاح",
                                            icon = Icons.Default.ContentCopy,
                                            onClick = {
                                                onCopyText(errInfo.aiFixPrompt)
                                                onShowToast("تم نسخ برومبت الإصلاح إلى الحافظة!", ToastType.SUCCESS)
                                            }
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(DesktopColors.Background)
                                            .border(1.dp, DesktopColors.Border, RoundedCornerShape(6.dp))
                                            .padding(12.dp)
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
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(runDetailScroll),
                    style = desktopScrollbarStyle(),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 8.dp, horizontal = 4.dp)
                )
            }
        }
    }
}

/**
 * Screen 5: Websites (GitHub Pages Split View)
 */
@Composable
fun PagesTab(
    client: GitHubDesktopClient,
    token: String,
    ownerLogin: String,
    repos: List<RepoItem>,
    selectedRepo: RepoItem?,
    onSelectRepo: (RepoItem) -> Unit,
    onShowToast: (String, ToastType) -> Unit,
    onPickFolder: () -> File?,
    onCopyText: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    sanitizeRepoName: (String) -> String
) {
    val scope = rememberCoroutineScope()
    var pagesStatus by remember { mutableStateOf<PagesStatus?>(null) }
    var siteFolder by remember { mutableStateOf("") }
    var siteRepoName by remember { mutableStateOf(selectedRepo?.name ?: "") }
    var isDeploying by remember { mutableStateOf(false) }

    val previewUrl = if (ownerLogin.isNotBlank() && siteRepoName.isNotBlank()) {
        "https://$ownerLogin.github.io/${sanitizeRepoName(siteRepoName)}/"
    } else ""

    LaunchedEffect(selectedRepo?.fullName) {
        if (token.isNotBlank() && selectedRepo != null) {
            siteRepoName = selectedRepo.name
            pagesStatus = client.getPagesStatus(token, selectedRepo.owner, selectedRepo.name)
        }
    }

    val publishedRepos = remember(repos) { repos.filter { it.hasPages } }

    Column(modifier = Modifier.fillMaxSize()) {
        DesktopToolbarHeader(
            title = "إدارة المواقع (GitHub Pages)",
            badgeText = "${publishedRepos.size} موقع منشور",
            badgeColor = DesktopColors.SuccessGreen
        )
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left: Quick Deploy + Published Sites List (7 cols)
            val leftScroll = rememberScrollState()
            Box(modifier = Modifier.weight(1.15f).fillMaxHeight()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(leftScroll)
                        .padding(start = 18.dp, top = 16.dp, bottom = 18.dp, end = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("نشر موقع ثابت جديد أو تحديثه", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            DesktopTextField(
                                value = siteRepoName,
                                onValueChange = { siteRepoName = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = "اسم مستودع الموقع",
                                monospace = true
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                DesktopTextField(
                                    value = siteFolder,
                                    onValueChange = { siteFolder = it },
                                    modifier = Modifier.weight(1f),
                                    label = "مسار مجلد الموقع (HTML/CSS/JS) أو ZIP",
                                    monospace = true
                                )
                                DesktopOutlinedButton(
                                    text = "اختيار مجلد",
                                    icon = Icons.Default.FolderOpen,
                                    height = 38.dp,
                                    onClick = {
                                        onPickFolder()?.let {
                                            siteFolder = it.absolutePath
                                            if (siteRepoName.isBlank()) siteRepoName = sanitizeRepoName(it.name)
                                        }
                                    }
                                )
                            }
                            if (previewUrl.isNotBlank()) {
                                Text("الرابط المتوقع: \u200E$previewUrl\u200E", color = DesktopColors.BrandIndigoLight, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                            }
                            AnimatedGradientButton(
                                text = if (isDeploying) "جاري النشر..." else "نشر وتفعيل GitHub Pages",
                                icon = Icons.Default.Language,
                                enabled = !isDeploying && siteFolder.isNotBlank() && siteRepoName.isNotBlank(),
                                height = 36.dp,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val folder = File(siteFolder.trim())
                                    val clean = sanitizeRepoName(siteRepoName)
                                    if (token.isBlank() || !folder.exists() || clean.isBlank()) {
                                        onShowToast("تأكد من اختيار مجلد صحيح واسم مستودع.", ToastType.ERROR)
                                        return@AnimatedGradientButton
                                    }
                                    scope.launch {
                                        isDeploying = true
                                        val repo = repos.firstOrNull { it.name.equals(clean, ignoreCase = true) }
                                            ?: client.createRepo(token, clean, isPrivate = false, description = "Static site via BuildBox Desktop").getOrNull()
                                        if (repo == null) {
                                            onShowToast("تعذر تجهيز المستودع.", ToastType.ERROR)
                                            isDeploying = false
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
                                                    onShowToast("تم نشر الموقع بنجاح!", ToastType.SUCCESS)
                                                }
                                                .onFailure { onShowToast(it.message ?: "فشل تفعيل Pages", ToastType.ERROR) }
                                        }.onFailure { onShowToast(it.message ?: "فشل رفع الملفات", ToastType.ERROR) }
                                        isDeploying = false
                                    }
                                }
                            )
                        }
                    }

                    Text("المواقع المنشورة (${publishedRepos.size})", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    if (publishedRepos.isEmpty()) {
                        Text("لا توجد مواقع منشورة بعد في مستودعاتك.", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            publishedRepos.forEach { r ->
                                val url = "https://${r.owner}.github.io/${r.name}/"
                                val isSel = selectedRepo?.fullName == r.fullName
                                AnimatedBuildBoxCard(
                                    selected = isSel,
                                    cornerRadius = 6.dp,
                                    onClick = { onSelectRepo(r) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(r.name, color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            Text("\u200E$url\u200E", color = DesktopColors.BrandIndigoLight, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        IconButton(onClick = { onOpenUrl(url) }) {
                                            Icon(Icons.Default.OpenInNew, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(leftScroll),
                    style = desktopScrollbarStyle(),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 8.dp, horizontal = 4.dp)
                )
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // Right: Deployment Inspector (5 cols)
            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .background(DesktopColors.Surface.copy(alpha = 0.35f))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("مفتش النشر (Deployment Inspector)", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)

                val activeUrl = pagesStatus?.url ?: previewUrl
                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("الحالة العامة", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (pagesStatus?.enabled == true) DesktopColors.SuccessGreen else DesktopColors.TextSecondary)
                                )
                                Text(
                                    text = pagesStatus?.status ?: if (pagesStatus?.enabled == true) "Active" else "غير مفعّل",
                                    color = if (pagesStatus?.enabled == true) DesktopColors.SuccessGreen else DesktopColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        if (activeUrl.isNotBlank()) {
                            Surface(
                                color = DesktopColors.Background,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, DesktopColors.Border)
                            ) {
                                Text(
                                    text = "\u200E$activeUrl\u200E",
                                    color = DesktopColors.BrandIndigoLight,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DesktopOutlinedButton(
                                    text = "نسخ الرابط",
                                    icon = Icons.Default.ContentCopy,
                                    onClick = {
                                        onCopyText(activeUrl)
                                        onShowToast("تم نسخ رابط الموقع!", ToastType.SUCCESS)
                                    }
                                )
                                AnimatedGradientButton(
                                    text = "فتح الموقع",
                                    icon = Icons.Default.OpenInNew,
                                    height = 32.dp,
                                    onClick = { onOpenUrl(activeUrl) }
                                )
                            }
                        } else {
                            Text("اختر موقعاً أو اكتب اسم المستودع لعرض الرابط المباشر.", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InspectorStatTile("SSL / HTTPS", "تلقائي (GitHub)", Modifier.weight(1f))
                    InspectorStatTile("الفرع", selectedRepo?.defaultBranch ?: "main", Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Screen 6: Settings (200dp Inner Categories Sidebar + 780dp Form Area)
 */
@Composable
fun SettingsTab(
    profile: UserProfile?,
    tokenInput: String,
    onTokenChange: (String) -> Unit,
    oauthClientIdInput: String,
    onOAuthClientIdChange: (String) -> Unit,
    oauthPrompt: OAuthDevicePrompt?,
    onStartOAuth: () -> Unit,
    availableUpdate: AppReleaseInfo?,
    isCheckingUpdate: Boolean,
    updateProgress: Int?,
    onCheckUpdates: () -> Unit,
    onOpenUpdateModal: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    downloadsDir: String,
    onPickDownloadsDir: (String) -> Unit,
    onSaveAndVerify: () -> Unit,
    onLogout: () -> Unit,
    onPickFolder: () -> File?,
    onCopyText: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var showToken by remember { mutableStateOf(false) }
    var activeCategory by remember { mutableStateOf(0) }

    val categories = listOf(
        "الحساب و GitHub" to Icons.Default.VerifiedUser,
        "مسارات البناء والتنزيل" to Icons.Default.FolderOpen,
        "التحديثات التلقائية" to Icons.Default.SystemUpdate,
        "اختصارات لوحة المفاتيح" to Icons.Default.Keyboard
    )

    Column(modifier = Modifier.fillMaxSize()) {
        DesktopToolbarHeader(
            title = "الإعدادات",
            subtitle = profile?.let { "\u200E@${it.login}" }
        ) {
            AnimatedGradientButton(
                text = "حفظ التغييرات",
                icon = Icons.Default.VerifiedUser,
                enabled = tokenInput.isNotBlank(),
                height = 30.dp,
                onClick = onSaveAndVerify
            )
        }
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // 200dp Inner Categories Sidebar
            Column(
                modifier = Modifier
                    .width(200.dp)
                    .fillMaxHeight()
                    .background(DesktopColors.Surface.copy(alpha = 0.5f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                categories.forEachIndexed { idx, (label, icon) ->
                    val sel = activeCategory == idx
                    Surface(
                        color = if (sel) DesktopColors.SurfaceVariant else Color.Transparent,
                        shape = RoundedCornerShape(6.dp),
                        border = if (sel) BorderStroke(1.dp, DesktopColors.Border) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable { activeCategory = idx }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(icon, null, tint = if (sel) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary, modifier = Modifier.size(15.dp))
                            Text(label, color = if (sel) DesktopColors.TextPrimary else DesktopColors.TextSecondary, fontSize = 12.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // 780dp Form Area
            val settingsScroll = rememberScrollState()
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 780.dp)
                        .fillMaxWidth()
                        .verticalScroll(settingsScroll)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (activeCategory) {
                        0 -> {
                            AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("بيانات حساب GitHub", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        profile?.let { p ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Surface(color = DesktopColors.SuccessContainer, shape = RoundedCornerShape(4.dp)) {
                                                    Text("${p.publicRepos} عام", color = DesktopColors.SuccessGreen, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                                }
                                                Surface(color = DesktopColors.WarningContainer, shape = RoundedCornerShape(4.dp)) {
                                                    Text("${p.privateRepos} خاص", color = DesktopColors.WarningAmber, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                                }
                                            }
                                        }
                                    }
                                    DesktopTextField(
                                        value = tokenInput,
                                        onValueChange = onTokenChange,
                                        modifier = Modifier.fillMaxWidth(),
                                        label = "GitHub Personal Access Token",
                                        monospace = true,
                                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = { showToken = !showToken }) {
                                                Icon(if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility, null, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    )
                                }
                            }

                            AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("تسجيل الدخول السريع عبر OAuth", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        DesktopTextField(
                                            value = oauthClientIdInput,
                                            onValueChange = onOAuthClientIdChange,
                                            modifier = Modifier.weight(1f),
                                            label = "OAuth Client ID",
                                            monospace = true
                                        )
                                        DesktopOutlinedButton(
                                            text = "ربط عبر المتصفح",
                                            icon = Icons.Default.Login,
                                            height = 38.dp,
                                            onClick = onStartOAuth
                                        )
                                    }
                                    AnimatedVisibility(visible = oauthPrompt != null) {
                                        oauthPrompt?.let { prompt ->
                                            Surface(
                                                color = DesktopColors.Background,
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column {
                                                        Text("أدخل الرمز في GitHub:", color = DesktopColors.TextSecondary, fontSize = 11.5.sp)
                                                        Text(prompt.userCode, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp, fontFamily = FontFamily.Monospace)
                                                    }
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        DesktopOutlinedButton(text = "نسخ", onClick = { onCopyText(prompt.userCode) })
                                                        DesktopOutlinedButton(text = "فتح المتصفح", onClick = { onOpenUrl(prompt.verificationUri) })
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("تسجيل الخروج", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text("إزالة رمز GitHub المحفوظ وفصل الجلسة الحالية.", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = onLogout,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, DesktopColors.ErrorRed.copy(alpha = 0.6f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DesktopColors.ErrorRed)
                                    ) {
                                        Icon(Icons.Default.Logout, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تسجيل الخروج", fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        1 -> {
                            AnimatedBuildBoxCard {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("مجلد حفظ مخرجات البناء (APK / EXE)", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        DesktopTextField(
                                            value = downloadsDir,
                                            onValueChange = {},
                                            readOnly = true,
                                            modifier = Modifier.weight(1f),
                                            label = "المسار الافتراضي للتنزيلات",
                                            monospace = true
                                        )
                                        DesktopOutlinedButton(
                                            text = "تغيير المجلد",
                                            icon = Icons.Default.FolderOpen,
                                            height = 38.dp,
                                            onClick = { onPickFolder()?.let { onPickDownloadsDir(it.absolutePath) } }
                                        )
                                    }
                                }
                            }
                        }

                        2 -> {
                            AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("تحديثات BuildBox Desktop", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                            Text(
                                                "الإصدار المثبت: v${BuildDesktopConfig.APP_VERSION} · ${BuildDesktopConfig.UPDATE_REPO}",
                                                color = DesktopColors.TextSecondary,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.5.sp
                                            )
                                            if (availableUpdate != null) {
                                                Text(
                                                    "إصدار جديد متاح: ${availableUpdate.tagName}",
                                                    color = DesktopColors.BrandIndigoLight,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            DesktopOutlinedButton(
                                                text = "ما الجديد؟",
                                                icon = Icons.Default.NewReleases,
                                                onClick = onOpenWhatsNew
                                            )
                                            DesktopOutlinedButton(
                                                text = if (isCheckingUpdate) "جاري الفحص..." else "فحص التحديثات",
                                                icon = Icons.Default.Refresh,
                                                enabled = !isCheckingUpdate && updateProgress == null,
                                                onClick = onCheckUpdates
                                            )
                                            if (availableUpdate != null) {
                                                AnimatedGradientButton(
                                                    text = "تثبيت ${availableUpdate.tagName}",
                                                    icon = Icons.Default.SystemUpdate,
                                                    height = 32.dp,
                                                    onClick = onOpenUpdateModal
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("اختصارات لوحة المفاتيح", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    val shortcuts = listOf(
                                        "Ctrl+K" to "فتح لوحة الأوامر السريعة (Command Palette)",
                                        "Ctrl+1" to "الانتقال إلى استوديو البناء السحابي (مشروع جديد)",
                                        "Ctrl+2" to "الانتقال إلى شاشة تحديث مشروع محدد وإكمال العمل",
                                        "Ctrl+3" to "الانتقال إلى مستودعات GitHub والمشاريع",
                                        "Ctrl+4" to "الانتقال إلى سجلات البناء والطرفية",
                                        "Ctrl+5" to "الانتقال إلى إدارة المواقع (GitHub Pages)",
                                        "Ctrl+6" to "الانتقال إلى الإعدادات",
                                        "Esc" to "إغلاق النوافذ المنبثقة ولوحة الأوامر"
                                    )
                                    shortcuts.forEach { (key, desc) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(desc, color = DesktopColors.TextSecondary, fontSize = 12.5.sp)
                                            DesktopKbdBadge(key)
                                        }
                                        HorizontalDivider(color = DesktopColors.Border.copy(alpha = 0.5f), thickness = 1.dp)
                                    }
                                }
                            }
                        }
                    }
                }
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(settingsScroll),
                    style = desktopScrollbarStyle(),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 8.dp, horizontal = 4.dp)
                )
            }
        }
    }
}

/**
 * Screen 8: Software Update Inspector Modal (620dp)
 */
@Composable
fun AppUpdateModalDialog(
    release: AppReleaseInfo,
    updateProgress: Int?,
    onDismiss: () -> Unit,
    onInstall: () -> Unit,
    onOpenGitHub: () -> Unit
) {
    val sizeBytes = release.installerExeSizeBytes.takeIf { it > 0 } ?: release.portableZipSizeBytes
    val sizeLabel = if (sizeBytes > 0) String.format(java.util.Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0)) else "جاهز"
    val notesLines = remember(release.notes) {
        release.notes.lineSequence()
            .map { it.trim().trimStart('-', '*', '•').trim() }
            .filter { it.isNotBlank() }
            .take(6)
            .toList()
            .ifEmpty { listOf("تحسينات في الأداء واستقرار البناء السحابي لتطبيق BuildBox Desktop.") }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            shadowElevation = 28.dp,
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .padding(24.dp)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BuildBoxLogoTile(size = 36.dp, cornerRadius = 6.dp, useMonogram = true)
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("تحديث متاح لـ BuildBox", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Surface(
                                    color = DesktopColors.SuccessContainer,
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, DesktopColors.SuccessGreen.copy(alpha = 0.4f))
                                ) {
                                    Text("Verified", color = DesktopColors.SuccessGreen, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                }
                            }
                            Text(
                                "v${BuildDesktopConfig.APP_VERSION} → ${release.tagName}",
                                color = DesktopColors.BrandIndigoLight,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    UpdateStatTile("الإصدار الحالي", "v${BuildDesktopConfig.APP_VERSION}", Modifier.weight(1f))
                    UpdateStatTile("الإصدار الجديد", release.tagName, Modifier.weight(1f), highlight = true)
                    UpdateStatTile("الحجم والتاريخ", "$sizeLabel · ${release.publishedAt}", Modifier.weight(1.2f))
                }

                Surface(
                    color = DesktopColors.Background,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DesktopColors.Border)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ملاحظات الإصدار (Changelog)", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        notesLines.forEach { note ->
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CheckCircle, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(14.dp).padding(top = 2.dp))
                                Text(note, color = DesktopColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = updateProgress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("جاري تحميل حزمة التحديث...", color = DesktopColors.TextPrimary, fontSize = 12.sp)
                            Text("${updateProgress ?: 0}%", color = DesktopColors.BrandIndigoLight, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                        AnimatedShimmerProgressBar(progress = (updateProgress ?: 0) / 100f)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DesktopOutlinedButton(
                        text = "عرض على GitHub",
                        icon = Icons.Default.OpenInNew,
                        onClick = onOpenGitHub
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DesktopOutlinedButton(
                            text = "تذكيري لاحقاً",
                            enabled = updateProgress == null,
                            onClick = onDismiss
                        )
                        AnimatedGradientButton(
                            text = if (updateProgress != null) "جاري التحميل..." else "تحميل التحديث الآن",
                            icon = Icons.Default.SystemUpdate,
                            enabled = updateProgress == null,
                            height = 32.dp,
                            onClick = onInstall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateStatTile(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Surface(
        modifier = modifier,
        color = if (highlight) DesktopColors.TealContainer else DesktopColors.SurfaceVariant,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (highlight) DesktopColors.BrandIndigoLight.copy(alpha = 0.5f) else DesktopColors.Border)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = DesktopColors.TextSecondary, fontSize = 10.5.sp)
            Text(value, color = if (highlight) DesktopColors.BrandIndigoLight else DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

/**
 * Post-Update What's New Modal (620dp)
 */
@Composable
fun WhatsNewModalDialog(
    previousVersion: String,
    release: AppReleaseInfo?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onOpenReleasesPage: () -> Unit
) {
    val scrollState = rememberScrollState()
    val remoteNotes = remember(release?.notes) {
        release?.notes.orEmpty()
            .lineSequence()
            .map { it.trim().trimStart('-', '*', '•', '#').trim() }
            .filter { it.isNotBlank() }
            .take(8)
            .toList()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            shadowElevation = 28.dp,
            modifier = Modifier
                .widthIn(max = 620.dp)
                .heightIn(max = 620.dp)
                .fillMaxWidth()
                .padding(24.dp)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BuildBoxLogoTile(size = 38.dp, cornerRadius = 6.dp, useMonogram = true)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Surface(
                                color = DesktopColors.TealContainer,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = if (previousVersion.isNotBlank()) "تم التحديث بنجاح" else "ما الجديد في هذا الإصدار",
                                    color = DesktopColors.BrandIndigoLight,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "BuildBox Desktop v${BuildDesktopConfig.APP_VERSION}",
                                color = DesktopColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            if (previousVersion.isNotBlank()) {
                                Text(
                                    text = "v$previousVersion → v${BuildDesktopConfig.APP_VERSION}",
                                    color = DesktopColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                Box(modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = DesktopColors.BrandIndigoLight
                                )
                                Text("جاري جلب ملاحظات الإصدار من GitHub...", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                            }
                        } else if (remoteNotes.isNotEmpty()) {
                            Surface(
                                color = DesktopColors.Background,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, DesktopColors.Border)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "ملاحظات الإصدار (${release?.tagName ?: "v${BuildDesktopConfig.APP_VERSION}"})",
                                        color = DesktopColors.BrandIndigoLight,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp
                                    )
                                    remoteNotes.forEach { line ->
                                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Default.NewReleases, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(14.dp).padding(top = 2.dp))
                                            Text(line, color = DesktopColors.TextPrimary, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            color = DesktopColors.Background,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DesktopColors.Border)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("أبرز التحسينات والمميزات الجديدة", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                WhatsNewCatalog.highlights.forEach { item ->
                                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            null,
                                            tint = DesktopColors.BrandIndigoLight,
                                            modifier = Modifier.size(15.dp).padding(top = 2.dp)
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(item.title, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                            Text(item.description, color = DesktopColors.TextSecondary, fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    VerticalScrollbar(
                        adapter = rememberScrollbarAdapter(scrollState),
                        style = desktopScrollbarStyle(),
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DesktopOutlinedButton(
                        text = "سجل الإصدارات على GitHub",
                        icon = Icons.Default.OpenInNew,
                        onClick = onOpenReleasesPage
                    )
                    AnimatedGradientButton(
                        text = "ابدأ الاستخدام",
                        icon = Icons.Default.CheckCircle,
                        height = 32.dp,
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}


/**
 * Mobile-Style Screen: Update Existing Project & Continue Work (with Release Notes & Version Bump)
 */
@Composable
fun UpdateExistingProjectTab(
    externalPath: String? = null,
    onClearExternalPath: () -> Unit = {},
    client: GitHubDesktopClient,
    token: String,
    repos: List<RepoItem>,
    selectedRepo: RepoItem?,
    onSelectRepo: (RepoItem) -> Unit,
    onRefreshRepos: () -> Unit,
    onGoToRuns: () -> Unit,
    onShowToast: (String, ToastType) -> Unit,
    onPickFile: () -> File?,
    onPickFolder: () -> File?
) {
    val scope = rememberCoroutineScope()
    val activeRepo = selectedRepo ?: repos.firstOrNull()
    var targetBranch by remember(activeRepo?.fullName) { mutableStateOf(activeRepo?.defaultBranch ?: "main") }
    var repoDropdownExpanded by remember { mutableStateOf(false) }
    var repoSearch by remember { mutableStateOf("") }

    var selectedPath by remember { mutableStateOf("") }
    var outputType by remember { mutableStateOf(BuildOutputType.WINDOWS_APP) }
    var pushCodeOnly by remember { mutableStateOf(false) }
    var enableReleases by remember { mutableStateOf(false) }
    var autoBumpVersion by remember { mutableStateOf(false) }
    var releaseNotes by remember { mutableStateOf("") }
    var commitMessage by remember { mutableStateOf("") }

    var uploadLogs by remember { mutableStateOf<List<String>>(emptyList()) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf(0f) }
    var uploadDone by remember { mutableStateOf(false) }
    var inspection by remember { mutableStateOf<ProjectInspection?>(null) }

    LaunchedEffect(externalPath) {
        if (!externalPath.isNullOrBlank()) {
            selectedPath = externalPath
            onClearExternalPath()
        }
    }

    val selectedFile = remember(selectedPath) {
        selectedPath.trim().takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    LaunchedEffect(selectedFile) {
        inspection = if (selectedFile != null) {
            runCatching { client.inspectProjectSource(selectedFile) }.getOrNull()
        } else null
        inspection?.let { info ->
            outputType = info.suggestedOutputType
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DesktopToolbarHeader(
            title = "تحديث مشروع محدد وإكمال العمل",
            subtitle = activeRepo?.fullName ?: "اختر مستودعاً قائماً",
            badgeText = activeRepo?.defaultBranch,
            badgeColor = DesktopColors.BrandIndigoLight
        ) {
            DesktopOutlinedButton(
                text = "اختيار مجلد",
                icon = Icons.Default.FolderOpen,
                onClick = {
                    onPickFolder()?.let { selectedPath = it.absolutePath }
                }
            )
            DesktopOutlinedButton(
                text = "مزامنة المستودعات",
                icon = Icons.Default.Refresh,
                onClick = onRefreshRepos
            )
        }
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left Form Pane
            val formScroll = rememberScrollState()
            Column(modifier = Modifier.weight(1.22f).fillMaxHeight()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(formScroll)
                        .padding(start = 20.dp, top = 18.dp, bottom = 20.dp, end = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        "1. المشروع المستهدف والفرع (مستودع قائم)",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )

                    if (repos.isEmpty()) {
                        Surface(
                            color = DesktopColors.WarningContainer,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DesktopColors.WarningAmber.copy(alpha = 0.45f))
                        ) {
                            Text(
                                "لا توجد مستودعات حالية في حسابك. اضغط على مزامنة أو أنشئ مشروعاً جديداً من استوديو البناء.",
                                color = DesktopColors.TextPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                            )
                        }
                    } else {
                        Box {
                            Surface(
                                color = DesktopColors.Surface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, DesktopColors.Border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { repoDropdownExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            if (activeRepo?.isPrivate == true) Icons.Default.Lock else Icons.Default.Public,
                                            contentDescription = null,
                                            tint = if (activeRepo?.isPrivate == true) DesktopColors.WarningAmber else DesktopColors.SuccessGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column {
                                            Text(
                                                activeRepo?.fullName ?: "اختر مشروعاً",
                                                color = DesktopColors.TextPrimary,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                if (activeRepo?.isPrivate == true) "مستودع خاص · آخر تحديث ${activeRepo.updatedAt}"
                                                else "مستودع عام · آخر تحديث ${activeRepo?.updatedAt.orEmpty()}",
                                                color = DesktopColors.TextSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("تغيير", color = DesktopColors.BrandIndigoLight, fontSize = 11.5.sp)
                                        Icon(Icons.Default.ExpandMore, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            DropdownMenu(
                                expanded = repoDropdownExpanded,
                                onDismissRequest = { repoDropdownExpanded = false },
                                modifier = Modifier
                                    .width(420.dp)
                                    .background(DesktopColors.Surface)
                                    .border(1.dp, DesktopColors.Border, RoundedCornerShape(6.dp))
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    DesktopTextField(
                                        value = repoSearch,
                                        onValueChange = { repoSearch = it },
                                        label = "ابحث عن مشروع...",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                val filtered = repos.filter {
                                    repoSearch.isBlank() || it.fullName.contains(repoSearch, ignoreCase = true)
                                }
                                filtered.take(15).forEach { r ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(r.name, color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp)
                                                Text(r.defaultBranch, color = DesktopColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                            }
                                        },
                                        onClick = {
                                            onSelectRepo(r)
                                            targetBranch = r.defaultBranch
                                            repoDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        DesktopTextField(
                            value = targetBranch,
                            onValueChange = { targetBranch = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = "الفرع المستهدف (Branch)",
                            monospace = true
                        )
                    }

                    HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

                    Text(
                        "2. ملفات التحديث (.zip أو مجلد الكود)",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )

                    Surface(
                        color = DesktopColors.Surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, DesktopColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable {
                                onPickFile()?.let { selectedPath = it.absolutePath }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.DriveFolderUpload, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(24.dp))
                            Text(
                                "اسحب وأفلت ملف ZIP أو مجلد التعديلات هنا لإضافتها للمشروع",
                                color = DesktopColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "سيتم رفع الملفات المحدّثة فقط إلى المستودع المختار دون إنشاء مستودع جديد",
                                color = DesktopColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        DesktopTextField(
                            value = selectedPath,
                            onValueChange = { selectedPath = it },
                            modifier = Modifier.weight(1f),
                            label = "مسار ملف ZIP أو مجلد التحديث",
                            monospace = true
                        )
                        DesktopOutlinedButton(
                            text = "ملف ZIP",
                            icon = Icons.Default.FolderZip,
                            height = 38.dp,
                            onClick = { onPickFile()?.let { selectedPath = it.absolutePath } }
                        )
                    }

                    AnimatedVisibility(visible = selectedFile != null) {
                        selectedFile?.let { f ->
                            val sizeMb = if (f.isFile) String.format(java.util.Locale.US, "%.2f MB", f.length() / (1024.0 * 1024.0)) else "مجلد مشروع"
                            Surface(
                                color = DesktopColors.TealContainer,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.CheckCircle, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(15.dp))
                                            Text("${f.name} ($sizeMb)", color = DesktopColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        inspection?.let { info ->
                                            Text(
                                                "النوع: ${info.detectedFramework} · ${info.fileCount} ملف" +
                                                    if (info.hasExistingWorkflow) " · Workflow جاهز" else "",
                                                color = DesktopColors.BrandTealLight,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    IconButton(onClick = { selectedPath = "" }, modifier = Modifier.size(22.dp)) {
                                        Icon(Icons.Default.Close, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

                    Text(
                        "3. خيارات البناء والنشر على Releases",
                        color = DesktopColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BuildOutputType.entries.forEach { type ->
                            val typeIcon = when (type) {
                                BuildOutputType.APK_DEBUG -> Icons.Default.BugReport
                                BuildOutputType.APK_RELEASE -> Icons.Default.PhoneAndroid
                                BuildOutputType.WINDOWS_APP -> Icons.Default.DesktopWindows
                            }
                            AnimatedBuildBoxCard(
                                selected = !pushCodeOnly && outputType == type,
                                cornerRadius = 8.dp,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    pushCodeOnly = false
                                    outputType = type
                                }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        typeIcon,
                                        contentDescription = null,
                                        tint = if (!pushCodeOnly && outputType == type) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(type.label, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text(type.subtitle, color = DesktopColors.TextSecondary, fontSize = 10.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }

                    Surface(
                        color = DesktopColors.Surface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DesktopColors.Border)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("رفع الكود فقط بدون بناء ([skip ci])", color = DesktopColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    Text("حفظ التعديلات في المستودع دون تشغيل GitHub Actions.", color = DesktopColors.TextSecondary, fontSize = 10.5.sp)
                                }
                                Switch(checked = pushCodeOnly, onCheckedChange = { pushCodeOnly = it })
                            }

                            AnimatedVisibility(visible = !pushCodeOnly) {
                                Column {
                                    HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("نشر الإصدار على GitHub Releases", color = DesktopColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            Text("إرفاق ملاحظات الإصدار (.github/RELEASE_NOTES.md) للنشر.", color = DesktopColors.TextSecondary, fontSize = 10.5.sp)
                                        }
                                        Switch(checked = enableReleases, onCheckedChange = { enableReleases = it })
                                    }

                                    HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("رفع رقم الإصدار تلقائياً", color = DesktopColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            Text("تحديث رقم النسخة تلقائياً عند البناء السحابي.", color = DesktopColors.TextSecondary, fontSize = 10.5.sp)
                                        }
                                        Switch(checked = autoBumpVersion, onCheckedChange = { autoBumpVersion = it })
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = !pushCodeOnly && enableReleases) {
                        DesktopTextField(
                            value = releaseNotes,
                            onValueChange = { releaseNotes = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 82.dp),
                            label = "ملاحظات الإصدار (Release Notes) — تُنشر على Releases",
                            singleLine = false
                        )
                    }

                    DesktopTextField(
                        value = commitMessage,
                        onValueChange = { commitMessage = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = "رسالة التحديث (اختياري — Commit Message)",
                        monospace = true
                    )

                }
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(formScroll),
                    style = desktopScrollbarStyle(),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 8.dp, horizontal = 4.dp)
                )
            }
            HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)
            Surface(color = DesktopColors.Surface.copy(alpha = 0.65f)) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    AnimatedGradientButton(
                        text = when {
                            isUploading -> "جاري رفع التحديثات..."
                            pushCodeOnly -> "رفع الكود فقط إلى ${activeRepo?.name ?: "المشروع"}"
                            else -> "رفع التحديث وبدء البناء على ${activeRepo?.name ?: "المشروع"}"
                        },
                        icon = Icons.Default.DriveFolderUpload,
                        enabled = !isUploading && activeRepo != null && selectedFile != null && targetBranch.isNotBlank(),
                        height = 38.dp,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val target = activeRepo ?: return@AnimatedGradientButton
                            val file = selectedFile ?: return@AnimatedGradientButton
                            val branch = targetBranch.trim().ifBlank { target.defaultBranch }
                            scope.launch {
                                isUploading = true
                                uploadDone = false
                                uploadProgress = 0.12f
                                uploadLogs = listOf("تجهيز التحديث للمستودع ${target.fullName} (الفرع: $branch)...")
                                client.pushProject(
                                    token = token,
                                    owner = target.owner,
                                    repo = target.name,
                                    branch = branch,
                                    sourcePath = file,
                                    outputType = if (pushCodeOnly) null else outputType,
                                    isPagesOnly = false,
                                    skipCi = pushCodeOnly,
                                    enableGitHubReleases = enableReleases && !pushCodeOnly,
                                    autoBumpVersion = autoBumpVersion && !pushCodeOnly,
                                    releaseNotes = releaseNotes,
                                    customCommitMessage = commitMessage.ifBlank { null },
                                    onLog = { msg ->
                                        uploadLogs = uploadLogs + msg
                                        if (uploadProgress < 0.92f) uploadProgress += 0.08f
                                    }
                                ).onSuccess {
                                    uploadProgress = 1f
                                    uploadDone = true
                                    onShowToast("تم تحديث المشروع ${target.name} بنجاح!", ToastType.SUCCESS)
                                }.onFailure { err ->
                                    uploadLogs = uploadLogs + "خطأ أثناء التحديث: ${err.message}"
                                    onShowToast(err.message ?: "فشل تحديث المشروع", ToastType.ERROR)
                                }
                                isUploading = false
                            }
                        }
                    )
                }
            }
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // Right Live Update Console
            Column(
                modifier = Modifier
                    .weight(0.78f)
                    .fillMaxHeight()
                    .background(DesktopColors.Surface.copy(alpha = 0.4f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("سجل تحديث المشروع", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Surface(
                            color = DesktopColors.SuccessContainer,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, DesktopColors.SuccessGreen.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PulsingStatusDot(DesktopColors.SuccessGreen, size = 5.dp)
                                Text("مباشر", color = DesktopColors.SuccessGreen, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    AnimatedVisibility(visible = uploadDone) {
                        DesktopOutlinedButton(
                            text = "متابعة البناء ←",
                            onClick = onGoToRuns
                        )
                    }
                }

                if (isUploading || uploadDone) {
                    AnimatedShimmerProgressBar(progress = uploadProgress)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(DesktopColors.Background)
                        .border(1.dp, DesktopColors.Border, RoundedCornerShape(6.dp))
                        .padding(12.dp)
                ) {
                    if (uploadLogs.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.DriveFolderUpload, null, tint = DesktopColors.TextMuted, modifier = Modifier.size(28.dp))
                            Text(
                                "اختر المشروع والملفات المحدثة لبدء الدفع...",
                                color = DesktopColors.TextSecondary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    } else {
                        val logListState = rememberLazyListState()
                        LaunchedEffect(uploadLogs.size) {
                            if (uploadLogs.isNotEmpty()) {
                                logListState.animateScrollToItem(uploadLogs.lastIndex)
                            }
                        }
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = logListState,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.fillMaxSize().padding(end = 10.dp)
                            ) {
                                items(uploadLogs) { line ->
                                    Text(
                                        text = "> $line",
                                        color = if (line.contains("فشل") || line.contains("خطأ")) DesktopColors.ErrorRed else DesktopColors.TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            VerticalScrollbar(
                                adapter = rememberScrollbarAdapter(logListState),
                                style = desktopScrollbarStyle(),
                                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}
