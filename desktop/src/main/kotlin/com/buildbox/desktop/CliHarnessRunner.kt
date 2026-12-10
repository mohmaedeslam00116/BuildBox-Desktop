package com.buildbox.desktop

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

sealed class HarnessStreamEvent {
    data class SessionStarted(val cliSessionId: String) : HarnessStreamEvent()
    data class TransportChanged(val mode: HarnessTransportMode) : HarnessStreamEvent()
    data class ThoughtDelta(val text: String) : HarnessStreamEvent()
    data class TextDelta(val text: String, val isReplace: Boolean = false) : HarnessStreamEvent()
    data class ToolStarted(val callId: String, val toolName: String, val detail: String) : HarnessStreamEvent()
    data class ToolFinished(val callId: String, val outputPreview: String, val success: Boolean) : HarnessStreamEvent()
    data class UsageReported(val summary: String) : HarnessStreamEvent()
    data class ErrorNotice(val message: String) : HarnessStreamEvent()
}

object CliHarnessRunner {

    private val isWindows: Boolean
        get() = System.getProperty("os.name").orEmpty().contains("win", ignoreCase = true)

    fun customPathFor(provider: CliProvider, config: DesktopConfig): String {
        return when (provider) {
            CliProvider.ANTIGRAVITY -> config.agyExecutablePath.trim()
            CliProvider.CODEX -> config.codexExecutablePath.trim()
            CliProvider.OPENCODE -> config.opencodeExecutablePath.trim()
        }
    }

    suspend fun detectAllClis(config: DesktopConfig): Map<CliProvider, CliStatus> = withContext(Dispatchers.IO) {
        CliProvider.entries.associateWith { provider ->
            detectCliStatus(provider, customPathFor(provider, config))
        }
    }

    suspend fun detectCliStatus(provider: CliProvider, customPath: String = ""): CliStatus = withContext(Dispatchers.IO) {
        val resolved = resolveExecutable(provider.binaryName, customPath)
        if (resolved == null) {
            return@withContext CliStatus(
                provider = provider,
                isInstalled = false,
                resolvedPath = "",
                version = "",
                models = provider.suggestedModels,
                error = "لم يتم العثور على ${provider.binaryName} في النظام."
            )
        }

        val versionOutput = runQuickCommand(resolved, listOf("--version"), timeoutSeconds = 5)
        val versionLine = versionOutput
            ?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.isNotBlank() }
            ?.take(60)
            ?: "متصل"

        val discoveredModels = when (provider) {
            CliProvider.ANTIGRAVITY, CliProvider.OPENCODE -> {
                val rawModels = runQuickCommand(resolved, listOf("models"), timeoutSeconds = 6)
                parseModelsList(rawModels, provider.suggestedModels)
            }
            CliProvider.CODEX -> provider.suggestedModels
        }

        val acpCmdPath = when (provider) {
            CliProvider.ANTIGRAVITY, CliProvider.OPENCODE -> resolved
            CliProvider.CODEX -> resolveExecutable("codex-acp") ?: ""
        }
        val hasAcp = when (provider) {
            CliProvider.ANTIGRAVITY, CliProvider.OPENCODE -> true
            CliProvider.CODEX -> acpCmdPath.isNotBlank()
        }

        CliStatus(
            provider = provider,
            isInstalled = true,
            resolvedPath = resolved,
            acpCommandPath = acpCmdPath,
            hasAcpSupport = hasAcp,
            version = versionLine,
            models = discoveredModels
        )
    }

    fun resolveExecutable(binaryName: String, customPath: String = ""): String? {
        if (customPath.isNotBlank()) {
            val f = File(customPath.trim().trim('"'))
            if (f.exists() && f.isFile) return f.absolutePath
        }

        // 1. Try PATH lookup via where.exe (Windows) or which (Unix)
        val lookupCmd = if (isWindows) listOf("where.exe", binaryName) else listOf("which", binaryName)
        try {
            val proc = ProcessBuilder(lookupCmd).redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
            if (proc.waitFor(3, TimeUnit.SECONDS) && proc.exitValue() == 0) {
                val candidates = out.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
                val preferred = if (isWindows) {
                    candidates.firstOrNull { it.endsWith(".exe", true) }
                        ?: candidates.firstOrNull { it.endsWith(".cmd", true) }
                        ?: candidates.firstOrNull { it.endsWith(".bat", true) }
                        ?: candidates.firstOrNull()
                } else {
                    candidates.firstOrNull()
                }
                if (!preferred.isNullOrBlank() && File(preferred).exists()) return preferred
            }
        } catch (_: Exception) {
        }

        // 2. Probe common Windows / User installation directories
        val home = System.getProperty("user.home").orEmpty()
        val appData = System.getenv("APPDATA").orEmpty()
        val localAppData = System.getenv("LOCALAPPDATA").orEmpty()
        val probeFiles = mutableListOf<String>()
        if (isWindows) {
            if (appData.isNotBlank()) {
                probeFiles += "$appData\\npm\\$binaryName.cmd"
                probeFiles += "$appData\\npm\\$binaryName.exe"
            }
            if (localAppData.isNotBlank()) {
                probeFiles += "$localAppData\\Programs\\$binaryName\\$binaryName.exe"
                probeFiles += "$localAppData\\$binaryName\\$binaryName.exe"
                probeFiles += "$localAppData\\Microsoft\\WinGet\\Links\\$binaryName.exe"
            }
            if (home.isNotBlank()) {
                probeFiles += "$home\\.antigravity\\bin\\$binaryName.exe"
                probeFiles += "$home\\.opencode\\bin\\$binaryName.exe"
                probeFiles += "$home\\.codex\\bin\\$binaryName.exe"
                probeFiles += "$home\\.local\\bin\\$binaryName.exe"
                probeFiles += "$home\\scoop\\shims\\$binaryName.exe"
                probeFiles += "$home\\scoop\\shims\\$binaryName.cmd"
            }
        } else if (home.isNotBlank()) {
            probeFiles += "$home/.local/bin/$binaryName"
            probeFiles += "/usr/local/bin/$binaryName"
            probeFiles += "/opt/homebrew/bin/$binaryName"
        }

        return probeFiles.firstOrNull { File(it).exists() }
    }

    private fun wrapCommandForPlatform(executablePath: String, args: List<String>): List<String> {
        val needsCmdWrapper = isWindows && (
            executablePath.endsWith(".cmd", ignoreCase = true) ||
                executablePath.endsWith(".bat", ignoreCase = true)
            )
        return if (needsCmdWrapper) {
            listOf("cmd.exe", "/c", executablePath) + args
        } else {
            listOf(executablePath) + args
        }
    }

    fun buildAcpLaunchCommand(
        provider: CliProvider,
        executablePath: String,
        acpCommandPath: String,
        workspacePath: String
    ): List<String>? {
        return when (provider) {
            CliProvider.ANTIGRAVITY -> wrapCommandForPlatform(executablePath, listOf("acp"))
            CliProvider.OPENCODE -> {
                val args = mutableListOf("acp")
                if (workspacePath.isNotBlank() && File(workspacePath).isDirectory) {
                    args += "--cwd"
                    args += workspacePath
                }
                wrapCommandForPlatform(executablePath, args)
            }
            CliProvider.CODEX -> {
                val adapter = acpCommandPath.takeIf { it.isNotBlank() } ?: resolveExecutable("codex-acp")
                if (!adapter.isNullOrBlank()) {
                    wrapCommandForPlatform(adapter, emptyList())
                } else {
                    null
                }
            }
        }
    }

    private fun destroyProcessTree(proc: Process) {
        runCatching { proc.descendants().forEach { it.destroyForcibly() } }
        runCatching { proc.destroyForcibly() }
    }

    private fun runQuickCommand(executablePath: String, args: List<String>, timeoutSeconds: Long): String? {
        var proc: Process? = null
        return try {
            val cmd = wrapCommandForPlatform(executablePath, args)
            val pb = ProcessBuilder(cmd).redirectErrorStream(true)
            pb.environment()["NO_COLOR"] = "1"
            pb.environment()["FORCE_COLOR"] = "0"
            proc = pb.start()
            val outBuilder = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    proc.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        val buf = CharArray(4096)
                        while (outBuilder.length < 256 * 1024) {
                            val n = reader.read(buf)
                            if (n <= 0) break
                            val remaining = (256 * 1024) - outBuilder.length
                            outBuilder.append(buf, 0, minOf(n, remaining))
                        }
                    }
                }
            }.apply {
                isDaemon = true
                start()
            }
            val finished = proc.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                destroyProcessTree(proc)
                readerThread.join(500)
                null
            } else {
                readerThread.join(1000)
                outBuilder.toString()
            }
        } catch (_: Exception) {
            proc?.let(::destroyProcessTree)
            null
        }
    }

    private fun parseModelsList(raw: String?, fallback: List<String>): List<String> {
        if (raw.isNullOrBlank()) return fallback
        val extracted = raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("Available", true) && !it.contains(" ") }
            .distinct()
            .take(15)
            .toList()
        return if (extracted.isNotEmpty()) (listOf("auto") + extracted).distinct() else fallback
    }

    fun buildInvocationArgs(
        provider: CliProvider,
        prompt: String,
        model: String,
        permissionMode: HarnessPermissionMode,
        workspacePath: String,
        continueSession: Boolean,
        cliSessionId: String?
    ): List<String> {
        val args = mutableListOf<String>()
        val cleanModel = model.trim()
        val hasCustomModel = cleanModel.isNotBlank() && !cleanModel.equals("auto", ignoreCase = true)

        when (provider) {
            CliProvider.ANTIGRAVITY -> {
                args += "-p"
                args += prompt
                args += "--output-format"
                args += "stream-json"
                if (continueSession) {
                    if (!cliSessionId.isNullOrBlank()) {
                        args += "--conversation"
                        args += cliSessionId
                    } else {
                        args += "--continue"
                    }
                }
                if (hasCustomModel) {
                    args += "--model"
                    args += cleanModel
                }
                if (workspacePath.isNotBlank() && File(workspacePath).isDirectory) {
                    args += "--add-dir"
                    args += workspacePath
                }
                when (permissionMode) {
                    HarnessPermissionMode.SAFE_READ_ONLY -> {
                        args += "--mode"
                        args += "plan"
                    }
                    HarnessPermissionMode.WORKSPACE_AUTO -> {
                        args += "--mode"
                        args += "auto"
                    }
                    HarnessPermissionMode.FULL_BYPASS -> {
                        args += "--dangerously-skip-permissions"
                    }
                }
            }

            CliProvider.CODEX -> {
                if (continueSession) {
                    args += "exec"
                    args += "resume"
                    if (!cliSessionId.isNullOrBlank()) {
                        args += cliSessionId
                    } else {
                        args += "--last"
                    }
                    args += "--json"
                    args += "--skip-git-repo-check"
                    if (hasCustomModel) {
                        args += "-m"
                        args += cleanModel
                    }
                    when (permissionMode) {
                        HarnessPermissionMode.SAFE_READ_ONLY -> {
                            args += "--sandbox"
                            args += "read-only"
                        }
                        HarnessPermissionMode.WORKSPACE_AUTO -> {
                            args += "--sandbox"
                            args += "workspace-write"
                            args += "-a"
                            args += "never"
                        }
                        HarnessPermissionMode.FULL_BYPASS -> {
                            args += "--dangerously-bypass-approvals-and-sandbox"
                        }
                    }
                    args += prompt
                } else {
                    args += "exec"
                    args += "--json"
                    args += "--skip-git-repo-check"
                    if (workspacePath.isNotBlank() && File(workspacePath).isDirectory) {
                        args += "-C"
                        args += workspacePath
                    }
                    if (hasCustomModel) {
                        args += "-m"
                        args += cleanModel
                    }
                    when (permissionMode) {
                        HarnessPermissionMode.SAFE_READ_ONLY -> {
                            args += "--sandbox"
                            args += "read-only"
                        }
                        HarnessPermissionMode.WORKSPACE_AUTO -> {
                            args += "--sandbox"
                            args += "workspace-write"
                            args += "-a"
                            args += "never"
                        }
                        HarnessPermissionMode.FULL_BYPASS -> {
                            args += "--dangerously-bypass-approvals-and-sandbox"
                        }
                    }
                    args += prompt
                }
            }

            CliProvider.OPENCODE -> {
                args += "run"
                args += "--format"
                args += "json"
                if (continueSession) {
                    if (!cliSessionId.isNullOrBlank()) {
                        args += "--session"
                        args += cliSessionId
                    } else {
                        args += "--continue"
                    }
                }
                if (hasCustomModel) {
                    args += "-m"
                    args += cleanModel
                }
                if (permissionMode != HarnessPermissionMode.SAFE_READ_ONLY) {
                    args += "--auto"
                }
                args += prompt
            }
        }
        return args
    }

    suspend fun runPromptStreaming(
        provider: CliProvider,
        executablePath: String,
        prompt: String,
        model: String,
        permissionMode: HarnessPermissionMode,
        workspacePath: String,
        continueSession: Boolean,
        cliSessionId: String?,
        timeoutMs: Long = 900_000L,
        onProcessStarted: (Process) -> Unit,
        onEvent: (HarnessStreamEvent) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        var process: Process? = null
        try {
            val args = buildInvocationArgs(
                provider = provider,
                prompt = prompt,
                model = model,
                permissionMode = permissionMode,
                workspacePath = workspacePath,
                continueSession = continueSession,
                cliSessionId = cliSessionId
            )
            val fullCommand = wrapCommandForPlatform(executablePath, args)
            val pb = ProcessBuilder(fullCommand).redirectErrorStream(true)
            if (workspacePath.isNotBlank()) {
                val dir = File(workspacePath)
                if (dir.exists() && dir.isDirectory) {
                    pb.directory(dir)
                }
            }
            pb.environment()["NO_COLOR"] = "1"
            pb.environment()["FORCE_COLOR"] = "0"
            pb.environment()["PYTHONIOENCODING"] = "utf-8"

            val startedProc = pb.start()
            process = startedProc
            onProcessStarted(startedProc)

            val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs.coerceAtLeast(10_000L))
            val ansiRegex = Regex("\u001B\\[[;\\d]*[ -/]*[@-~]")
            var timedOut = false
            val readerThread = Thread {
                runCatching {
                    BufferedReader(InputStreamReader(startedProc.inputStream, Charsets.UTF_8)).use { reader ->
                        while (!Thread.currentThread().isInterrupted) {
                            val rawLine = reader.readLine() ?: break
                            if (rawLine.length > 512 * 1024) {
                                onEvent(HarnessStreamEvent.ErrorNotice("تم اقتصاص سطر مخرجات ضخم يتجاوز 512 KB."))
                                continue
                            }
                            val line = ansiRegex.replace(rawLine, "").trimEnd()
                            if (line.isBlank()) continue
                            parseNdjsonOrTextLine(provider, line, onEvent)
                        }
                    }
                }
            }.apply {
                isDaemon = true
                start()
            }

            while (startedProc.isAlive) {
                val remainingMs = TimeUnit.NANOSECONDS.toMillis(deadlineNs - System.nanoTime())
                if (remainingMs <= 0L) {
                    timedOut = true
                    destroyProcessTree(startedProc)
                    break
                }
                startedProc.waitFor(minOf(remainingMs, 250L), TimeUnit.MILLISECONDS)
            }
            readerThread.join(1500)
            if (timedOut) {
                onEvent(HarnessStreamEvent.ErrorNotice("انتهت مهلة تنفيذ ${provider.shortLabel} وتم إنهاء شجرة العمليات."))
                return@withContext Result.failure(IllegalStateException("CLI execution timed out after ${timeoutMs / 1000}s"))
            }

            val exitCode = startedProc.exitValue()
            if (exitCode != 0) {
                onEvent(HarnessStreamEvent.ErrorNotice("انتهى تنفيذ ${provider.shortLabel} برمز خروج $exitCode"))
            }
            Result.success(exitCode)
        } catch (ce: CancellationException) {
            process?.let(::destroyProcessTree)
            throw ce
        } catch (t: Throwable) {
            process?.let(::destroyProcessTree)
            Result.failure(t)
        }
    }

    private fun parseNdjsonOrTextLine(
        provider: CliProvider,
        line: String,
        onEvent: (HarnessStreamEvent) -> Unit
    ) {
        val trimmed = line.trim()
        if (!trimmed.startsWith("{")) {
            onEvent(HarnessStreamEvent.TextDelta(line + "\n"))
            return
        }

        val obj = try {
            JSONObject(trimmed)
        } catch (_: Exception) {
            onEvent(HarnessStreamEvent.TextDelta(line + "\n"))
            return
        }

        // Capture session / thread ID across all CLIs
        val discoveredSessionId = obj.optString("session_id", "")
            .ifBlank { obj.optString("thread_id", "") }
            .ifBlank { obj.optString("conversation_id", "") }
            .ifBlank { obj.optString("sessionID", "") }
        if (discoveredSessionId.isNotBlank()) {
            onEvent(HarnessStreamEvent.SessionStarted(discoveredSessionId))
        }

        val type = obj.optString("type", "").lowercase()
        when (type) {
            // --- Codex CLI events ---
            "thread.started" -> {
                val tid = obj.optString("thread_id", "")
                if (tid.isNotBlank()) onEvent(HarnessStreamEvent.SessionStarted(tid))
            }

            "item.started", "item.updated", "item.completed" -> {
                val item = obj.optJSONObject("item") ?: return
                val itemType = item.optString("type", "").lowercase()
                val itemId = item.optString("id", System.nanoTime().toString())
                when (itemType) {
                    "agent_message", "message", "assistant_message" -> {
                        val txt = extractTextFromFlexibleField(item)
                        if (txt.isNotBlank()) {
                            onEvent(HarnessStreamEvent.TextDelta(txt + if (type == "item.completed") "\n" else "", isReplace = false))
                        }
                    }
                    "reasoning" -> {
                        val txt = extractTextFromFlexibleField(item)
                        if (txt.isNotBlank() && type == "item.completed") {
                            onEvent(HarnessStreamEvent.ToolStarted(itemId, "Reasoning", txt.take(120)))
                            onEvent(HarnessStreamEvent.ToolFinished(itemId, txt, true))
                        }
                    }
                    "command_execution" -> {
                        val cmd = item.optString("command", "shell")
                        val out = item.optString("aggregated_output", item.optString("output", ""))
                        val exit = item.optInt("exit_code", 0)
                        if (type == "item.started") {
                            onEvent(HarnessStreamEvent.ToolStarted(itemId, "Command", cmd))
                        } else if (type == "item.completed") {
                            onEvent(HarnessStreamEvent.ToolFinished(itemId, out.take(1600), exit == 0))
                        }
                    }
                    "file_change" -> {
                        val changes = item.optJSONArray("changes")
                        val summary = if (changes != null) {
                            (0 until changes.length()).mapNotNull { idx ->
                                val c = changes.optJSONObject(idx) ?: return@mapNotNull null
                                "${c.optString("kind", "edit")}: ${c.optString("path", "")}"
                            }.joinToString("\n")
                        } else {
                            item.optString("path", "file modified")
                        }
                        if (type == "item.started") {
                            onEvent(HarnessStreamEvent.ToolStarted(itemId, "File Edit", summary.lineSequence().firstOrNull().orEmpty()))
                        } else if (type == "item.completed") {
                            onEvent(HarnessStreamEvent.ToolFinished(itemId, summary, true))
                        }
                    }
                    "mcp_tool_call" -> {
                        val tool = item.optString("tool", "mcp_tool")
                        if (type == "item.started") {
                            onEvent(HarnessStreamEvent.ToolStarted(itemId, tool, item.optString("server", "")))
                        } else if (type == "item.completed") {
                            onEvent(HarnessStreamEvent.ToolFinished(itemId, item.optString("result", "").take(1200), item.optString("error", "").isBlank()))
                        }
                    }
                }
            }

            "turn.completed" -> {
                val usage = obj.optJSONObject("usage")
                if (usage != null) {
                    val inTok = usage.optInt("input_tokens", 0)
                    val outTok = usage.optInt("output_tokens", 0)
                    if (inTok > 0 || outTok > 0) {
                        onEvent(HarnessStreamEvent.UsageReported("in: $inTok · out: $outTok tokens"))
                    }
                }
            }

            // --- Antigravity CLI / Claude-style stream-json & OpenCode JSON ---
            "assistant", "message", "text" -> {
                val txt = extractTextFromFlexibleField(obj)
                if (txt.isNotBlank()) {
                    onEvent(HarnessStreamEvent.TextDelta(txt + if (!txt.endsWith("\n")) "\n" else ""))
                }
                val part = obj.optJSONObject("part")
                if (part != null) {
                    val pText = extractTextFromFlexibleField(part)
                    if (pText.isNotBlank()) onEvent(HarnessStreamEvent.TextDelta(pText + "\n"))
                }
            }

            "content_block_delta", "text_delta", "delta" -> {
                val deltaObj = obj.optJSONObject("delta")
                val txt = deltaObj?.optString("text", "")
                    ?: obj.optString("text", obj.optString("delta", ""))
                if (txt.isNotBlank()) {
                    onEvent(HarnessStreamEvent.TextDelta(txt))
                }
            }

            "tool_use", "tool_call", "function_call" -> {
                val callId = obj.optString("id", obj.optString("call_id", System.nanoTime().toString()))
                val name = obj.optString("name", obj.optString("tool", "Tool"))
                val input = obj.opt("input")?.toString() ?: obj.optString("arguments", "")
                onEvent(HarnessStreamEvent.ToolStarted(callId, name, input.take(240)))
            }

            "tool_result" -> {
                val callId = obj.optString("tool_use_id", obj.optString("id", ""))
                val isErr = obj.optBoolean("is_error", false)
                val content = extractTextFromFlexibleField(obj).ifBlank { obj.optString("output", "") }
                if (callId.isNotBlank()) {
                    onEvent(HarnessStreamEvent.ToolFinished(callId, content.take(1600), !isErr))
                }
            }

            "result" -> {
                val resText = obj.optString("result", "")
                if (resText.isNotBlank()) {
                    onEvent(HarnessStreamEvent.TextDelta(resText + "\n", isReplace = false))
                }
                val usage = obj.optJSONObject("usage")
                if (usage != null) {
                    val inTok = usage.optInt("input_tokens", 0)
                    val outTok = usage.optInt("output_tokens", 0)
                    if (inTok > 0 || outTok > 0) {
                        onEvent(HarnessStreamEvent.UsageReported("in: $inTok · out: $outTok tokens"))
                    }
                }
            }

            "error" -> {
                val errMsg = obj.optJSONObject("error")?.optString("message", "")
                    ?.ifBlank { obj.optString("message", obj.toString()) }
                    ?: obj.optString("message", trimmed)
                onEvent(HarnessStreamEvent.ErrorNotice(HarnessSecretRedactor.redact(errMsg)))
            }

            else -> {
                // Fallback: extract any top-level text/part.text if unknown event type carries text
                val part = obj.optJSONObject("part")
                val partType = part?.optString("type", "")?.lowercase().orEmpty()
                if (part != null && (partType == "tool" || partType == "tool-invocation")) {
                    val callId = part.optString("callID", part.optString("id", System.nanoTime().toString()))
                    val toolName = part.optString("tool", "Tool")
                    val state = part.optJSONObject("state")
                    val status = state?.optString("status", "")?.lowercase().orEmpty()
                    if (status == "completed" || status == "error") {
                        val out = state?.optString("output", state.optString("error", "")) ?: ""
                        onEvent(HarnessStreamEvent.ToolFinished(callId, out.take(1600), status == "completed"))
                    } else {
                        onEvent(HarnessStreamEvent.ToolStarted(callId, toolName, state?.opt("input")?.toString()?.take(200).orEmpty()))
                    }
                } else {
                    val fallbackText = extractTextFromFlexibleField(obj)
                    if (fallbackText.isNotBlank()) {
                        onEvent(HarnessStreamEvent.TextDelta(fallbackText + "\n"))
                    }
                }
            }
        }
    }

    private fun extractTextFromFlexibleField(obj: JSONObject): String {
        val direct = obj.optString("text", "")
        if (direct.isNotBlank()) return direct

        val msg = obj.optJSONObject("message")
        if (msg != null) {
            val fromMsg = extractTextFromFlexibleField(msg)
            if (fromMsg.isNotBlank()) return fromMsg
        }

        val contentAny = obj.opt("content")
        return when (contentAny) {
            is String -> contentAny
            is JSONArray -> {
                (0 until contentAny.length()).mapNotNull { idx ->
                    val el = contentAny.optJSONObject(idx) ?: return@mapNotNull null
                    if (el.optString("type", "") == "text" || el.has("text")) {
                        el.optString("text", "").takeIf { it.isNotBlank() }
                    } else null
                }.joinToString("")
            }
            else -> ""
        }
    }
}
