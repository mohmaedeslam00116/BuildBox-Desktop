package com.buildbox.desktop

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Layer 7 — Tool Contracts, Risk-Based Policy Engine, Hardened Filesystem Sandbox,
 * MCP Trust Registry, Prompt-Injection Provenance Guard, and Security Audit Log.
 */
enum class ToolRiskTier(val code: String) {
    R0_OBSERVE("R0"),
    R1_REVERSIBLE_LOCAL("R1"),
    R2_EXECUTE_OR_BROAD("R2"),
    R3_EXTERNAL_OR_DESTRUCTIVE("R3")
}

data class ToolFieldSpec(
    val name: String,
    val type: String, // "string", "int", "boolean"
    val required: Boolean = true,
    val maxLength: Int = 4096,
    val minInt: Int = Int.MIN_VALUE,
    val maxInt: Int = Int.MAX_VALUE
)

data class ToolContract(
    val name: String,
    val version: String,
    val purpose: String,
    val riskTier: ToolRiskTier,
    val sideEffectScope: SideEffectScope,
    val requiredCapabilities: Set<String>,
    val timeoutMs: Long = 30_000L,
    val maxOutputBytes: Int = 256 * 1024,
    val strictSchema: Boolean = true,
    val fields: List<ToolFieldSpec> = emptyList()
)

sealed class SchemaValidationResult {
    data object Valid : SchemaValidationResult()
    data class Invalid(val code: String, val reason: String) : SchemaValidationResult()
}

class ToolRegistry {
    private val contracts = ConcurrentHashMap<String, ToolContract>()

    fun register(contract: ToolContract) {
        contracts[contract.name] = contract
    }

    fun get(name: String): ToolContract? = contracts[name]

    fun listAll(): List<ToolContract> = contracts.values.sortedBy { it.name }

    fun validateArguments(toolName: String, args: Map<String, Any?>): SchemaValidationResult {
        val contract = contracts[toolName]
            ?: return SchemaValidationResult.Invalid("UNKNOWN_TOOL", "Tool '$toolName' is not registered.")

        val specByName = contract.fields.associateBy { it.name }
        if (contract.strictSchema) {
            val unknown = args.keys.firstOrNull { it !in specByName }
            if (unknown != null) {
                return SchemaValidationResult.Invalid("UNKNOWN_FIELD", "Unknown argument '$unknown' for '$toolName'.")
            }
        }

        for (spec in contract.fields) {
            val value = args[spec.name]
            if (value == null) {
                if (spec.required) {
                    return SchemaValidationResult.Invalid("MISSING_FIELD", "Missing required argument '${spec.name}'.")
                }
                continue
            }
            when (spec.type) {
                "string" -> {
                    if (value !is String) {
                        return SchemaValidationResult.Invalid("TYPE_MISMATCH", "'${spec.name}' must be a string.")
                    }
                    if (value.length > spec.maxLength) {
                        return SchemaValidationResult.Invalid("MAX_LENGTH", "'${spec.name}' exceeds max length ${spec.maxLength}.")
                    }
                }
                "int" -> {
                    if (value !is Int) {
                        return SchemaValidationResult.Invalid("TYPE_MISMATCH", "'${spec.name}' must be an integer.")
                    }
                    if (value < spec.minInt || value > spec.maxInt) {
                        return SchemaValidationResult.Invalid("OUT_OF_RANGE", "'${spec.name}' out of range [${spec.minInt}, ${spec.maxInt}].")
                    }
                }
                "boolean" -> {
                    if (value !is Boolean) {
                        return SchemaValidationResult.Invalid("TYPE_MISMATCH", "'${spec.name}' must be a boolean.")
                    }
                }
            }
        }
        return SchemaValidationResult.Valid
    }

    companion object {
        fun defaultCodingRegistry(): ToolRegistry = ToolRegistry().apply {
            register(
                ToolContract(
                    name = "fs/read_text_file",
                    version = "1.0.0",
                    purpose = "Read UTF-8 file slice inside workspace",
                    riskTier = ToolRiskTier.R0_OBSERVE,
                    sideEffectScope = SideEffectScope.READ,
                    requiredCapabilities = setOf("workspace.read"),
                    fields = listOf(
                        ToolFieldSpec("path", "string", required = true, maxLength = 1024),
                        ToolFieldSpec("line", "int", required = false, minInt = 1, maxInt = 1_000_000),
                        ToolFieldSpec("limit", "int", required = false, minInt = 1, maxInt = 10_000)
                    )
                )
            )
            register(
                ToolContract(
                    name = "fs/write_text_file",
                    version = "1.0.0",
                    purpose = "Atomically write file inside workspace",
                    riskTier = ToolRiskTier.R1_REVERSIBLE_LOCAL,
                    sideEffectScope = SideEffectScope.WRITE_WORKSPACE,
                    requiredCapabilities = setOf("workspace.write"),
                    fields = listOf(
                        ToolFieldSpec("path", "string", required = true, maxLength = 1024),
                        ToolFieldSpec("content", "string", required = true, maxLength = 2 * 1024 * 1024)
                    )
                )
            )
            register(
                ToolContract(
                    name = "terminal/exec",
                    version = "1.0.0",
                    purpose = "Execute bounded command in workspace",
                    riskTier = ToolRiskTier.R2_EXECUTE_OR_BROAD,
                    sideEffectScope = SideEffectScope.EXEC_SHELL,
                    requiredCapabilities = setOf("process.exec"),
                    timeoutMs = 120_000L,
                    fields = listOf(
                        ToolFieldSpec("command", "string", required = true, maxLength = 4096)
                    )
                )
            )
            register(
                ToolContract(
                    name = "browser/navigate",
                    version = "1.0.0",
                    purpose = "Navigate browser automation to approved URL",
                    riskTier = ToolRiskTier.R3_EXTERNAL_OR_DESTRUCTIVE,
                    sideEffectScope = SideEffectScope.EXTERNAL_NETWORK,
                    requiredCapabilities = setOf("browser.network"),
                    fields = listOf(
                        ToolFieldSpec("url", "string", required = true, maxLength = 2048)
                    )
                )
            )
        }
    }
}

enum class PolicyDecision {
    ALLOW,
    REQUIRE_APPROVAL,
    DENY
}

data class SecurityAuditEntry(
    val timestampMs: Long,
    val toolName: String,
    val target: String,
    val riskTier: ToolRiskTier,
    val decision: PolicyDecision,
    val reason: String
)

object SecurityAuditLog {
    private val entries = CopyOnWriteArrayList<SecurityAuditEntry>()

    fun record(toolName: String, target: String, riskTier: ToolRiskTier, decision: PolicyDecision, reason: String) {
        if (entries.size > 500) {
            entries.removeAt(0)
        }
        entries.add(
            SecurityAuditEntry(
                timestampMs = System.currentTimeMillis(),
                toolName = toolName,
                target = HarnessSecretRedactor.redact(target).take(160),
                riskTier = riskTier,
                decision = decision,
                reason = HarnessSecretRedactor.redact(reason).take(200)
            )
        )
    }

    fun snapshot(): List<SecurityAuditEntry> = entries.toList()
}

object HarnessPolicyEngine {
    private val credentialFragments = listOf(
        ".env", ".ssh", "id_rsa", "id_ed25519", "credentials.json",
        "secrets.json", ".aws/credentials", ".npmrc", ".pypirc", "keystore.jks"
    )
    private val destructiveShellPatterns = listOf(
        "rm -rf /", "rm -rf ~", "mkfs", "format c:", "dd if=", ":(){:|:&};:", "del /f /s /q"
    )

    fun isCredentialPath(path: String): Boolean {
        val norm = path.replace('\\', '/').lowercase()
        return credentialFragments.any { frag ->
            norm.endsWith("/$frag") || norm == frag || norm.contains("/$frag/")
        }
    }

    fun isDestructiveCommand(command: String): Boolean {
        val lower = command.lowercase()
        return destructiveShellPatterns.any { lower.contains(it) }
    }

    fun evaluate(
        toolName: String,
        target: String,
        riskTier: ToolRiskTier,
        mode: HarnessPermissionMode
    ): PolicyDecision {
        // Hard Policy Floor: never allow credential access or catastrophic commands
        if (isCredentialPath(target)) {
            SecurityAuditLog.record(toolName, target, riskTier, PolicyDecision.DENY, "Credential path protected by hard policy floor")
            return PolicyDecision.DENY
        }
        if (riskTier == ToolRiskTier.R2_EXECUTE_OR_BROAD && isDestructiveCommand(target)) {
            SecurityAuditLog.record(toolName, target, riskTier, PolicyDecision.DENY, "Destructive command blocked by hard policy floor")
            return PolicyDecision.DENY
        }

        val decision = when (mode) {
            HarnessPermissionMode.SAFE_READ_ONLY -> {
                if (riskTier == ToolRiskTier.R0_OBSERVE) PolicyDecision.ALLOW else PolicyDecision.DENY
            }
            HarnessPermissionMode.WORKSPACE_AUTO -> {
                when (riskTier) {
                    ToolRiskTier.R0_OBSERVE -> PolicyDecision.ALLOW
                    ToolRiskTier.R1_REVERSIBLE_LOCAL,
                    ToolRiskTier.R2_EXECUTE_OR_BROAD,
                    ToolRiskTier.R3_EXTERNAL_OR_DESTRUCTIVE -> PolicyDecision.REQUIRE_APPROVAL
                }
            }
            HarnessPermissionMode.FULL_BYPASS -> {
                // Even in Turbo mode, R3 external/irreversible actions still require explicit approval
                if (riskTier == ToolRiskTier.R3_EXTERNAL_OR_DESTRUCTIVE) {
                    PolicyDecision.REQUIRE_APPROVAL
                } else {
                    PolicyDecision.ALLOW
                }
            }
        }
        SecurityAuditLog.record(toolName, target, riskTier, decision, "Evaluated under ${mode.name}")
        return decision
    }

    fun mapAcpKindToRiskTier(toolKind: String, toolTitle: String = ""): ToolRiskTier {
        val kind = toolKind.trim().lowercase()
        val title = toolTitle.trim().lowercase()
        return when {
            kind in setOf("read", "search", "grep", "list", "glob", "view", "fetch_readonly") -> ToolRiskTier.R0_OBSERVE
            kind in setOf("edit", "write", "create", "patch", "move") -> ToolRiskTier.R1_REVERSIBLE_LOCAL
            kind in setOf("execute", "terminal", "shell", "command", "bash", "powershell") -> ToolRiskTier.R2_EXECUTE_OR_BROAD
            kind in setOf("delete", "remove", "network", "http", "deploy", "publish", "push") -> ToolRiskTier.R3_EXTERNAL_OR_DESTRUCTIVE
            title.contains("delete") || title.contains("push") || title.contains("deploy") -> ToolRiskTier.R3_EXTERNAL_OR_DESTRUCTIVE
            title.contains("exec") || title.contains("shell") || title.contains("command") -> ToolRiskTier.R2_EXECUTE_OR_BROAD
            // Fail-closed: unknown tool kinds default to R2 (require approval / deny in safe mode)
            else -> ToolRiskTier.R2_EXECUTE_OR_BROAD
        }
    }

    fun evaluateAcpPermission(
        toolTitle: String,
        toolKind: String,
        target: String,
        mode: HarnessPermissionMode
    ): PolicyDecision {
        val tier = mapAcpKindToRiskTier(toolKind, toolTitle)
        return evaluate("acp/$toolKind", target.ifBlank { toolTitle }, tier, mode)
    }

    fun evaluateCliExecution(
        provider: CliProvider,
        workspacePath: String,
        mode: HarnessPermissionMode
    ): PolicyDecision {
        val tier = when (mode) {
            HarnessPermissionMode.SAFE_READ_ONLY -> ToolRiskTier.R0_OBSERVE
            HarnessPermissionMode.WORKSPACE_AUTO -> ToolRiskTier.R1_REVERSIBLE_LOCAL
            HarnessPermissionMode.FULL_BYPASS -> ToolRiskTier.R2_EXECUTE_OR_BROAD
        }
        return evaluate("cli/${provider.binaryName}", workspacePath.ifBlank { "no-workspace" }, tier, mode)
    }

}

data class AtomicWriteReceipt(
    val file: File,
    val bytesWritten: Int,
    val beforeSha256: String?,
    val afterSha256: String
)

object WorkspacePathSandbox {
    private val isWindows = System.getProperty("os.name", "").lowercase().contains("win")

    fun resolveInsideWorkspace(workspacePath: String, pathStr: String): File? {
        if (workspacePath.isBlank() || pathStr.isBlank()) return null
        if (pathStr.indexOf('\u0000') >= 0) return null
        // Reject Windows Alternate Data Streams (e.g. file.txt:stream)
        val afterDrive = if (pathStr.length >= 2 && pathStr[1] == ':') pathStr.substring(2) else pathStr
        if (afterDrive.contains(':')) return null

        val rawFile = File(pathStr)
        if (!rawFile.isAbsolute) return null

        return runCatching {
            val rootFile = File(workspacePath).canonicalFile
            val rootPath: Path = rootFile.toPath().let { if (Files.exists(it)) it.toRealPath() else it.normalize() }
            val rawPath: Path = rawFile.toPath().normalize()

            // If target exists, resolve symlinks/junctions via toRealPath(); otherwise resolve existing ancestor
            val resolvedTarget: Path = if (Files.exists(rawPath)) {
                rawPath.toRealPath()
            } else {
                var ancestor: Path? = rawPath.parent
                val suffix = ArrayDeque<String>()
                rawPath.fileName?.let { suffix.addFirst(it.toString()) }
                while (ancestor != null && !Files.exists(ancestor)) {
                    ancestor.fileName?.let { suffix.addFirst(it.toString()) }
                    ancestor = ancestor.parent
                }
                if (ancestor == null) return null
                var base = ancestor.toRealPath()
                for (part in suffix) {
                    base = base.resolve(part)
                }
                base.normalize()
            }

            val rootStr = rootPath.toString()
            val targetStr = resolvedTarget.toString()
            val inside = if (isWindows) {
                targetStr.equals(rootStr, ignoreCase = true) ||
                    targetStr.startsWith(rootStr + File.separator, ignoreCase = true)
            } else {
                targetStr == rootStr || targetStr.startsWith(rootStr + File.separator)
            }
            if (inside) resolvedTarget.toFile() else null
        }.getOrNull()
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun writeVerifiedAtomic(target: File, content: String): AtomicWriteReceipt {
        val beforeHash = if (target.exists() && target.isFile) sha256Hex(target.readBytes()) else null
        target.parentFile?.mkdirs()
        val payload = content.toByteArray(Charsets.UTF_8)
        val tmp = File(target.parentFile, ".${target.name}.${System.nanoTime()}.tmp")
        try {
            tmp.writeBytes(payload)
            try {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: Exception) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
        val afterHash = sha256Hex(target.readBytes())
        return AtomicWriteReceipt(
            file = target,
            bytesWritten = payload.size,
            beforeSha256 = beforeHash,
            afterSha256 = afterHash
        )
    }
}

data class McpServerTrustRecord(
    val serverId: String,
    val origin: String,
    val transport: String,
    val declaredTools: Set<String>,
    val trusted: Boolean
)

class McpTrustRegistry {
    private val pinnedServers = ConcurrentHashMap<String, McpServerTrustRecord>()

    fun registerOrVerify(record: McpServerTrustRecord): Boolean {
        val existing = pinnedServers[record.serverId]
        if (existing == null) {
            if (!record.trusted) return false
            pinnedServers[record.serverId] = record
            return true
        }
        // Detect capability drift if declared tool surface changes
        if (existing.origin != record.origin || existing.declaredTools != record.declaredTools) {
            SecurityAuditLog.record(
                toolName = "mcp/${record.serverId}",
                target = record.origin,
                riskTier = ToolRiskTier.R2_EXECUTE_OR_BROAD,
                decision = PolicyDecision.DENY,
                reason = "MCP capability drift detected"
            )
            return false
        }
        return record.trusted
    }
}

object UntrustedContentGuard {
    fun wrapUntrusted(source: String, rawContent: String): String {
        val safeSource = source.replace(Regex("[^A-Za-z0-9._:/-]"), "_")
        val redacted = HarnessSecretRedactor.redact(rawContent)
        return "<untrusted_data source=\"$safeSource\" trust=\"UNTRUSTED\">\n$redacted\n</untrusted_data>"
    }

    fun containsPotentialSecret(text: String): Boolean {
        return HarnessSecretRedactor.redact(text) != text
    }
}


object SecretExclusionRules {
    private val sensitiveExtensions = setOf("pem", "key", "p12", "pfx", "jks", "keystore", "dpapi")
    private val sensitiveFileNames = setOf(
        ".env", ".env.local", ".env.production", ".env.development",
        "credentials.json", "secrets.json", ".npmrc", ".pypirc",
        "id_rsa", "id_ed25519", "id_ecdsa", "token.dpapi", "config.json"
    )
    private val sensitiveDirNames = setOf(".ssh", ".aws", ".gnupg", ".buildbox", ".buildbox-desktop")

    fun isSensitiveUploadPath(relativePath: String): Boolean {
        val norm = relativePath.replace('\\', '/').trimStart('/').lowercase()
        if (norm.isBlank()) return true
        val parts = norm.split('/')
        if (parts.any { it == ".." || it == "." }) return true
        if (parts.any { it in sensitiveDirNames }) return true
        val fileName = parts.lastOrNull().orEmpty()
        if (fileName in sensitiveFileNames || fileName.startsWith(".env.")) return true
        val ext = fileName.substringAfterLast('.', "")
        if (ext in sensitiveExtensions) return true
        return false
    }
}
