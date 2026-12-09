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
    var showPatInput by remember { mutableStateOf(false) }
    var showToken by remember { mutableStateOf(false) }
    var remainingSeconds by remember(oauthPrompt) { mutableStateOf(oauthPrompt?.expiresIn ?: 900) }

    LaunchedEffect(oauthPrompt) {
        if (oauthPrompt != null) {
            remainingSeconds = oauthPrompt.expiresIn
            while (remainingSeconds > 0) {
                delay(1000L)
                remainingSeconds--
            }
        }
    }

    AmbientGlowBackground {
        val loginScroll = rememberScrollState()
        Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize().verticalScroll(loginScroll).padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = DesktopColors.Surface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, DesktopColors.Border),
                shadowElevation = 24.dp,
                modifier = Modifier.widthIn(max = 980.dp).fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Right Brand Showcase Column (RTL)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            BuildBoxLogoTile(size = 64.dp, cornerRadius = 16.dp)
                            Column {
                                Text(
                                    "BuildBox Desktop",
                                    color = DesktopColors.TextPrimary,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "مصنع التطبيقات والمواقع • v${BuildDesktopConfig.APP_VERSION}",
                                    color = DesktopColors.BrandTealLight,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Text(
                            "حوّل مشروعك إلى APK وبرنامج ويندوز وموقع حي… بضغطة واحدة",
                            color = DesktopColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 28.sp
                        )
                        Text(
                            "ارفع كودك مباشرة إلى GitHub Actions وتابع البناء السحابي وحلّل الأخطاء بالذكاء الاصطناعي دون تعقيد محلي.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 21.sp
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PlatformReadyRow("Android APK", "Debug & Release موقّع", DesktopColors.SuccessGreen)
                            PlatformReadyRow("Windows EXE", "نسخة محمولة ومثبّت رسمي", DesktopColors.BrandIndigoLight)
                            PlatformReadyRow("GitHub Pages", "نشر مواقع ثابتة مجاناً", DesktopColors.BrandTealLight)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(360.dp)
                            .background(DesktopColors.Border)
                    )

                    // Left Auth Action Column
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            "سجّل الدخول عبر GitHub لبدء بناء تطبيقاتك ومواقعك",
                            color = DesktopColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "اربط حسابك لرفع المشاريع، تشغيل GitHub Actions، وتحميل ملفات APK و EXE مباشرة.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 12.sp
                        )

                        Button(
                            onClick = onStartOAuth,
                            enabled = !isConnecting,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF0B1020)
                            )
                        ) {
                            if (isConnecting && oauthPrompt == null) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF0B1020)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("جاري الاتصال بـ GitHub...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("تسجيل الدخول عبر GitHub", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        AnimatedVisibility(
                            visible = oauthPrompt != null,
                            enter = fadeIn(tween(250)) + expandVertically(tween(250)),
                            exit = fadeOut(tween(150)) + shrinkVertically(tween(150))
                        ) {
                            oauthPrompt?.let { prompt ->
                                val mins = remainingSeconds / 60
                                val secs = remainingSeconds % 60
                                Surface(
                                    color = DesktopColors.PrimaryContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            PulsingStatusDot(DesktopColors.BrandTealLight)
                                            Text(
                                                "بانتظار الموافقة من GitHub",
                                                color = DesktopColors.BrandTealLight,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text(
                                            prompt.userCode,
                                            color = DesktopColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 26.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            "الوقت المتبقي: %02d:%02d".format(mins, secs),
                                            color = DesktopColors.TextSecondary,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { onCopyCode(prompt.userCode) }) {
                                                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("نسخ الرمز", fontSize = 12.sp)
                                            }
                                            Button(
                                                onClick = { onOpenUrl(prompt.verificationUri) },
                                                colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal)
                                            ) {
                                                Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("فتح المتصفح", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = DesktopColors.Border)
                            Text("  أو  ", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                            HorizontalDivider(modifier = Modifier.weight(1f), color = DesktopColors.Border)
                        }

                        TextButton(onClick = { showPatInput = !showPatInput }) {
                            Icon(
                                if (showPatInput) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = DesktopColors.BrandIndigoLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (showPatInput) "إخفاء خيار Token المباشر" else "تسجيل الدخول برمز GitHub Token",
                                color = DesktopColors.BrandIndigoLight,
                                fontSize = 13.sp
                            )
                        }

                        AnimatedVisibility(
                            visible = showPatInput,
                            enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                            exit = fadeOut(tween(150)) + shrinkVertically(tween(150))
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onOpenUrl("https://github.com/settings/tokens/new?scopes=repo,workflow&description=BuildBox-Desktop")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    border = BorderStroke(1.dp, DesktopColors.Border)
                                ) {
                                    Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("إنشاء رمز Token جاهز من GitHub بنقرة واحدة", fontSize = 12.sp)
                                }

                                DesktopTextField(
                                    value = tokenInput,
                                    onValueChange = onTokenChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = "ألصق رمز GitHub Token هنا",
                                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showToken = !showToken }) {
                                            Icon(
                                                if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                null
                                            )
                                        }
                                    }
                                )

                                AnimatedGradientButton(
                                    text = "دخول إلى BuildBox",
                                    icon = Icons.Default.VerifiedUser,
                                    enabled = tokenInput.isNotBlank() && !isConnecting,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = onLoginWithToken
                                )
                            }
                        }

                        if (!statusMessage.isNullOrBlank()) {
                            Surface(
                                color = DesktopColors.WarningContainer,
                                shape = RoundedCornerShape(10.dp),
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
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 12.dp, horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun PlatformReadyRow(title: String, subtitle: String, accent: Color) {
    Surface(
        color = DesktopColors.SurfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DesktopColors.Border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(title, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(subtitle, color = DesktopColors.TextSecondary, fontSize = 11.sp)
            }
            Surface(color = accent.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                Text(
                    "جاهز",
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
fun HomeUploadTab(
    externalPath: String? = null,
    onClearExternalPath: () -> Unit = {},
    client: GitHubDesktopClient,
    token: String,
    repos: List<RepoItem>,
    onRepoCreatedOrSelected: (RepoItem) -> Unit,
    onGoToRuns: () -> Unit,
    onShowToast: (String, ToastType) -> Unit,
    onPickFile: () -> File?,
    onPickFolder: () -> File?,
    sanitizeRepoName: (String) -> String
) {
    val scope = rememberCoroutineScope()
    var repoName by remember { mutableStateOf("") }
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

    LaunchedEffect(selectedFile) {
        inspection = if (selectedFile != null) {
            runCatching { client.inspectProjectSource(selectedFile) }.getOrNull()
        } else null
        inspection?.let { info ->
            outputType = info.suggestedOutputType
        }
    }

    val selectedFile = remember(selectedPath) {
        selectedPath.trim().takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    val cleanRepo = sanitizeRepoName(repoName)
    val existingRepoMatch = remember(cleanRepo, repos) {
        repos.firstOrNull { it.name.equals(cleanRepo, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column {
            Text("رفع وبناء المشروع", color = DesktopColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "ارفع مجلد الكود أو ملف ZIP وسيتم رفعه إلى GitHub وتشغيل البناء السحابي تلقائياً.",
                color = DesktopColors.TextSecondary,
                fontSize = 13.sp
            )
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            // Left Form Panel
            AnimatedBuildBoxCard(modifier = Modifier.weight(1.25f).fillMaxHeight()) {
                val formScroll = rememberScrollState()
                Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(formScroll).padding(start = 24.dp, top = 22.dp, bottom = 24.dp, end = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("1. اختيار ملفات المشروع (.zip أو مجلد)", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    // Interactive Drop/Pick Zone
                    Surface(
                        color = DesktopColors.SurfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onPickFile()?.let {
                                    selectedPath = it.absolutePath
                                    if (repoName.isBlank()) repoName = sanitizeRepoName(it.nameWithoutExtension)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(30.dp))
                            Text("اسحب وأفلت مجلد المشروع أو ملف ZIP هنا، أو اضغط للاختيار", color = DesktopColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("يدعم مشاريع Flutter, Android, Compose Desktop, Electron, و HTML/CSS/JS", color = DesktopColors.TextSecondary, fontSize = 11.sp)
                        }
                    }

                    DesktopTextField(
                        value = selectedPath,
                        onValueChange = { selectedPath = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = "مسار ملف ZIP أو مجلد المشروع"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        DesktopOutlinedButton(
                            text = "اختيار ملف ZIP",
                            icon = Icons.Default.FolderZip,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onPickFile()?.let {
                                    selectedPath = it.absolutePath
                                    if (repoName.isBlank()) repoName = sanitizeRepoName(it.nameWithoutExtension)
                                }
                            }
                        )
                        DesktopOutlinedButton(
                            text = "اختيار مجلد المشروع",
                            icon = Icons.Default.FolderOpen,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onPickFolder()?.let {
                                    selectedPath = it.absolutePath
                                    if (repoName.isBlank()) repoName = sanitizeRepoName(it.name)
                                }
                            }
                        )
                    }

                    AnimatedVisibility(visible = selectedFile != null) {
                        selectedFile?.let { f ->
                            val sizeMb = if (f.isFile) String.format(java.util.Locale.US, "%.2f MB", f.length() / (1024.0 * 1024.0)) else "مجلد مشروع"
                            Surface(
                                color = DesktopColors.TealContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DesktopColors.BrandTeal.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.CheckCircle, null, tint = DesktopColors.BrandTealLight, modifier = Modifier.size(16.dp))
                                            Text("${f.name} ($sizeMb)", color = DesktopColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        inspection?.let { info ->
                                            Text(
                                                "النوع المكتشف: ${info.detectedFramework} • ${info.fileCount} ملف" +
                                                    if (info.hasExistingWorkflow) " • يحتوي على Workflow جاهز" else "",
                                                color = DesktopColors.BrandTealLight,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    IconButton(onClick = { selectedPath = "" }, modifier = Modifier.size(20.dp)) {
                                        Icon(Icons.Default.Close, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }

                    Text("2. إعدادات المستودع على GitHub", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        DesktopTextField(
                            value = repoName,
                            onValueChange = { repoName = it },
                            modifier = Modifier.weight(1f),
                            label = "اسم المستودع (بالإنجليزية)"
                        )
                        FilterChip(
                            selected = isPrivate,
                            onClick = { isPrivate = true },
                            label = { Text("خاص") },
                            leadingIcon = { Icon(Icons.Default.Lock, null, modifier = Modifier.size(15.dp)) }
                        )
                        FilterChip(
                            selected = !isPrivate,
                            onClick = { isPrivate = false },
                            label = { Text("عام") },
                            leadingIcon = { Icon(Icons.Default.Public, null, modifier = Modifier.size(15.dp)) }
                        )
                    }

                    if (cleanRepo.isNotBlank()) {
                        Text(
                            text = if (existingRepoMatch != null) {
                                "✓ الاسم صالح — سيتم الرفع إلى المستودع الحالي (${existingRepoMatch.fullName})"
                            } else {
                                "✓ الاسم صالح — سيتم إنشاء مستودع جديد باسم $cleanRepo"
                            },
                            color = DesktopColors.SuccessGreen,
                            fontSize = 12.sp
                        )
                    }

                    Text("3. نوع البناء المطلوب", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BuildOutputType.entries.forEach { type ->
                            val typeIcon = when (type) {
                                BuildOutputType.APK_DEBUG -> Icons.Default.BugReport
                                BuildOutputType.APK_RELEASE -> Icons.Default.PhoneAndroid
                                BuildOutputType.WINDOWS_APP -> Icons.Default.DesktopWindows
                            }
                            AnimatedBuildBoxCard(
                                selected = outputType == type,
                                modifier = Modifier.weight(1f),
                                onClick = { outputType = type }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        typeIcon,
                                        contentDescription = null,
                                        tint = if (outputType == type) DesktopColors.BrandTealLight else DesktopColors.TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(type.label, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(type.subtitle, color = DesktopColors.TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("رفع الكود فقط بدون تشغيل البناء ([skip ci])", color = DesktopColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("مفيد لحفظ تعديلات الكود دون استهلاك دقائق GitHub Actions.", color = DesktopColors.TextSecondary, fontSize = 11.sp)
                        }
                        Switch(checked = skipCi, onCheckedChange = { skipCi = it })
                    }

                    AnimatedGradientButton(
                        text = if (isUploading) "جاري الرفع والتشغيل..." else "رفع وبدء البناء السحابي",
                        icon = Icons.Default.CloudUpload,
                        enabled = !isUploading && selectedFile != null && cleanRepo.isNotBlank(),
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
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(formScroll),
                    style = desktopScrollbarStyle(),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 12.dp, horizontal = 6.dp)
                )
                }
            }

            // Right Live Console Panel
            AnimatedBuildBoxCard(modifier = Modifier.weight(0.85f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("سجل الرفع الفوري", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Surface(color = DesktopColors.SuccessContainer, shape = RoundedCornerShape(999.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PulsingStatusDot(DesktopColors.SuccessGreen, size = 6.dp)
                                    Text("مباشر", color = DesktopColors.SuccessGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        AnimatedVisibility(visible = uploadDone) {
                            TextButton(onClick = onGoToRuns) {
                                Text("متابعة البناء ←", color = DesktopColors.BrandTealLight, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (isUploading || uploadDone) {
                        AnimatedShimmerProgressBar(progress = uploadProgress)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DesktopColors.Background)
                            .border(1.dp, DesktopColors.Border, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        if (uploadLogs.isEmpty()) {
                            Text(
                                "اختر مجلداً أو ملف ZIP واضغط على زر الرفع لمتابعة تفاصيل العملية هنا مباشرة.",
                                color = DesktopColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        } else {
                            val logListState = rememberLazyListState()
                            LaunchedEffect(uploadLogs.size) {
                                if (uploadLogs.isNotEmpty()) {
                                    logListState.animateScrollToItem(uploadLogs.lastIndex)
                                }
                            }
                            Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(state = logListState, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize().padding(end = 12.dp)) {
                                items(uploadLogs) { line ->
                                    Text(
                                        text = "• $line",
                                        color = DesktopColors.TextPrimary,
                                        fontSize = 12.sp,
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
}

@Composable
fun ReposTab(
    client: GitHubDesktopClient,
    token: String,
    repos: List<RepoItem>,
    isLoading: Boolean,
    selectedRepo: RepoItem?,
    onSelectRepo: (RepoItem) -> Unit,
    onOpenRuns: (RepoItem) -> Unit,
    onShowToast: (String, ToastType) -> Unit,
    onPickFolder: () -> File?,
    onOpenUrl: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var repoFilter by remember { mutableStateOf("ALL") }
    var updatingRepoName by remember { mutableStateOf<String?>(null) }

    val filtered = repos.filter { repo ->
        val matchesSearch = search.isBlank() || repo.name.contains(search, ignoreCase = true) || repo.description.contains(search, ignoreCase = true)
        val matchesFilter = when (repoFilter) {
            "PRIVATE" -> repo.isPrivate
            "PUBLIC" -> !repo.isPrivate
            "PAGES" -> repo.hasPages
            else -> true
        }
        matchesSearch && matchesFilter
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("المشاريع", color = DesktopColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Surface(color = DesktopColors.PrimaryContainer, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        "${repos.size} مستودع",
                        color = DesktopColors.BrandIndigoLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            DesktopTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.weight(1f),
                label = "ابحث في مستودعاتك...",
                leadingIcon = { Icon(Icons.Default.Search, null, tint = DesktopColors.TextSecondary) },
                trailingIcon = if (search.isNotBlank()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "مسح البحث", tint = DesktopColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                } else null
            )
            val filters = listOf("ALL" to "الكل", "PRIVATE" to "خاص", "PUBLIC" to "عام", "PAGES" to "Pages")
            filters.forEach { (key, label) ->
                FilterChip(
                    selected = repoFilter == key,
                    onClick = { repoFilter = key },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        if (isLoading && repos.isEmpty()) {
            SkeletonListPlaceholder(count = 4)
        } else if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AnimatedBuildBoxCard(modifier = Modifier.widthIn(max = 420.dp)) {
                    Column(modifier = Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.SearchOff, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(40.dp))
                        Text("لا توجد مستودعات مطابقة", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("جرّب تغيير كلمة البحث أو إزالة الفلتر المحدد.", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        } else {
            val reposListState = rememberLazyListState()
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(state = reposListState, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().padding(end = 14.dp)) {
                items(filtered, key = { it.fullName }) { repo ->
                    val isSelected = selectedRepo?.fullName == repo.fullName
                    val isUpdatingThis = updatingRepoName == repo.fullName
                    AnimatedBuildBoxCard(
                        selected = isSelected,
                        onClick = { onSelectRepo(repo) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(repo.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    if (isSelected) {
                                        Surface(color = DesktopColors.PrimaryContainer, shape = RoundedCornerShape(999.dp)) {
                                            Text("المشروع النشط", color = DesktopColors.BrandIndigoLight, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                        }
                                    }
                                    if (repo.hasPages) {
                                        Surface(color = DesktopColors.TealContainer, shape = RoundedCornerShape(999.dp)) {
                                            Text("Pages", color = DesktopColors.BrandTealLight, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                        }
                                    }
                                    Surface(
                                        color = if (repo.isPrivate) DesktopColors.WarningContainer else DesktopColors.SuccessContainer,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            if (repo.isPrivate) "خاص" else "عام",
                                            color = if (repo.isPrivate) DesktopColors.WarningAmber else DesktopColors.SuccessGreen,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (repo.description.isNotBlank()) {
                                    Text(repo.description, color = DesktopColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    "الفرع: ${repo.defaultBranch} • آخر تحديث: ${repo.updatedAt}",
                                    color = DesktopColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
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
                                ) {
                                    if (isUpdatingThis) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(6.dp))
                                        Text("جاري التحديث...", fontSize = 12.sp)
                                    } else {
                                        Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تحديث الكود [skip ci]", fontSize = 12.sp)
                                    }
                                }
                                Button(
                                    onClick = { onOpenRuns(repo) },
                                    colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal)
                                ) {
                                    Icon(Icons.Default.ReceiptLong, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("السجلات", fontSize = 12.sp)
                                }
                                IconButton(onClick = { onOpenUrl(repo.htmlUrl) }) {
                                    Icon(Icons.Default.OpenInNew, "فتح في المتصفح", tint = DesktopColors.TextSecondary)
                                }
                            }

                        }
                    }
                }
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(reposListState),
                style = desktopScrollbarStyle(),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp)
            )
            }
        }
    }
}

@Composable
fun RunsAndLogsTab(
    client: GitHubDesktopClient,
    token: String,
    repo: RepoItem?,
    downloadsDir: File,
    onShowToast: (String, ToastType) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var runs by remember { mutableStateOf<List<WorkflowRunItem>>(emptyList()) }
    var selectedRun by remember { mutableStateOf<WorkflowRunItem?>(null) }
    var steps by remember { mutableStateOf<List<RunStepItem>>(emptyList()) }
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
            AnimatedBuildBoxCard(modifier = Modifier.widthIn(max = 440.dp)) {
                Column(modifier = Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Build, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(44.dp))
                    Text("اختر مشروعاً أولاً", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("اختر أي مستودع من تبويب المشاريع لعرض عمليات البناء والمخرجات.", color = DesktopColors.TextSecondary, fontSize = 13.sp)
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("عمليات البناء — ${repo.name}", color = DesktopColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { loadRuns() }, border = BorderStroke(1.dp, DesktopColors.Border)) {
                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("تحديث", fontSize = 12.sp)
            }
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Left Runs List
            AnimatedBuildBoxCard(modifier = Modifier.weight(0.95f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("سجل التشغيلات", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    if (isLoading && runs.isEmpty()) {
                        SkeletonListPlaceholder(count = 3)
                    } else if (runs.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("لا توجد عمليات بناء مسجلة بعد.", color = DesktopColors.TextSecondary)
                        }
                    } else {
                        val runsListState = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(state = runsListState, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize().padding(end = 12.dp)) {
                            items(runs, key = { it.id }) { run ->
                                val isSel = selectedRun?.id == run.id
                                val isRunning = run.status != "completed"
                                val (statusColor, statusText) = when {
                                    isRunning -> DesktopColors.WarningAmber to "قيد التنفيذ"
                                    run.conclusion == "success" -> DesktopColors.SuccessGreen to "نجح"
                                    run.conclusion == "failure" -> DesktopColors.ErrorRed to "فشل"
                                    else -> DesktopColors.TextSecondary to (run.conclusion ?: run.status)
                                }
                                AnimatedBuildBoxCard(
                                    selected = isSel,
                                    onClick = {
                                        selectedRun = run
                                        analysis = null
                                        artifacts = emptyList()
                                        steps = emptyList()
                                        scope.launch {
                                            steps = client.listRunSteps(token, repo.owner, repo.name, run.id)
                                            if (run.conclusion == "success") {
                                                client.listArtifacts(token, repo.owner, repo.name, run.id)
                                                    .onSuccess { artifacts = it }
                                            } else if (run.conclusion == "failure") {
                                                client.fetchRunLogText(token, repo.owner, repo.name, run.id)
                                                    .onSuccess { raw -> analysis = DesktopLogAnalyzer.analyze(raw, repo.name) }
                                            }
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                if (run.runNumber > 0) "${run.name} #${run.runNumber}" else run.name,
                                                color = DesktopColors.TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                            Text("${run.createdAt} • ${run.headBranch} • ${run.event}", color = DesktopColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        Surface(color = statusColor.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                if (isRunning) PulsingStatusDot(statusColor, size = 6.dp)
                                                Text(statusText, color = statusColor, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            }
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
            }

            // Right Run Details, Pipeline, AI Error Extractor & Artifacts
            AnimatedBuildBoxCard(modifier = Modifier.weight(1.15f).fillMaxHeight()) {
                val runDetailScroll = rememberScrollState()
                Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(runDetailScroll).padding(start = 20.dp, top = 20.dp, bottom = 20.dp, end = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val run = selectedRun
                    if (run == null) {
                        Text(
                            "اضغط على أي عملية بناء من القائمة لعرض خطوات التنفيذ، الملفات الجاهزة للتحميل، أو تحليل الأخطاء بالذكاء الاصطناعي.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(run.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            OutlinedButton(onClick = { onOpenUrl(run.htmlUrl) }) {
                                Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("فتح على GitHub", fontSize = 12.sp)
                            }
                        }

                        if (steps.isNotEmpty()) {
                            Surface(
                                color = DesktopColors.SurfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, DesktopColors.Border)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("مراحل البناء:", color = DesktopColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    steps.take(8).forEach { step ->
                                        val (c, icon) = when {
                                            step.conclusion == "success" -> DesktopColors.SuccessGreen to Icons.Default.CheckCircle
                                            step.conclusion == "failure" -> DesktopColors.ErrorRed to Icons.Default.Cancel
                                            step.status == "in_progress" -> DesktopColors.WarningAmber to Icons.Default.HourglassTop
                                            else -> DesktopColors.TextSecondary to Icons.Default.RadioButtonUnchecked
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(icon, null, tint = c, modifier = Modifier.size(15.dp))
                                            Text(step.name, color = DesktopColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                                }
                            }
                        }

                        if (artifacts.isNotEmpty()) {
                            Text("الملفات الجاهزة للتحميل:", color = DesktopColors.BrandTealLight, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            artifacts.forEach { art ->
                                Surface(
                                    color = DesktopColors.SurfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, DesktopColors.Border)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(art.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            Text("${String.format(java.util.Locale.US, "%.2f", art.sizeBytes / (1024.0 * 1024.0))} MB", color = DesktopColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    onShowToast("جاري تحميل ${art.name}...", ToastType.INFO)
                                                    client.downloadArtifact(token, art, downloadsDir)
                                                        .onSuccess { file -> onShowToast("تم الحفظ في: ${file.absolutePath}", ToastType.SUCCESS) }
                                                        .onFailure { err -> onShowToast("فشل التحميل: ${err.message}", ToastType.ERROR) }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal)
                                        ) {
                                            Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("تحميل")
                                        }
                                    }
                                }
                            }
                        }

                        analysis?.let { errInfo ->
                            Surface(
                                color = DesktopColors.ErrorContainer,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, DesktopColors.ErrorRed.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(errInfo.categoryTitle, color = DesktopColors.ErrorRed, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(errInfo.summaryArabic, color = DesktopColors.TextPrimary, fontSize = 13.sp)
                                    AnimatedGradientButton(
                                        text = "نسخ برومبت الإصلاح للذكاء الاصطناعي",
                                        icon = Icons.Default.AutoAwesome,
                                        onClick = {
                                            onCopyText(errInfo.aiFixPrompt)
                                            onShowToast("تم نسخ برومبت الإصلاح إلى الحافظة!", ToastType.SUCCESS)
                                        }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(DesktopColors.Background)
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
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 10.dp, horizontal = 6.dp)
                )
                }
            }
        }
    }
}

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

    val pagesScroll = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(pagesScroll).padding(end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column {
            Text("نشر موقع ثابت عبر GitHub Pages", color = DesktopColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("ارفع مجلد HTML/CSS/JS أو ملف ZIP لموقعك، وسيتم نشره تلقائياً على رابط github.io مجاني.", color = DesktopColors.TextSecondary, fontSize = 13.sp)
        }

        AnimatedBuildBoxCard {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                DesktopTextField(
                    value = siteRepoName,
                    onValueChange = { siteRepoName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "اسم مستودع الموقع"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    DesktopTextField(
                        value = siteFolder,
                        onValueChange = { siteFolder = it },
                        modifier = Modifier.weight(1f),
                        label = "مسار مجلد الموقع أو ZIP"
                    )
                    DesktopOutlinedButton(
                        text = "اختيار مجلد",
                        icon = Icons.Default.FolderOpen,
                        onClick = {
                            onPickFolder()?.let {
                                siteFolder = it.absolutePath
                                if (siteRepoName.isBlank()) siteRepoName = sanitizeRepoName(it.name)
                            }
                        }
                    )
                }

                if (previewUrl.isNotBlank()) {
                    Text("الرابط المتوقع: $previewUrl", color = DesktopColors.BrandTealLight, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AnimatedGradientButton(
                        text = if (isDeploying) "جاري النشر..." else "نشر وتفعيل GitHub Pages",
                        icon = Icons.Default.Language,
                        enabled = !isDeploying && siteFolder.isNotBlank() && siteRepoName.isNotBlank(),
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

                    pagesStatus?.url?.let { liveUrl ->
                        IconButton(onClick = {
                            onCopyText(liveUrl)
                            onShowToast("تم نسخ رابط الموقع!", ToastType.SUCCESS)
                        }) {
                            Icon(Icons.Default.ContentCopy, "نسخ الرابط", tint = DesktopColors.TextPrimary)
                        }
                        OutlinedButton(onClick = { onOpenUrl(liveUrl) }) {
                            Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("فتح الموقع")
                        }
                    }
                }
            }
        }

        Text("المواقع المنشورة (${publishedRepos.size})", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        if (publishedRepos.isEmpty()) {
            Text("لا توجد مواقع منشورة بعد في مستودعاتك.", color = DesktopColors.TextSecondary, fontSize = 13.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                publishedRepos.forEach { r ->
                    val url = "https://${r.owner}.github.io/${r.name}/"
                    AnimatedBuildBoxCard(onClick = { onOpenUrl(url) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(r.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(url, color = DesktopColors.BrandTealLight, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            }
                            Icon(Icons.Default.OpenInNew, null, tint = DesktopColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(pagesScroll),
        style = desktopScrollbarStyle(),
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp)
    )
    }
}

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

    val settingsScroll = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(settingsScroll).padding(end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("الإعدادات", color = DesktopColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        // Account & Downloads Card
        AnimatedBuildBoxCard {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("إعدادات الحساب والتنزيلات", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (profile != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = DesktopColors.SuccessContainer, shape = RoundedCornerShape(999.dp)) {
                                Text("${profile.publicRepos} مستودع عام", color = DesktopColors.SuccessGreen, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            Surface(color = DesktopColors.WarningContainer, shape = RoundedCornerShape(999.dp)) {
                                Text("${profile.privateRepos} مستودع خاص", color = DesktopColors.WarningAmber, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                    }
                }

                DesktopTextField(
                    value = tokenInput,
                    onValueChange = onTokenChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = "GitHub Personal Access Token",
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
                        }
                    }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    DesktopTextField(
                        value = downloadsDir,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.weight(1f),
                        label = "مجلد حفظ ملفات APK / Windows EXE"
                    )
                    OutlinedButton(onClick = { onPickFolder()?.let { onPickDownloadsDir(it.absolutePath) } }) {
                        Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تغيير المجلد")
                    }
                }

                AnimatedGradientButton(
                    text = "حفظ والتحقق من الاتصال",
                    icon = Icons.Default.VerifiedUser,
                    enabled = tokenInput.isNotBlank(),
                    onClick = onSaveAndVerify
                )
            }
        }

        // OAuth Card
        AnimatedBuildBoxCard {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("تسجيل الدخول السريع عبر GitHub OAuth", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    DesktopTextField(
                        value = oauthClientIdInput,
                        onValueChange = onOAuthClientIdChange,
                        modifier = Modifier.weight(1f),
                        label = "OAuth Client ID"
                    )
                    Button(
                        onClick = onStartOAuth,
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Default.Login, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ربط عبر المتصفح (OAuth)")
                    }
                }

                AnimatedVisibility(visible = oauthPrompt != null) {
                    oauthPrompt?.let { prompt ->
                        Surface(
                            color = DesktopColors.PrimaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("أدخل هذا الرمز في صفحة GitHub:", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                                    Text(prompt.userCode, color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 22.sp, fontFamily = FontFamily.Monospace)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onCopyText(prompt.userCode) }) { Text("نسخ الرمز") }
                                    Button(onClick = { onOpenUrl(prompt.verificationUri) }) { Text("فتح المتصفح") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Updates Card
        AnimatedBuildBoxCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("تحديثات التطبيق (${BuildDesktopConfig.UPDATE_REPO})", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("الإصدار الحالي: v${BuildDesktopConfig.APP_VERSION}", color = DesktopColors.TextSecondary, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    if (availableUpdate != null) {
                        Text("الإصدار الجديد المتاح: ${availableUpdate.tagName}", color = DesktopColors.BrandTealLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onOpenWhatsNew) {
                        Icon(Icons.Default.NewReleases, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ما الجديد؟")
                    }
                    OutlinedButton(onClick = onCheckUpdates, enabled = !isCheckingUpdate && updateProgress == null) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isCheckingUpdate) "جاري الفحص..." else "التحقق من التحديثات")
                    }
                    if (availableUpdate != null) {
                        Button(
                            onClick = onOpenUpdateModal,
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.BrandTeal)
                        ) {
                            Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (updateProgress != null) "تحميل $updateProgress%" else "عرض وتثبيت التحديث")
                        }
                    }
                }
            }
        }

        // Logout Card
        AnimatedBuildBoxCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("تسجيل الخروج", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("إزالة رمز GitHub المحفوظ وفصل الجلسة الحالية من هذا الجهاز.", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onLogout,
                    border = BorderStroke(1.dp, DesktopColors.ErrorRed.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DesktopColors.ErrorRed)
                ) {
                    Icon(Icons.Default.Logout, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تسجيل الخروج")
                }
            }
        }
    }
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(settingsScroll),
        style = desktopScrollbarStyle(),
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp)
    )
    }
}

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
            .take(5)
            .toList()
            .ifEmpty { listOf("تحسينات في الأداء واستقرار البناء السحابي لتطبيق BuildBox Desktop.") }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, DesktopColors.BrandIndigoLight.copy(alpha = 0.5f)),
            shadowElevation = 28.dp,
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .padding(24.dp)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BuildBoxLogoTile(size = 44.dp, cornerRadius = 12.dp)
                        Column {
                            Surface(color = DesktopColors.TealContainer, shape = RoundedCornerShape(999.dp)) {
                                Text("تحديث جديد متاح", color = DesktopColors.BrandTealLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("وصل تحديث جديد لتطبيق BuildBox Desktop", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = DesktopColors.TextSecondary)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    UpdateStatTile("الإصدار الحالي", "v${BuildDesktopConfig.APP_VERSION}", Modifier.weight(1f))
                    UpdateStatTile("الإصدار الجديد", release.tagName, Modifier.weight(1f), highlight = true)
                    UpdateStatTile("الحجم والتاريخ", "$sizeLabel • ${release.publishedAt}", Modifier.weight(1.2f))
                }

                Surface(
                    color = DesktopColors.SurfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, DesktopColors.Border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ما الجديد في هذا التحديث؟", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        notesLines.forEach { note ->
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CheckCircle, null, tint = DesktopColors.BrandTealLight, modifier = Modifier.size(15.dp).padding(top = 2.dp))
                                Text(note, color = DesktopColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = updateProgress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("جاري تحميل التحديث...", color = DesktopColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${updateProgress ?: 0}%", color = DesktopColors.BrandTealLight, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                        AnimatedShimmerProgressBar(progress = (updateProgress ?: 0) / 100f)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onOpenGitHub) {
                        Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("عرض على GitHub", fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onDismiss, enabled = updateProgress == null) {
                            Text("تذكيري لاحقاً")
                        }
                        AnimatedGradientButton(
                            text = if (updateProgress != null) "جاري التحميل..." else "تحديث الآن",
                            icon = Icons.Default.SystemUpdate,
                            enabled = updateProgress == null,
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
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (highlight) DesktopColors.BrandTeal.copy(alpha = 0.5f) else DesktopColors.Border)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = DesktopColors.TextSecondary, fontSize = 11.sp)
            Text(value, color = if (highlight) DesktopColors.BrandTealLight else DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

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
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, DesktopColors.BrandTeal.copy(alpha = 0.55f)),
            shadowElevation = 28.dp,
            modifier = Modifier
                .widthIn(max = 620.dp)
                .heightIn(max = 640.dp)
                .fillMaxWidth()
                .padding(24.dp)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BuildBoxLogoTile(size = 46.dp, cornerRadius = 12.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Surface(color = DesktopColors.TealContainer, shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    text = if (previousVersion.isNotBlank()) "تم التحديث بنجاح" else "ما الجديد في هذا الإصدار",
                                    color = DesktopColors.BrandTealLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "BuildBox Desktop v${BuildDesktopConfig.APP_VERSION}",
                                color = DesktopColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            if (previousVersion.isNotBlank()) {
                                Text(
                                    text = "تمت الترقية من v$previousVersion إلى v${BuildDesktopConfig.APP_VERSION}",
                                    color = DesktopColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = DesktopColors.TextSecondary)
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
                                    color = DesktopColors.BrandTealLight
                                )
                                Text("جاري جلب ملاحظات الإصدار من GitHub...", color = DesktopColors.TextSecondary, fontSize = 12.sp)
                            }
                        } else if (remoteNotes.isNotEmpty()) {
                            Surface(
                                color = DesktopColors.SurfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, DesktopColors.Border)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "ملاحظات الإصدار (${release?.tagName ?: "v${BuildDesktopConfig.APP_VERSION}"})",
                                        color = DesktopColors.BrandTealLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    remoteNotes.forEach { line ->
                                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Default.NewReleases, null, tint = DesktopColors.BrandTealLight, modifier = Modifier.size(15.dp).padding(top = 2.dp))
                                            Text(line, color = DesktopColors.TextPrimary, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            color = DesktopColors.SurfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, DesktopColors.Border)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("أبرز التحسينات والمميزات الجديدة", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                WhatsNewCatalog.highlights.forEach { item ->
                                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            null,
                                            tint = DesktopColors.BrandTealLight,
                                            modifier = Modifier.size(17.dp).padding(top = 2.dp)
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(item.title, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            Text(item.description, color = DesktopColors.TextSecondary, fontSize = 12.sp)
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
                    TextButton(onClick = onOpenReleasesPage) {
                        Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("سجل الإصدارات على GitHub", fontSize = 12.sp)
                    }
                    AnimatedGradientButton(
                        text = "ابدأ الاستخدام",
                        icon = Icons.Default.CheckCircle,
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}
