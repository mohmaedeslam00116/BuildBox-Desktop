package com.buildbox.desktop

import androidx.compose.ui.graphics.Color

object DesktopColors {
    val Background = Color(0xFF0A0E1A)
    val Surface = Color(0xFF121829)
    val SurfaceVariant = Color(0xFF1C243B)
    val Border = Color(0xFF283352)
    val BrandIndigo = Color(0xFF4F46E5)
    val BrandIndigoLight = Color(0xFF818CF8)
    val BrandTeal = Color(0xFF0D9488)
    val BrandTealLight = Color(0xFF2DD4BF)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val SuccessGreen = Color(0xFF22C55E)
    val WarningAmber = Color(0xFFF59E0B)
    val ErrorRed = Color(0xFFEF4444)

    val PrimaryContainer = Color(0xFF1E224A)
    val TealContainer = Color(0xFF102C30)
    val SuccessContainer = Color(0xFF132E24)
    val WarningContainer = Color(0xFF2E2312)
    val ErrorContainer = Color(0xFF2E151B)
}

enum class DesktopTab(val title: String) {
    HOME("الرئيسية"),
    REPOS("المشاريع"),
    RUNS("السجلات والبناء"),
    PAGES("المواقع"),
    SETTINGS("الإعدادات")
}

enum class BuildOutputType(
    val label: String,
    val subtitle: String,
    val workflowFileName: String
) {
    APK_DEBUG(
        label = "Debug APK",
        subtitle = "تطبيق أندرويد للتجربة السريعة",
        workflowFileName = "build-android-debug.yml"
    ),
    APK_RELEASE(
        label = "Release APK",
        subtitle = "تطبيق أندرويد نهائي موقّع",
        workflowFileName = "build-android-release.yml"
    ),
    WINDOWS_APP(
        label = "Windows EXE",
        subtitle = "برنامج ويندوز محمول / مثبت",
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
            title = "نافذة ما الجديد بعد التحديث",
            description = "عرض تلقائي لأهم المزايا وملاحظات الإصدار فور تشغيل التطبيق بعد كل تحديث، مع إمكانية مراجعتها لاحقاً من الإعدادات."
        ),
        WhatsNewHighlight(
            title = "السحب والإفلات والفحص التلقائي للمشاريع",
            description = "اسحب مجلد المشروع أو ملف ZIP وأفلته داخل النافذة لاكتشاف نوع المشروع (Android / Flutter / Compose / Web) وتوليد سير العمل تلقائياً."
        ),
        WhatsNewHighlight(
            title = "تحديث صامت تلقائي ومثبّت مخصص",
            description = "تحميل التحديثات وتثبيتها بصمت دون إزعاج، مع مثبّت ومزيل تثبيت عربي داكن بالكامل يدعم اختصارات سطح المكتب وقائمة ابدأ."
        ),
        WhatsNewHighlight(
            title = "تحسينات واجهة سطح المكتب",
            description = "شريط عنوان مخصص مع تكبير يحترم شريط المهام، وأشرطة تمرير رأسية في جميع الشاشات، وبحث وفلاتر سريعة للمستودعات."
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
