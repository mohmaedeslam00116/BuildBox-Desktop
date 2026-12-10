package com.buildbox.desktop

enum class CliProvider(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val binaryName: String,
    val installCommand: String,
    val accentHex: Long,
    val suggestedModels: List<String>
) {
    ANTIGRAVITY(
        id = "agy",
        displayName = "Antigravity CLI",
        shortLabel = "Antigravity",
        binaryName = "agy",
        installCommand = "irm https://antigravity.google/cli/install.ps1 | iex",
        accentHex = 0xFF3B82F6,
        suggestedModels = listOf("auto", "gemini-2.5-pro", "gemini-2.5-flash", "claude-sonnet-4-5")
    ),
    CODEX(
        id = "codex",
        displayName = "OpenAI Codex CLI",
        shortLabel = "Codex",
        binaryName = "codex",
        installCommand = "npm i -g @openai/codex && npm i -g @agentclientprotocol/codex-acp",
        accentHex = 0xFF10B981,
        suggestedModels = listOf("auto", "gpt-5.3-codex", "gpt-5.2-codex", "o3")
    ),
    OPENCODE(
        id = "opencode",
        displayName = "OpenCode CLI",
        shortLabel = "OpenCode",
        binaryName = "opencode",
        installCommand = "npm i -g opencode-ai",
        accentHex = 0xFFF59E0B,
        suggestedModels = listOf("auto", "anthropic/claude-sonnet-4-5", "openai/gpt-5", "google/gemini-2.5-pro")
    );

    companion object {
        fun fromIdOrName(value: String): CliProvider {
            return entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) || it.id.equals(value, ignoreCase = true)
            } ?: ANTIGRAVITY
        }
    }
}

enum class HarnessTransportMode(val label: String) {
    ACP_PERSISTENT("ACP (ثنائي الاتجاه)"),
    HEADLESS_FALLBACK("Headless JSON")
}

enum class HarnessPermissionMode(
    val title: String,
    val shortTitle: String,
    val subtitle: String
) {
    SAFE_READ_ONLY(
        title = "قراءة فقط (Safe)",
        shortTitle = "Safe",
        subtitle = "استكشاف وتحليل المشروع؛ يرفض تعديل الملفات أو الأوامر الخطرة تلقائياً."
    ),
    WORKSPACE_AUTO(
        title = "موافقة تفاعلية (Ask)",
        shortTitle = "Ask / Auto",
        subtitle = "يطلب موافقتك التفاعلية عبر ACP عند تنفيذ أوامر أو تعديلات حساسة."
    ),
    FULL_BYPASS(
        title = "تحكم كامل (Turbo)",
        shortTitle = "Turbo",
        subtitle = "تنفيذ فوري وموافقة تلقائية على كافة العمليات داخل المشروع."
    );

    companion object {
        fun fromName(value: String): HarnessPermissionMode {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: WORKSPACE_AUTO
        }
    }
}

data class CliStatus(
    val provider: CliProvider,
    val isInstalled: Boolean,
    val resolvedPath: String = "",
    val acpCommandPath: String = "",
    val hasAcpSupport: Boolean = false,
    val version: String = "",
    val models: List<String> = provider.suggestedModels,
    val error: String = ""
)

enum class ToolCallStatus {
    RUNNING,
    SUCCESS,
    FAILED
}

enum class MessageFeedback {
    NONE,
    HELPFUL,
    NEEDS_WORK
}

enum class FailureRecoveryAction {
    NONE,
    RETRY_LAST,
    SWITCH_SAFE_MODE,
    OPEN_CLI_SETTINGS
}

data class PermissionOption(
    val optionId: String,
    val name: String,
    val kind: String
)

data class PendingPermissionRequest(
    val requestId: String,
    val toolTitle: String,
    val toolKind: String,
    val detail: String,
    val options: List<PermissionOption>
)

sealed class AgentTimelineItem {
    abstract val id: String

    data class UserPromptItem(
        override val id: String,
        val text: String,
        val timestamp: String,
        val provider: CliProvider,
        val workspacePath: String
    ) : AgentTimelineItem()

    data class ThoughtItem(
        override val id: String,
        val text: String
    ) : AgentTimelineItem()

    data class AgentMessageItem(
        override val id: String,
        val text: String,
        val isStreaming: Boolean = false,
        val provider: CliProvider,
        val model: String = "",
        val tokensSummary: String = "",
        val feedback: MessageFeedback = MessageFeedback.NONE,
        val feedbackNote: String = "",
        val sources: List<String> = emptyList()
    ) : AgentTimelineItem()

    data class ToolCallItem(
        override val id: String,
        val toolName: String,
        val detail: String,
        val outputPreview: String = "",
        val status: ToolCallStatus = ToolCallStatus.RUNNING
    ) : AgentTimelineItem()

    data class SystemNoticeItem(
        override val id: String,
        val title: String,
        val detail: String,
        val isError: Boolean = false,
        val nextStepHint: String = "",
        val recoveryAction: FailureRecoveryAction = FailureRecoveryAction.NONE
    ) : AgentTimelineItem()
}

data class AgentSession(
    val id: String,
    val title: String,
    val provider: CliProvider = CliProvider.ANTIGRAVITY,
    val transportMode: HarnessTransportMode = HarnessTransportMode.ACP_PERSISTENT,
    val cliSessionId: String? = null,
    val workspacePath: String = "",
    val linkedRepoFullName: String = "",
    val model: String = "auto",
    val permissionMode: HarnessPermissionMode = HarnessPermissionMode.WORKSPACE_AUTO,
    val continueSession: Boolean = true,
    val items: List<AgentTimelineItem> = emptyList(),
    val pendingPermission: PendingPermissionRequest? = null,
    val isRunning: Boolean = false,
    val totalTokensText: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
