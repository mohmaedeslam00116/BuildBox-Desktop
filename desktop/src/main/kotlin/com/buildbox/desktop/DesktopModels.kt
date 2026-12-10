package com.buildbox.desktop

import androidx.compose.ui.graphics.Color

/**
 * Obsidian Developer Workbench Palette (BuildBox Desktop Design System)
 */
object DesktopColors {
    val Background = Color(0xFF09090B)
    val Surface = Color(0xFF111114)
    val SurfaceVariant = Color(0xFF18181D)
    val Border = Color(0xFF242429)

    // Primary off-white CTA & technical ice-blue accents
    val Primary = Color(0xFFF4F4F5)
    val OnPrimary = Color(0xFF09090B)
    val BrandIndigo = Color(0xFF3B82F6)
    val BrandIndigoLight = Color(0xFF60A5FA)
    val BrandTeal = Color(0xFF3B82F6)
    val BrandTealLight = Color(0xFF93C5FD)

    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)

    val SuccessGreen = Color(0xFF10B981)
    val WarningAmber = Color(0xFFF59E0B)
    val ErrorRed = Color(0xFFEF4444)

    val PrimaryContainer = Color(0xFF1E293B)
    val TealContainer = Color(0xFF172554)
    val SuccessContainer = Color(0xFF064E3B)
    val WarningContainer = Color(0xFF451A03)
    val ErrorContainer = Color(0xFF450A0A)
}

enum class DesktopTab(val title: String, val shortcut: String) {
    HOME("استوديو البناء", "1"),
    UPDATE_PROJECT("تحديث مشروع", "2"),
    REPOS("المشاريع", "3"),
    RUNS("السجلات والبناء", "4"),
    PAGES("المواقع (Pages)", "5"),
    SETTINGS("الإعدادات", "6")
}

enum class BuildOutputType(
    val label: String,
    val subtitle: String,
    val workflowFileName: String
) {
    APK_DEBUG(
        label = "Debug APK",
        subtitle = "للاختبار السريع",
        workflowFileName = "build-android-debug.yml"
    ),
    APK_RELEASE(
        label = "Release APK",
        subtitle = "موقّع للنشر",
        workflowFileName = "build-android-release.yml"
    ),
    WINDOWS_APP(
        label = "Windows EXE",
        subtitle = "تطبيق سطح مكتب",
        workflowFileName = "build-windows.yml"
    )
}

enum class ToastType {
    SUCCESS,
    ERROR,
    INFO
}

data class ToastMessage(
    val id: Long = System.currentTimeMillis(),
    val text: String,
    val type: ToastType = ToastType.INFO
)

data class UserProfile(
    val login: String,
    val name: String,
    val avatarUrl: String,
    val publicRepos: Int,
    val privateRepos: Int
)

data class RepoItem(
    val name: String,
    val fullName: String,
    val owner: String,
    val isPrivate: Boolean,
    val defaultBranch: String,
    val htmlUrl: String,
    val updatedAt: String,
    val description: String,
    val hasPages: Boolean
)

data class WorkflowRunItem(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?,
    val createdAt: String,
    val htmlUrl: String,
    val headBranch: String,
    val event: String,
    val runNumber: Int = 0
)

data class RunStepItem(
    val name: String,
    val status: String,
    val conclusion: String?
)

data class ArtifactItem(
    val id: Long,
    val name: String,
    val sizeBytes: Long,
    val archiveDownloadUrl: String,
    val expired: Boolean
)

data class PagesStatus(
    val enabled: Boolean,
    val url: String?,
    val status: String?
)

data class DesktopConfig(
    val token: String = "",
    val oauthClientId: String = "",
    val lastRepoFullName: String = "",
    val downloadsDir: String = "",
    val lastSeenVersion: String = ""
)

data class WhatsNewHighlight(
    val title: String,
    val description: String
)

object WhatsNewCatalog {
    val highlights = listOf(
        WhatsNewHighlight(
            title = "تصميم Obsidian Workbench الاحترافي",
            description = "واجهة سطح مكتب عالية الكثافة بأسلوب بيئات التطوير الحديثة: شريط علوي مع لوحة أوامر Ctrl+K، شريط جانبي مدمج، وشريط حالة سفلي."
        ),
        WhatsNewHighlight(
            title = "عروض منقسمة (Split-Pane) في كل الشاشات",
            description = "استوديو بناء منقسم، مستكشف مشاريع Master-Detail، عارض سجلات طرفي مع محلل أخطاء عربي مدمج، ومفتش نشر GitHub Pages."
        ),
        WhatsNewHighlight(
            title = "نافذة ما الجديد بعد التحديث",
            description = "عرض تلقائي لأهم المزايا وملاحظات الإصدار فور تشغيل التطبيق بعد كل تحديث، مع إمكانية مراجعتها لاحقاً من الإعدادات."
        ),
        WhatsNewHighlight(
            title = "السحب والإفلات والفحص التلقائي للمشاريع",
            description = "اسحب مجلد المشروع أو ملف ZIP وأفلته داخل النافذة لاكتشاف نوع المشروع (Android / Flutter / Compose / Web) وتوليد سير العمل تلقائياً."
        )
    )
}

data class OAuthDevicePrompt(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresIn: Int,
    val interval: Int
)

data class AppReleaseInfo(
    val tagName: String,
    val version: String,
    val notes: String,
    val htmlUrl: String,
    val portableZipUrl: String?,
    val portableZipName: String?,
    val portableZipSizeBytes: Long = 0L,
    val installerExeUrl: String?,
    val installerExeName: String?,
    val installerExeSizeBytes: Long = 0L,
    val publishedAt: String
)

data class BuildErrorAnalysis(
    val categoryTitle: String,
    val summaryArabic: String,
    val extractedLines: List<String>,
    val aiFixPrompt: String
)

object DesktopLogAnalyzer {
    private val timestampRegex = Regex("""^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z\s*""")

    fun analyze(rawLog: String, repoName: String): BuildErrorAnalysis {
        val cleaned = rawLog.lineSequence()
            .map { it.replace(timestampRegex, "").trimEnd() }
            .filter { it.isNotBlank() }
            .toList()

        val errorKeywords = listOf(
            "FAILURE:", "ERROR:", "Exception", "What went wrong:",
            "Execution failed for task", "Unresolved reference",
            "Compilation error", "error:", "fatal:", "Build failed",
            "Could not resolve", "Permission denied", "Process completed with exit code"
        )

        val matchedIndices = cleaned.indices.filter { idx ->
            val line = cleaned[idx]
            errorKeywords.any { kw -> line.contains(kw, ignoreCase = true) }
        }

        val snippetSet = linkedSetOf<String>()
        if (matchedIndices.isNotEmpty()) {
            for (idx in matchedIndices.take(6)) {
                val start = (idx - 1).coerceAtLeast(0)
                val end = (idx + 3).coerceAtMost(cleaned.lastIndex)
                for (j in start..end) {
                    snippetSet.add(cleaned[j])
                }
            }
        } else {
            snippetSet.addAll(cleaned.takeLast(20))
        }

        val extracted = snippetSet.take(35)
        val joined = extracted.joinToString("\n")

        val (category, explanation) = when {
            joined.contains("Unresolved reference", ignoreCase = true) ||
                joined.contains("Compilation error", ignoreCase = true) ||
                joined.contains("Type mismatch", ignoreCase = true) ->
                "خطأ برمجي في الكود (Compilation)" to
                    "يوجد رمز غير معرّف أو خطأ في كتابة الكود أو استيراد مكتبة ناقصة."

            joined.contains("Could not resolve", ignoreCase = true) ||
                joined.contains("Could not find", ignoreCase = true) ->
                "نقص في المكتبات (Dependencies)" to
                    "تعذر تحميل إحدى المكتبات من المستودعات. تحقق من libs.versions.toml أو build.gradle.kts."

            joined.contains("keystore", ignoreCase = true) ||
                joined.contains("SIGNING", ignoreCase = true) ->
                "مشكلة في التوقيع (Signing)" to
                    "تأكد من إضافة أسرار التوقيع (Secrets) أو تجربة البناء بصيغة Debug."

            joined.contains("SDK", ignoreCase = true) ||
                joined.contains("license", ignoreCase = true) ->
                "مشكلة في حزمة SDK" to
                    "بعض مكونات النظام أو التراخيص في ملف Workflow تحتاج تحديثاً."

            joined.contains("pyinstaller", ignoreCase = true) ||
                joined.contains("ModuleNotFoundError", ignoreCase = true) ->
                "نقص مكتبة Python" to
                    "تأكد من إدراج جميع المكتبات المطلوبة داخل requirements.txt."

            else ->
                "فشل في عملية البناء" to
                    "توقف البناء أثناء تنفيذ أوامر التجميع. راجع الأسطر المستخرجة أو انسخ البرومبت للذكاء الاصطناعي."
        }

        val prompt = buildString {
            appendLine("أصلح خطأ البناء التالي في مشروع ($repoName):")
            appendLine("التصنيف: $category")
            appendLine()
            appendLine("الأخطاء المستخرجة من سجل GitHub Actions:")
            appendLine("```")
            appendLine(joined)
            appendLine("```")
            appendLine()
            appendLine("اذكر الملف والسطر المتأثرين والكود المصحح بالكامل.")
        }

        return BuildErrorAnalysis(
            categoryTitle = category,
            summaryArabic = explanation,
            extractedLines = extracted,
            aiFixPrompt = prompt
        )
    }
}

data class ProjectInspection(
    val detectedFramework: String,
    val suggestedOutputType: BuildOutputType,
    val fileCount: Int,
    val totalSizeBytes: Long,
    val hasExistingWorkflow: Boolean
)
