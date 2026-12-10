package com.buildbox.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import java.io.File
import java.util.Base64

// ─────────────────────────────────────────────────────────────────────────────
// 1. Antigravity / Claude-Style Quick Workspace + Unified Floating Composer
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun AntigravityQuickWorkspaceScreen(
    profile: UserProfile?,
    client: GitHubDesktopClient,
    token: String,
    repos: List<RepoItem>,
    selectedRepo: RepoItem?,
    externalPath: String?,
    onClearExternalPath: () -> Unit,
    onRepoCreatedOrSelected: (RepoItem) -> Unit,
    onOpenTab: (DesktopTab) -> Unit,
    onShowToast: (String, ToastType) -> Unit,
    onPickFile: () -> File?,
    onPickFolder: () -> File?,
    sanitizeRepoName: (String) -> String
) {
    val scope = rememberCoroutineScope()
    var selectedPath by remember { mutableStateOf("") }
    var targetRepoName by remember(selectedRepo?.name) { mutableStateOf(selectedRepo?.name ?: "") }
    var targetBranch by remember(selectedRepo?.defaultBranch) { mutableStateOf(selectedRepo?.defaultBranch ?: "main") }
    var isPrivate by remember { mutableStateOf(true) }
    var outputType by remember { mutableStateOf(BuildOutputType.WINDOWS_APP) }
    var skipCi by remember { mutableStateOf(false) }
    var enableReleases by remember { mutableStateOf(false) }
    var autoBumpVersion by remember { mutableStateOf(false) }
    var composerNote by remember { mutableStateOf("") }

    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf(0f) }
    var uploadLogs by remember { mutableStateOf<List<String>>(emptyList()) }
    var uploadDone by remember { mutableStateOf(false) }
    var inspection by remember { mutableStateOf<ProjectInspection?>(null) }

    var showAttachMenu by remember { mutableStateOf(false) }
    var showRepoMenu by remember { mutableStateOf(false) }
    var showTargetMenu by remember { mutableStateOf(false) }
    var showOptionsMenu by remember { mutableStateOf(false) }

    LaunchedEffect(externalPath) {
        if (!externalPath.isNullOrBlank()) {
            selectedPath = externalPath
            val f = File(externalPath)
            if (targetRepoName.isBlank()) {
                targetRepoName = sanitizeRepoName(if (f.isFile) f.nameWithoutExtension else f.name)
            }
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
        inspection?.let { outputType = it.suggestedOutputType }
    }

    val cleanRepo = sanitizeRepoName(targetRepoName)
    val matchedRepo = remember(cleanRepo, repos) {
        repos.firstOrNull { it.name.equals(cleanRepo, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DesktopColors.Background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Center Calm Hero OR Active Build Console
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                contentAlignment = Alignment.Center
            ) {
                if (uploadLogs.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.widthIn(max = 580.dp)
                    ) {
                        BuildBoxLogoTile(size = 44.dp, cornerRadius = 12.dp)

                        val greetingName = profile?.let { "\u200E@${it.login}" } ?: ""
                        Text(
                            text = if (greetingName.isNotBlank()) "أهلاً $greetingName، ماذا نبني اليوم؟" else "ماذا نبني اليوم؟",
                            color = DesktopColors.TextPrimary,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "اسحب مجلد المشروع أو ملف ZIP، أو ابدأ من قالب جاهز لبناء تطبيقك سحابياً.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 13.5.sp
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            QuickHeroPill(
                                icon = Icons.Default.FolderOpen,
                                label = "مجلد مشروع",
                                onClick = {
                                    onPickFolder()?.let {
                                        selectedPath = it.absolutePath
                                        if (targetRepoName.isBlank()) targetRepoName = sanitizeRepoName(it.name)
                                    }
                                }
                            )
                            QuickHeroPill(
                                icon = Icons.Default.FolderZip,
                                label = "ملف ZIP",
                                onClick = {
                                    onPickFile()?.let {
                                        selectedPath = it.absolutePath
                                        if (targetRepoName.isBlank()) targetRepoName = sanitizeRepoName(it.nameWithoutExtension)
                                    }
                                }
                            )
                            QuickHeroPill(
                                icon = Icons.Default.AutoAwesome,
                                label = "قالب جاهز",
                                onClick = { onOpenTab(DesktopTab.TEMPLATES) }
                            )
                        }

                        AnimatedVisibility(visible = inspection != null) {
                            inspection?.let { info ->
                                Surface(
                                    color = DesktopColors.SelectedCardBg,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, DesktopColors.SelectedCardBorder.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Verified, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "${info.detectedFramework} • ${info.fileCount} ملف • ${info.suggestedOutputType.label}",
                                            color = DesktopColors.TextPrimary,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        color = DesktopColors.Surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, DesktopColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 740.dp)
                            .heightIn(min = 240.dp, max = 380.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PulsingStatusDot(if (isUploading) DesktopColors.BrandIndigoLight else DesktopColors.SuccessGreen)
                                    Text(
                                        if (isUploading) "جاري الرفع والتشغيل..." else "سجل العملية",
                                        color = DesktopColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (uploadDone) {
                                        DesktopOutlinedButton(
                                            text = "السجلات والبناء",
                                            icon = Icons.Default.Terminal,
                                            onClick = { onOpenTab(DesktopTab.RUNS) }
                                        )
                                    }
                                    if (!isUploading) {
                                        DesktopOutlinedButton(
                                            text = "إغلاق",
                                            icon = Icons.Default.Close,
                                            onClick = { uploadLogs = emptyList(); uploadDone = false }
                                        )
                                    }
                                }
                            }
                            if (isUploading || uploadProgress > 0f) {
                                AnimatedShimmerProgressBar(progress = uploadProgress)
                            }
                            val logScroll = rememberLazyListState()
                            LaunchedEffect(uploadLogs.size) {
                                if (uploadLogs.isNotEmpty()) logScroll.animateScrollToItem(uploadLogs.lastIndex)
                            }
                            Surface(
                                color = DesktopColors.Background,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                LazyColumn(
                                    state = logScroll,
                                    modifier = Modifier.fillMaxSize().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    items(uploadLogs) { line ->
                                        Text(line, color = DesktopColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Unified Claude / Antigravity Floating Bottom Composer (20dp radius)
            Surface(
                color = DesktopColors.ComposerSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, DesktopColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 740.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Selected Source Pill (if attached)
                    if (selectedFile != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = DesktopColors.SurfaceVariant,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, DesktopColors.Border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (selectedFile.isDirectory) Icons.Default.Folder else Icons.Default.FolderZip,
                                        null,
                                        tint = DesktopColors.BrandIndigoLight,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(selectedFile.name, color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "إزالة",
                                        tint = DesktopColors.TextMuted,
                                        modifier = Modifier.size(13.dp).pointerHoverIcon(PointerIcon.Hand).clickable { selectedPath = "" }
                                    )
                                }
                            }
                        }
                    }

                    // Clean Borderless Text Input
                    BasicTextField(
                        value = composerNote,
                        onValueChange = { composerNote = it },
                        textStyle = TextStyle(color = DesktopColors.TextPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(DesktopColors.BrandIndigoLight),
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
                        decorationBox = { inner ->
                            if (composerNote.isEmpty()) {
                                Text(
                                    if (enableReleases) "اكتب ملاحظات الإصدار (Release Notes)..."
                                    else "أضف رسالة التحديث أو اتركها فارغة للرفع والبناء مباشرة...",
                                    color = DesktopColors.TextMuted,
                                    fontSize = 13.5.sp
                                )
                            }
                            inner()
                        }
                    )

                    // Single Clean Bottom Toolbar Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            // + Attach Folder or ZIP
                            Box {
                                Surface(
                                    color = DesktopColors.SurfaceVariant.copy(alpha = 0.7f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { showAttachMenu = true }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, contentDescription = "إرفاق", tint = DesktopColors.TextPrimary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }, modifier = Modifier.background(DesktopColors.SurfaceVariant)) {
                                    DropdownMenuItem(
                                        text = { Text("اختيار مجلد مشروع", color = DesktopColors.TextPrimary, fontSize = 12.5.sp) },
                                        leadingIcon = { Icon(Icons.Default.FolderOpen, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(16.dp)) },
                                        onClick = {
                                            showAttachMenu = false
                                            onPickFolder()?.let {
                                                selectedPath = it.absolutePath
                                                if (targetRepoName.isBlank()) targetRepoName = sanitizeRepoName(it.name)
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("اختيار ملف ZIP", color = DesktopColors.TextPrimary, fontSize = 12.5.sp) },
                                        leadingIcon = { Icon(Icons.Default.FolderZip, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(16.dp)) },
                                        onClick = {
                                            showAttachMenu = false
                                            onPickFile()?.let {
                                                selectedPath = it.absolutePath
                                                if (targetRepoName.isBlank()) targetRepoName = sanitizeRepoName(it.nameWithoutExtension)
                                            }
                                        }
                                    )
                                }
                            }

                            // Repo selector pill
                            Box {
                                ComposerContextChip(
                                    icon = Icons.Default.Folder,
                                    label = cleanRepo.ifBlank { "المستودع" },
                                    active = cleanRepo.isNotBlank(),
                                    onClick = { showRepoMenu = true }
                                )
                                DropdownMenu(
                                    expanded = showRepoMenu,
                                    onDismissRequest = { showRepoMenu = false },
                                    modifier = Modifier.background(DesktopColors.SurfaceVariant).widthIn(min = 240.dp, max = 320.dp)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        DesktopTextField(
                                            value = targetRepoName,
                                            onValueChange = { targetRepoName = it },
                                            label = "اسم مستودع جديد أو حالي",
                                            monospace = true
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilterChip(selected = isPrivate, onClick = { isPrivate = true }, label = { Text("خاص", fontSize = 11.sp) })
                                            FilterChip(selected = !isPrivate, onClick = { isPrivate = false }, label = { Text("عام", fontSize = 11.sp) })
                                        }
                                        HorizontalDivider(color = DesktopColors.Border)
                                    }
                                    repos.take(10).forEach { r ->
                                        DropdownMenuItem(
                                            text = { Text(r.name, color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                                            onClick = {
                                                targetRepoName = r.name
                                                targetBranch = r.defaultBranch
                                                onRepoCreatedOrSelected(r)
                                                showRepoMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Target selector pill
                            Box {
                                ComposerContextChip(
                                    icon = Icons.Default.Build,
                                    label = if (skipCi) "رفع الكود فقط" else outputType.label,
                                    active = true,
                                    onClick = { showTargetMenu = true }
                                )
                                DropdownMenu(expanded = showTargetMenu, onDismissRequest = { showTargetMenu = false }, modifier = Modifier.background(DesktopColors.SurfaceVariant)) {
                                    BuildOutputType.entries.forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text("${t.label} — ${t.subtitle}", color = DesktopColors.TextPrimary, fontSize = 12.sp) },
                                            onClick = { outputType = t; skipCi = false; showTargetMenu = false }
                                        )
                                    }
                                    HorizontalDivider(color = DesktopColors.Border)
                                    DropdownMenuItem(
                                        text = { Text("رفع الكود فقط ([skip ci])", color = DesktopColors.TextSecondary, fontSize = 12.sp) },
                                        onClick = { skipCi = true; showTargetMenu = false }
                                    )
                                }
                            }

                            // Options dropdown pill (Releases, Auto-bump, Branch)
                            Box {
                                ComposerTogglePill(
                                    icon = Icons.Default.Tune,
                                    label = if (enableReleases) "Releases" else "خيارات",
                                    selected = enableReleases || autoBumpVersion,
                                    onClick = { showOptionsMenu = true }
                                )
                                DropdownMenu(expanded = showOptionsMenu, onDismissRequest = { showOptionsMenu = false }, modifier = Modifier.background(DesktopColors.SurfaceVariant)) {
                                    DropdownMenuItem(
                                        text = { Text("${if (enableReleases) "✓ " else ""}نشر على GitHub Releases", color = DesktopColors.TextPrimary, fontSize = 12.sp) },
                                        onClick = { enableReleases = !enableReleases }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("${if (autoBumpVersion) "✓ " else ""}رفع رقم الإصدار تلقائياً", color = DesktopColors.TextPrimary, fontSize = 12.sp) },
                                        onClick = { autoBumpVersion = !autoBumpVersion }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("الفرع: $targetBranch (تبديل)", color = DesktopColors.TextSecondary, fontSize = 12.sp) },
                                        onClick = { targetBranch = if (targetBranch == "main") "master" else "main" }
                                    )
                                }
                            }
                        }

                        // Crisp White Circular Submit Button
                        val canSubmit = !isUploading && selectedFile != null && cleanRepo.isNotBlank()
                        Surface(
                            color = if (canSubmit) DesktopColors.Primary else DesktopColors.SurfaceVariant,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .then(if (canSubmit) Modifier.pointerHoverIcon(PointerIcon.Hand).clickable {
                                    val file = selectedFile ?: return@clickable
                                    scope.launch {
                                        isUploading = true
                                        uploadDone = false
                                        uploadProgress = 0.15f
                                        uploadLogs = listOf("تجهيز المستودع $cleanRepo...")
                                        val repoObj = matchedRepo ?: client.createRepo(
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
                                        onRepoCreatedOrSelected(repoObj)
                                        uploadProgress = 0.35f
                                        client.pushProject(
                                            token = token,
                                            owner = repoObj.owner,
                                            repo = repoObj.name,
                                            branch = targetBranch.ifBlank { repoObj.defaultBranch },
                                            sourcePath = file,
                                            outputType = if (skipCi) null else outputType,
                                            isPagesOnly = false,
                                            skipCi = skipCi,
                                            enableGitHubReleases = enableReleases && !skipCi,
                                            autoBumpVersion = autoBumpVersion && !skipCi,
                                            releaseNotes = if (enableReleases) composerNote else "",
                                            customCommitMessage = if (!enableReleases && composerNote.isNotBlank()) composerNote else null,
                                            onLog = { msg ->
                                                uploadLogs = uploadLogs + msg
                                                if (uploadProgress < 0.92f) uploadProgress += 0.08f
                                            }
                                        ).onSuccess {
                                            uploadProgress = 1f
                                            uploadDone = true
                                            onShowToast("تم رفع المشروع ${repoObj.name} بنجاح!", ToastType.SUCCESS)
                                        }.onFailure { err ->
                                            uploadLogs = uploadLogs + "خطأ: ${err.message}"
                                            onShowToast(err.message ?: "فشل الرفع", ToastType.ERROR)
                                        }
                                        isUploading = false
                                    }
                                } else Modifier)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isUploading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = DesktopColors.OnPrimary)
                                } else {
                                    Icon(
                                        Icons.Default.ArrowUpward,
                                        contentDescription = "رفع وبناء",
                                        tint = if (canSubmit) DesktopColors.OnPrimary else DesktopColors.TextMuted,
                                        modifier = Modifier.size(18.dp)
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
private fun QuickHeroPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        color = DesktopColors.Surface,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, DesktopColors.Border),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(14.dp))
            Text(label, color = DesktopColors.TextPrimary, fontSize = 12.5.sp)
        }
    }
}

@Composable
private fun ComposerContextChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) DesktopColors.SurfaceVariant.copy(alpha = 0.65f) else Color.Transparent,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = if (active) DesktopColors.BrandIndigoLight else DesktopColors.TextMuted, modifier = Modifier.size(13.dp))
            Text(label, color = DesktopColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Default.KeyboardArrowDown, null, tint = DesktopColors.TextMuted, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun ComposerTogglePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) DesktopColors.SelectedCardBg else Color.Transparent,
        shape = RoundedCornerShape(999.dp),
        border = if (selected) BorderStroke(1.dp, DesktopColors.SelectedCardBorder) else null,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = if (selected) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary, modifier = Modifier.size(13.dp))
            Text(label, color = if (selected) DesktopColors.TextPrimary else DesktopColors.TextSecondary, fontSize = 12.sp)
        }
    }
}

// 2. Starter Templates Tab
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun TemplatesTab(
    client: GitHubDesktopClient,
    token: String,
    onRepoCreatedOrSelected: (RepoItem) -> Unit,
    onGoToRuns: () -> Unit,
    onShowToast: (String, ToastType) -> Unit,
    sanitizeRepoName: (String) -> String
) {
    val scope = rememberCoroutineScope()
    val templates = remember { client.availableTemplates() }
    var selectedTemplate by remember { mutableStateOf(templates.first()) }
    var repoName by remember { mutableStateOf("my-buildbox-app") }
    var appTitle by remember { mutableStateOf("My BuildBox App") }
    var isPrivate by remember { mutableStateOf(true) }
    var isCreating by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf<List<String>>(emptyList()) }
    var createdDone by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(DesktopColors.Background)) {
        DesktopToolbarHeader(
            title = "قوالب المشاريع الجاهزة (Templates)",
            subtitle = "أنشئ مشروعاً متكاملاً جاهزاً للبناء السحابي بنقرة واحدة"
        )
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .weight(1.2f)
                    .fillMaxHeight()
                    .verticalScroll(scroll)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("1. اختر نوع القالب", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                templates.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { tpl ->
                            AnimatedBuildBoxCard(
                                selected = selectedTemplate.id == tpl.id,
                                modifier = Modifier.weight(1f),
                                onClick = { selectedTemplate = tpl }
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        color = DesktopColors.PrimaryContainer,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            tpl.frameworkTag,
                                            color = DesktopColors.BrandIndigoLight,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.5.sp,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(tpl.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(tpl.subtitle, color = DesktopColors.TextSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
                                }
                            }
                        }
                    }
                }

                Text("2. إعدادات المستودع والتطبيق", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                DesktopTextField(
                    value = repoName,
                    onValueChange = { repoName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "اسم المستودع (بالإنجليزية)",
                    monospace = true
                )
                DesktopTextField(
                    value = appTitle,
                    onValueChange = { appTitle = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "اسم التطبيق / الموقع"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isPrivate, onClick = { isPrivate = true }, label = { Text("مستودع خاص (Private)") })
                    FilterChip(selected = !isPrivate, onClick = { isPrivate = false }, label = { Text("مستودع عام (Public)") })
                }

                val cleanRepo = sanitizeRepoName(repoName)
                AnimatedGradientButton(
                    text = if (isCreating) "جاري إنشاء القالب..." else "إنشاء المستودع وبدء البناء",
                    icon = Icons.Default.AutoAwesome,
                    enabled = !isCreating && cleanRepo.isNotBlank(),
                    height = 38.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            isCreating = true
                            createdDone = false
                            logs = listOf("إنشاء المستودع $cleanRepo...")
                            val repoObj = client.createRepo(token, cleanRepo, isPrivate, "Scaffolded with BuildBox Templates")
                                .getOrElse { err ->
                                    logs = logs + "فشل: ${err.message}"
                                    onShowToast(err.message ?: "تعذر إنشاء المستودع", ToastType.ERROR)
                                    isCreating = false
                                    return@launch
                                }
                            onRepoCreatedOrSelected(repoObj)
                            client.pushStarterTemplate(
                                token = token,
                                owner = repoObj.owner,
                                repo = repoObj.name,
                                branch = repoObj.defaultBranch,
                                template = selectedTemplate,
                                appName = appTitle,
                                onLog = { logs = logs + it }
                            ).onSuccess {
                                createdDone = true
                                onShowToast("تم إنشاء القالب وبدء البناء!", ToastType.SUCCESS)
                            }.onFailure { err ->
                                logs = logs + "خطأ: ${err.message}"
                                onShowToast(err.message ?: "فشل رفع القالب", ToastType.ERROR)
                            }
                            isCreating = false
                        }
                    }
                )
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            Column(
                modifier = Modifier.weight(0.8f).fillMaxHeight().background(DesktopColors.Surface.copy(alpha = 0.4f)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("سجل الإنشاء", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    if (createdDone) {
                        DesktopOutlinedButton(text = "متابعة البناء", icon = Icons.Default.Terminal, onClick = onGoToRuns)
                    }
                }
                Surface(
                    color = DesktopColors.Background,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopColors.Border),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    if (logs.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("اختر قالباً لبدء المشروع فوراً.", color = DesktopColors.TextMuted, fontSize = 12.sp)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(logs) { line ->
                                Text(line, color = DesktopColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. Automations & Folder Watch Mode Tab
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun AutomationsWatchTab(
    repos: List<RepoItem>,
    selectedRepo: RepoItem?,
    watchRules: List<WatchRule>,
    onAddRule: (WatchRule) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onTriggerRuleNow: (WatchRule) -> Unit,
    onPickFolder: () -> File?
) {
    var chosenRepo by remember(selectedRepo?.fullName) { mutableStateOf(selectedRepo ?: repos.firstOrNull()) }
    var branch by remember(chosenRepo?.defaultBranch) { mutableStateOf(chosenRepo?.defaultBranch ?: "main") }
    var folderPath by remember { mutableStateOf("") }
    var outputType by remember { mutableStateOf(BuildOutputType.WINDOWS_APP) }
    var skipCi by remember { mutableStateOf(false) }
    var autoPush by remember { mutableStateOf(true) }
    var showRepoDrop by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(DesktopColors.Background)) {
        DesktopToolbarHeader(
            title = "الأتمتة ومراقبة المجلدات (Watch Mode)",
            subtitle = "اربط مجلداً محلياً بمستودع GitHub ليتم رصد التغييرات ورفعها تلقائياً"
        )
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left: Create new watch rule
            Column(
                modifier = Modifier.weight(0.95f).fillMaxHeight().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("إضافة قاعدة مراقبة جديدة", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)

                Box {
                    AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth(), onClick = { showRepoDrop = true }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                chosenRepo?.fullName ?: "اختر المستودع",
                                color = DesktopColors.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                            Icon(Icons.Default.KeyboardArrowDown, null, tint = DesktopColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    DropdownMenu(expanded = showRepoDrop, onDismissRequest = { showRepoDrop = false }, modifier = Modifier.background(DesktopColors.SurfaceVariant)) {
                        repos.take(15).forEach { r ->
                            DropdownMenuItem(
                                text = { Text(r.fullName, color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                                onClick = { chosenRepo = r; branch = r.defaultBranch; showRepoDrop = false }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DesktopTextField(
                        value = folderPath,
                        onValueChange = { folderPath = it },
                        modifier = Modifier.weight(1f),
                        label = "مسار المجلد المراقب",
                        monospace = true
                    )
                    DesktopOutlinedButton(
                        text = "اختيار",
                        icon = Icons.Default.FolderOpen,
                        onClick = { onPickFolder()?.let { folderPath = it.absolutePath } }
                    )
                }

                DesktopTextField(
                    value = branch,
                    onValueChange = { branch = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "الفرع",
                    monospace = true
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BuildOutputType.entries.forEach { t ->
                        FilterChip(
                            selected = outputType == t,
                            onClick = { outputType = t },
                            label = { Text(t.label, fontSize = 11.sp) }
                        )
                    }
                }

                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("رفع تلقائي فور تعديل الملفات", color = DesktopColors.TextPrimary, fontSize = 12.sp)
                            Switch(checked = autoPush, onCheckedChange = { autoPush = it })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("رفع الكود فقط [skip ci]", color = DesktopColors.TextPrimary, fontSize = 12.sp)
                            Switch(checked = skipCi, onCheckedChange = { skipCi = it })
                        }
                    }
                }

                AnimatedGradientButton(
                    text = "تفعيل المراقبة",
                    icon = Icons.Default.AddTask,
                    enabled = chosenRepo != null && folderPath.isNotBlank() && File(folderPath).exists(),
                    height = 38.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val r = chosenRepo ?: return@AnimatedGradientButton
                        onAddRule(
                            WatchRule(
                                id = System.currentTimeMillis().toString(),
                                repoFullName = r.fullName,
                                branch = branch.ifBlank { r.defaultBranch },
                                localPath = folderPath.trim(),
                                outputType = outputType,
                                skipCi = skipCi,
                                autoPush = autoPush,
                                enabled = true
                            )
                        )
                        folderPath = ""
                    }
                )
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // Right: Active Watch Rules
            Column(
                modifier = Modifier.weight(1.05f).fillMaxHeight().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("قواعد المراقبة النشطة (${watchRules.size})", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                if (watchRules.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("لا توجد مجلدات قيد المراقبة حالياً.", color = DesktopColors.TextMuted, fontSize = 12.5.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                        items(watchRules, key = { it.id }) { rule ->
                            AnimatedBuildBoxCard(selected = rule.enabled, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PulsingStatusDot(if (rule.enabled) DesktopColors.SuccessGreen else DesktopColors.TextMuted)
                                            Text(rule.repoFullName, color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                        }
                                        Switch(checked = rule.enabled, onCheckedChange = { onToggleRule(rule.id) })
                                    }
                                    Text(rule.localPath, color = DesktopColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "الفرع: ${rule.branch} • ${if (rule.skipCi) "[skip ci]" else rule.outputType.label} • ${if (rule.autoPush) "رفع تلقائي" else "تنبيه فقط"}",
                                        color = DesktopColors.TextMuted,
                                        fontSize = 11.sp
                                    )
                                    if (rule.lastTriggeredAt.isNotBlank()) {
                                        Text("آخر تشغيل: ${rule.lastTriggeredAt}", color = DesktopColors.BrandIndigoLight, fontSize = 11.sp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        DesktopOutlinedButton(
                                            text = "رفع الآن",
                                            icon = Icons.Default.CloudUpload,
                                            onClick = { onTriggerRuleNow(rule) }
                                        )
                                        DesktopOutlinedButton(
                                            text = "حذف",
                                            icon = Icons.Default.DeleteOutline,
                                            onClick = { onDeleteRule(rule.id) }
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
}

// ─────────────────────────────────────────────────────────────────────────────
// 4. Releases & QR Code Manager Tab
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun ReleasesManagerTab(
    client: GitHubDesktopClient,
    token: String,
    repo: RepoItem?,
    onShowToast: (String, ToastType) -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyText: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var releases by remember { mutableStateOf<List<GitHubReleaseItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var selectedQrUrl by remember { mutableStateOf<String?>(null) }
    var selectedQrTitle by remember { mutableStateOf("") }

    var newTag by remember { mutableStateOf("v1.0.0") }
    var newTitle by remember { mutableStateOf("") }
    var newBody by remember { mutableStateOf("") }
    var isPrerelease by remember { mutableStateOf(false) }
    var isCreating by remember { mutableStateOf(false) }

    fun loadReleases() {
        val r = repo ?: return
        scope.launch {
            isLoading = true
            client.listReleases(token, r.owner, r.name)
                .onSuccess { releases = it }
                .onFailure { onShowToast(it.message ?: "تعذر جلب الإصدارات", ToastType.ERROR) }
            isLoading = false
        }
    }

    LaunchedEffect(repo?.fullName) { loadReleases() }

    if (repo == null) {
        Box(Modifier.fillMaxSize().background(DesktopColors.Background), contentAlignment = Alignment.Center) {
            Text("اختر مستودعاً من القائمة الجانبية لعرض وإدارة الإصدارات.", color = DesktopColors.TextSecondary, fontSize = 13.sp)
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().background(DesktopColors.Background)) {
        DesktopToolbarHeader(
            title = "إدارة الإصدارات (Releases) ورموز QR",
            subtitle = repo.fullName,
            badgeText = "${releases.size} إصدار",
            badgeColor = DesktopColors.BrandIndigoLight
        ) {
            DesktopOutlinedButton(text = "تحديث", icon = Icons.Default.Refresh, onClick = { loadReleases() })
        }
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left: Releases List
            Column(modifier = Modifier.weight(1.15f).fillMaxHeight().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isLoading && releases.isEmpty()) {
                    SkeletonListPlaceholder(count = 4)
                } else if (releases.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("لا توجد إصدارات منشورة لهذا المستودع بعد.", color = DesktopColors.TextMuted, fontSize = 12.5.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                        items(releases, key = { it.id }) { rel ->
                            AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(rel.name, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                                            Surface(color = DesktopColors.PrimaryContainer, shape = RoundedCornerShape(4.dp)) {
                                                Text(rel.tagName, color = DesktopColors.BrandIndigoLight, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                            if (rel.isPrerelease) {
                                                Surface(color = DesktopColors.WarningContainer, shape = RoundedCornerShape(4.dp)) {
                                                    Text("تجريبي", color = DesktopColors.WarningAmber, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                            }
                                        }
                                        Text(rel.publishedAt, color = DesktopColors.TextMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                    }
                                    if (rel.body.isNotBlank()) {
                                        Text(rel.body, color = DesktopColors.TextSecondary, fontSize = 12.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (rel.assets.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            rel.assets.forEach { asset ->
                                                Surface(color = DesktopColors.Background, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, DesktopColors.BorderSubtle)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            "${asset.name} (${asset.downloadCount} تحميل)",
                                                            color = DesktopColors.TextPrimary,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 11.sp,
                                                            modifier = Modifier.weight(1f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            DesktopOutlinedButton(
                                                                text = "QR",
                                                                icon = Icons.Default.QrCode2,
                                                                onClick = {
                                                                    selectedQrUrl = asset.downloadUrl
                                                                    selectedQrTitle = asset.name
                                                                }
                                                            )
                                                            DesktopOutlinedButton(
                                                                text = "تنزيل",
                                                                icon = Icons.Default.Download,
                                                                onClick = { onOpenUrl(asset.downloadUrl) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        DesktopOutlinedButton(text = "QR للإصدار", icon = Icons.Default.QrCode2, onClick = {
                                            selectedQrUrl = rel.htmlUrl
                                            selectedQrTitle = rel.tagName
                                        })
                                        DesktopOutlinedButton(text = "فتح", icon = Icons.Default.OpenInNew, onClick = { onOpenUrl(rel.htmlUrl) })
                                        DesktopOutlinedButton(text = "حذف", icon = Icons.Default.DeleteOutline, onClick = {
                                            scope.launch {
                                                client.deleteRelease(token, repo.owner, repo.name, rel.id)
                                                    .onSuccess { onShowToast("تم حذف الإصدار", ToastType.SUCCESS); loadReleases() }
                                                    .onFailure { onShowToast(it.message ?: "فشل الحذف", ToastType.ERROR) }
                                            }
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // Right: Create Release + QR Preview
            Column(
                modifier = Modifier.weight(0.85f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                selectedQrUrl?.let { qrUrl ->
                    AnimatedBuildBoxCard(selected = true, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("امسح الرمز بالهاتف: $selectedQrTitle", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            QrCodeView(url = qrUrl, size = 156.dp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DesktopOutlinedButton(text = "نسخ الرابط", icon = Icons.Default.ContentCopy, onClick = {
                                    onCopyText(qrUrl)
                                    onShowToast("تم نسخ الرابط", ToastType.SUCCESS)
                                })
                                DesktopOutlinedButton(text = "إغلاق", icon = Icons.Default.Close, onClick = { selectedQrUrl = null })
                            }
                        }
                    }
                }

                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("نشر إصدار جديد", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        DesktopTextField(value = newTag, onValueChange = { newTag = it }, label = "رقم الإصدار (Tag)", monospace = true, modifier = Modifier.fillMaxWidth())
                        DesktopTextField(value = newTitle, onValueChange = { newTitle = it }, label = "عنوان الإصدار (اختياري)", modifier = Modifier.fillMaxWidth())
                        DesktopTextField(value = newBody, onValueChange = { newBody = it }, label = "ملاحظات الإصدار (Release Notes)", singleLine = false, modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("إصدار تجريبي (Pre-release)", color = DesktopColors.TextPrimary, fontSize = 12.sp)
                            Switch(checked = isPrerelease, onCheckedChange = { isPrerelease = it })
                        }
                        AnimatedGradientButton(
                            text = if (isCreating) "جاري النشر..." else "إنشاء الإصدار على GitHub",
                            icon = Icons.Default.NewReleases,
                            enabled = !isCreating && newTag.isNotBlank(),
                            height = 36.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    isCreating = true
                                    client.createRelease(token, repo.owner, repo.name, newTag, newTitle, newBody, false, isPrerelease)
                                        .onSuccess {
                                            onShowToast("تم نشر الإصدار ${it.tagName}!", ToastType.SUCCESS)
                                            newBody = ""
                                            loadReleases()
                                        }
                                        .onFailure { onShowToast(it.message ?: "فشل إنشاء الإصدار", ToastType.ERROR) }
                                    isCreating = false
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 5. Secrets & Keystore Manager Tab
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun SecretsAndKeystoreTab(
    client: GitHubDesktopClient,
    token: String,
    repo: RepoItem?,
    downloadsDir: File,
    onShowToast: (String, ToastType) -> Unit
) {
    val scope = rememberCoroutineScope()
    var secrets by remember { mutableStateOf<List<RepoSecretItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    var alias by remember { mutableStateOf("buildbox_key") }
    var storePass by remember { mutableStateOf("") }
    var keyPass by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }

    var customSecretName by remember { mutableStateOf("") }
    var customSecretVal by remember { mutableStateOf("") }
    var isSavingSecret by remember { mutableStateOf(false) }

    fun loadSecrets() {
        val r = repo ?: return
        scope.launch {
            isLoading = true
            client.listRepoSecrets(token, r.owner, r.name)
                .onSuccess { secrets = it }
                .onFailure { onShowToast(it.message ?: "تعذر جلب الأسرار", ToastType.ERROR) }
            isLoading = false
        }
    }

    LaunchedEffect(repo?.fullName) { loadSecrets() }

    if (repo == null) {
        Box(Modifier.fillMaxSize().background(DesktopColors.Background), contentAlignment = Alignment.Center) {
            Text("اختر مستودعاً لإدارة أسرار GitHub ومفاتيح التوقيع.", color = DesktopColors.TextSecondary, fontSize = 13.sp)
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().background(DesktopColors.Background)) {
        DesktopToolbarHeader(
            title = "مدير الأسرار ومفاتيح التوقيع (Keystore & Secrets)",
            subtitle = repo.fullName,
            badgeText = "${secrets.size} سر",
            badgeColor = DesktopColors.SuccessGreen
        ) {
            DesktopOutlinedButton(text = "تحديث", icon = Icons.Default.Refresh, onClick = { loadSecrets() })
        }
        HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left: Keystore Generator + Custom Secret
            Column(
                modifier = Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("توليد Keystore للتوقيع ورفعه تلقائياً", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Text(
                            "ينشئ ملف keystore.jks محلياً ثم يشفر الأسرار (KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD) ويرفعها إلى المستودع.",
                            color = DesktopColors.TextSecondary,
                            fontSize = 11.5.sp
                        )
                        DesktopTextField(value = alias, onValueChange = { alias = it }, label = "اسم المفتاح (Key Alias)", monospace = true, modifier = Modifier.fillMaxWidth())
                        DesktopTextField(value = storePass, onValueChange = { storePass = it }, label = "كلمة مرور Keystore (6+ أحرف)", visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        DesktopTextField(value = keyPass, onValueChange = { keyPass = it }, label = "كلمة مرور المفتاح (6+ أحرف)", visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        AnimatedGradientButton(
                            text = if (isGenerating) "جاري الإنشاء والتشفير..." else "توليد Keystore ورفع الأسرار",
                            icon = Icons.Default.Key,
                            enabled = !isGenerating && alias.isNotBlank() && storePass.length >= 6 && keyPass.length >= 6,
                            height = 38.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    isGenerating = true
                                    val ksFile = File(downloadsDir, "${repo.name}-release.jks")
                                    client.generateLocalKeystore(ksFile, alias, storePass, keyPass).onSuccess { file ->
                                        val b64 = Base64.getEncoder().encodeToString(file.readBytes())
                                        val r1 = client.putRepoSecret(token, repo.owner, repo.name, "KEYSTORE_BASE64", b64)
                                        val r2 = client.putRepoSecret(token, repo.owner, repo.name, "KEYSTORE_PASSWORD", storePass)
                                        val r3 = client.putRepoSecret(token, repo.owner, repo.name, "KEY_ALIAS", alias)
                                        val r4 = client.putRepoSecret(token, repo.owner, repo.name, "KEY_PASSWORD", keyPass)
                                        if (r1.isSuccess && r2.isSuccess && r3.isSuccess && r4.isSuccess) {
                                            onShowToast("تم إنشاء ${file.name} ورفع 4 أسرار بنجاح!", ToastType.SUCCESS)
                                            loadSecrets()
                                        } else {
                                            val err = listOf(r1, r2, r3, r4).firstNotNullOfOrNull { it.exceptionOrNull()?.message }
                                            onShowToast(err ?: "فشل رفع بعض الأسرار", ToastType.ERROR)
                                        }
                                    }.onFailure {
                                        onShowToast(it.message ?: "فشل توليد Keystore", ToastType.ERROR)
                                    }
                                    isGenerating = false
                                }
                            }
                        )
                    }
                }

                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("إضافة سر مخصص (GitHub Secret)", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        DesktopTextField(value = customSecretName, onValueChange = { customSecretName = it }, label = "اسم السر (مثال: API_KEY)", monospace = true, modifier = Modifier.fillMaxWidth())
                        DesktopTextField(value = customSecretVal, onValueChange = { customSecretVal = it }, label = "قيمة السر", visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        DesktopOutlinedButton(
                            text = if (isSavingSecret) "جاري الحفظ..." else "تشفير وحفظ السر",
                            icon = Icons.Default.Lock,
                            enabled = !isSavingSecret && customSecretName.isNotBlank() && customSecretVal.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    isSavingSecret = true
                                    client.putRepoSecret(token, repo.owner, repo.name, customSecretName, customSecretVal)
                                        .onSuccess {
                                            onShowToast("تم حفظ السر بنجاح!", ToastType.SUCCESS)
                                            customSecretName = ""
                                            customSecretVal = ""
                                            loadSecrets()
                                        }
                                        .onFailure { onShowToast(it.message ?: "فشل الحفظ", ToastType.ERROR) }
                                    isSavingSecret = false
                                }
                            }
                        )
                    }
                }
            }

            VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

            // Right: Existing Secrets List
            Column(modifier = Modifier.weight(0.9f).fillMaxHeight().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الأسرار المسجلة في المستودع", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                if (isLoading && secrets.isEmpty()) {
                    SkeletonListPlaceholder(count = 4)
                } else if (secrets.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("لا توجد أسرار مضافة لهذا المستودع.", color = DesktopColors.TextMuted, fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                        items(secrets, key = { it.name }) { sec ->
                            AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(sec.name, color = DesktopColors.TextPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                        Text("آخر تحديث: ${sec.updatedAt}", color = DesktopColors.TextMuted, fontSize = 11.sp)
                                    }
                                    DesktopOutlinedButton(
                                        text = "حذف",
                                        icon = Icons.Default.DeleteOutline,
                                        onClick = {
                                            scope.launch {
                                                client.deleteRepoSecret(token, repo.owner, repo.name, sec.name)
                                                    .onSuccess { onShowToast("تم حذف ${sec.name}", ToastType.SUCCESS); loadSecrets() }
                                                    .onFailure { onShowToast(it.message ?: "فشل الحذف", ToastType.ERROR) }
                                            }
                                        }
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

// ─────────────────────────────────────────────────────────────────────────────
// 6. Antigravity Floating Settings Modal
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun AntigravitySettingsModal(
    config: DesktopConfig,
    profile: UserProfile?,
    availableUpdate: AppReleaseInfo?,
    isCheckingUpdates: Boolean,
    onCheckUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onSaveConfig: (DesktopConfig) -> Unit,
    onStartOAuth: () -> Unit,
    onLogout: () -> Unit,
    onPickDownloadsDir: () -> File?,
    onShowWhatsNew: () -> Unit,
    onDismiss: () -> Unit,
    cliStatuses: Map<CliProvider, CliStatus> = emptyMap(),
    initialSection: String = "general",
    onRefreshClis: () -> Unit = {},
    onCopyText: (String) -> Unit = {}
) {
    var search by remember { mutableStateOf("") }
    var section by remember(initialSection) { mutableStateOf(initialSection) }
    var tokenInput by remember(config.token) { mutableStateOf(config.token) }
    var clientIdInput by remember(config.oauthClientId) { mutableStateOf(config.oauthClientId) }
    var downloadsPath by remember(config.downloadsDir) { mutableStateOf(config.downloadsDir) }
    var layoutMode by remember(config.layoutMode) { mutableStateOf(config.layoutMode) }
    var autoDownload by remember(config.autoDownloadArtifacts) { mutableStateOf(config.autoDownloadArtifacts) }
    var defaultCli by remember(config.defaultCliProvider) { mutableStateOf(CliProvider.fromIdOrName(config.defaultCliProvider)) }
    var defaultPerm by remember(config.defaultPermissionMode) { mutableStateOf(HarnessPermissionMode.fromName(config.defaultPermissionMode)) }
    var agyPath by remember(config.agyExecutablePath) { mutableStateOf(config.agyExecutablePath) }
    var codexPath by remember(config.codexExecutablePath) { mutableStateOf(config.codexExecutablePath) }
    var opencodePath by remember(config.opencodeExecutablePath) { mutableStateOf(config.opencodeExecutablePath) }
    var showToken by remember { mutableStateOf(false) }

    val navItems = listOf(
        Triple("general", "عام والتخطيط", Icons.Default.Tune),
        Triple("cli_agents", "وكلاء CLI (Harness)", Icons.Default.Terminal),
        Triple("account", "الحساب و GitHub", Icons.Default.AccountCircle),
        Triple("paths", "مسارات البناء والتنزيل", Icons.Default.Folder),
        Triple("updates", "التحديثات التلقائية", Icons.Default.SystemUpdateAlt),
        Triple("shortcuts", "الاختصارات", Icons.Default.Keyboard)
    ).filter { search.isBlank() || it.second.contains(search, ignoreCase = true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            modifier = Modifier.width(860.dp).height(590.dp)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Settings Sidebar
                Column(
                    modifier = Modifier
                        .width(225.dp)
                        .fillMaxHeight()
                        .background(DesktopColors.SidebarBg)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DesktopTextField(
                            value = search,
                            onValueChange = { search = it },
                            label = "ابحث في الإعدادات...",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("الإعدادات", color = DesktopColors.TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp))
                        navItems.forEach { (id, title, icon) ->
                            val active = section == id
                            Surface(
                                color = if (active) DesktopColors.SurfaceVariant else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { section = id }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(icon, null, tint = if (active) DesktopColors.TextPrimary else DesktopColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    Text(title, color = if (active) DesktopColors.TextPrimary else DesktopColors.TextSecondary, fontSize = 12.5.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                                }
                            }
                        }
                    }

                    profile?.let { p ->
                        Surface(
                            color = DesktopColors.Surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DesktopColors.BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = DesktopColors.SuccessContainer, shape = CircleShape, modifier = Modifier.size(28.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(p.login.take(1).uppercase(), color = DesktopColors.SuccessGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name.ifBlank { p.login }, color = DesktopColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("\u200E@${p.login}", color = DesktopColors.TextMuted, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                VerticalDivider(color = DesktopColors.Border, thickness = 1.dp)

                // Settings Content Pane
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            navItems.firstOrNull { it.first == section }?.second ?: "الإعدادات",
                            color = DesktopColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AnimatedGradientButton(
                                text = "حفظ وإغلاق",
                                icon = Icons.Default.Check,
                                height = 32.dp,
                                onClick = {
                                    onSaveConfig(
                                        config.copy(
                                            token = tokenInput.trim(),
                                            oauthClientId = clientIdInput.trim(),
                                            downloadsDir = downloadsPath.trim(),
                                            layoutMode = layoutMode,
                                            autoDownloadArtifacts = autoDownload,
                                            defaultCliProvider = defaultCli.name,
                                            defaultPermissionMode = defaultPerm.name,
                                            agyExecutablePath = agyPath.trim(),
                                            codexExecutablePath = codexPath.trim(),
                                            opencodeExecutablePath = opencodePath.trim()
                                        )
                                    )
                                    onDismiss()
                                }
                            )
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = DesktopColors.TextSecondary)
                            }
                        }
                    }
                    HorizontalDivider(color = DesktopColors.Border, thickness = 1.dp)

                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (section) {
                            "general" -> {
                                Text("تخطيط الواجهة (Interface Layout)", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    InterfaceLayoutMode.entries.forEach { mode ->
                                        AnimatedBuildBoxCard(
                                            selected = layoutMode == mode,
                                            modifier = Modifier.weight(1f),
                                            onClick = { layoutMode = mode }
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(
                                                    if (mode == InterfaceLayoutMode.QUICK_WORKSPACE) Icons.Default.AutoAwesome else Icons.Default.DashboardCustomize,
                                                    null,
                                                    tint = if (layoutMode == mode) DesktopColors.BrandIndigoLight else DesktopColors.TextSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(mode.title, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                Text(mode.subtitle, color = DesktopColors.TextSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
                                            }
                                        }
                                    }
                                }

                                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("تنزيل المخرجات تلقائياً عند نجاح البناء", color = DesktopColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                            Text("يحفظ ملفات APK / EXE في مجلد التنزيلات فور اكتمال GitHub Actions.", color = DesktopColors.TextSecondary, fontSize = 11.5.sp)
                                        }
                                        AntigravitySegmentedPill(
                                            options = listOf(false to "يدوي", true to "تلقائي"),
                                            selected = autoDownload,
                                            onSelect = { autoDownload = it }
                                        )
                                    }
                                }
                            }
                            "cli_agents" -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("أدوات الوكيل المحلي (Native CLI Harness)", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text("فحص وإعداد Antigravity CLI و Codex CLI و OpenCode CLI على ويندوز.", color = DesktopColors.TextSecondary, fontSize = 11.5.sp)
                                    }
                                    DesktopOutlinedButton(
                                        text = "فحص التثبيت الآن",
                                        icon = Icons.Default.Refresh,
                                        onClick = onRefreshClis
                                    )
                                }

                                Text("الوكيل الافتراضي", color = DesktopColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CliProvider.entries.forEach { prov ->
                                        val selected = defaultCli == prov
                                        AnimatedBuildBoxCard(
                                            selected = selected,
                                            modifier = Modifier.weight(1f),
                                            onClick = { defaultCli = prov }
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                val st = cliStatuses[prov]
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(if (st?.isInstalled == true) DesktopColors.SuccessGreen else DesktopColors.ErrorRed)
                                                    )
                                                    Text(prov.shortLabel, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                                }
                                                Text(
                                                    if (st?.isInstalled == true) st.version else "غير مثبّت",
                                                    color = DesktopColors.TextSecondary,
                                                    fontSize = 10.5.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                Text("مستوى الصلاحيات الافتراضي", color = DesktopColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HarnessPermissionMode.entries.forEach { mode ->
                                        AnimatedBuildBoxCard(
                                            selected = defaultPerm == mode,
                                            modifier = Modifier.weight(1f),
                                            onClick = { defaultPerm = mode }
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(mode.title, color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp)
                                                Text(mode.subtitle, color = DesktopColors.TextSecondary, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }

                                CliProvider.entries.forEach { prov ->
                                    val st = cliStatuses[prov]
                                    val pathVal = when (prov) {
                                        CliProvider.ANTIGRAVITY -> agyPath
                                        CliProvider.CODEX -> codexPath
                                        CliProvider.OPENCODE -> opencodePath
                                    }
                                    AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("${prov.displayName} (${prov.binaryName})", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                                DesktopOutlinedButton(
                                                    text = "نسخ أمر التثبيت",
                                                    icon = Icons.Default.ContentCopy,
                                                    onClick = { onCopyText(prov.installCommand) }
                                                )
                                            }
                                            if (!st?.resolvedPath.isNullOrBlank()) {
                                                Text(
                                                    "المسار المكتشف: ‎${st?.resolvedPath}",
                                                    color = DesktopColors.SuccessGreen,
                                                    fontSize = 10.5.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            } else {
                                                Text(
                                                    "أمر التثبيت: ‎${prov.installCommand}",
                                                    color = DesktopColors.TextMuted,
                                                    fontSize = 10.5.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                            DesktopTextField(
                                                value = pathVal,
                                                onValueChange = { next ->
                                                    when (prov) {
                                                        CliProvider.ANTIGRAVITY -> agyPath = next
                                                        CliProvider.CODEX -> codexPath = next
                                                        CliProvider.OPENCODE -> opencodePath = next
                                                    }
                                                },
                                                label = "مسار مخصص (اختياري، اتركه فارغاً للاكتشاف التلقائي)",
                                                monospace = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                            "account" -> {
                                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("GitHub Personal Access Token", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        DesktopTextField(
                                            value = tokenInput,
                                            onValueChange = { tokenInput = it },
                                            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                                            monospace = true,
                                            label = "Token",
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            DesktopOutlinedButton(
                                                text = if (showToken) "إخفاء الرمز" else "إظهار الرمز",
                                                icon = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                onClick = { showToken = !showToken }
                                            )
                                            DesktopOutlinedButton(text = "ربط OAuth", icon = Icons.Default.OpenInBrowser, onClick = onStartOAuth)
                                            DesktopOutlinedButton(text = "تسجيل الخروج", icon = Icons.Default.Logout, onClick = onLogout)
                                        }
                                    }
                                }
                                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("OAuth Client ID", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        DesktopTextField(value = clientIdInput, onValueChange = { clientIdInput = it }, monospace = true, label = "Client ID", modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                            "paths" -> {
                                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("مجلد حفظ المخرجات (Artifacts)", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            DesktopTextField(value = downloadsPath, onValueChange = { downloadsPath = it }, monospace = true, label = "المسار", modifier = Modifier.weight(1f))
                                            DesktopOutlinedButton(text = "استعراض", icon = Icons.Default.FolderOpen, onClick = { onPickDownloadsDir()?.let { downloadsPath = it.absolutePath } })
                                        }
                                    }
                                }
                            }
                            "updates" -> {
                                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("الإصدار الحالي: v${BuildDesktopConfig.APP_VERSION}", color = DesktopColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            Text(availableUpdate?.let { "متوفر إصدار جديد: v${it.version}" } ?: "تطبيقك محدث", color = DesktopColors.TextSecondary, fontSize = 11.5.sp)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (availableUpdate != null) {
                                                AnimatedGradientButton(text = "تحديث الآن", icon = Icons.Default.SystemUpdateAlt, height = 32.dp, onClick = onOpenUpdateDialog)
                                            }
                                            DesktopOutlinedButton(text = if (isCheckingUpdates) "جاري الفحص..." else "فحص التحديثات", icon = Icons.Default.Refresh, enabled = !isCheckingUpdates, onClick = onCheckUpdates)
                                            DesktopOutlinedButton(text = "ما الجديد", icon = Icons.Default.AutoAwesome, onClick = onShowWhatsNew)
                                        }
                                    }
                                }
                            }
                            "shortcuts" -> {
                                AnimatedBuildBoxCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(
                                            "Ctrl + K" to "فتح لوحة الأوامر والانتقال السريع",
                                            "Ctrl + 1..9" to "التنقل بين مساحات العمل والشاشات",
                                            "Ctrl + R" to "تحديث المستودعات"
                                        ).forEach { (k, desc) ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(desc, color = DesktopColors.TextSecondary, fontSize = 12.sp)
                                                DesktopKbdBadge(k)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
