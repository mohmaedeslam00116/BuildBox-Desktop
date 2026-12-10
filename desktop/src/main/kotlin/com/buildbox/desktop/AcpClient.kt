package com.buildbox.desktop

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Persistent JSON-RPC 2.0 over stdio (NDJSON) client implementing the
 * Agent Client Protocol (ACP v1) specification:
 * - initialize -> session/new (or session/load) -> session/prompt
 * - session/update notifications (agent_message_chunk, agent_thought_chunk, tool_call, tool_call_update, usage_update)
 * - session/request_permission bidirectional interactive approval
 * - fs/read_text_file & fs/write_text_file strictly sandboxed to workspacePath
 * - session/cancel graceful interruption
 */
class AcpClient(
    val provider: CliProvider,
    private val launchCommand: List<String>,
    private val workspacePath: String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nextId = AtomicInteger(1)
    private val pendingRpc = ConcurrentHashMap<Int, CompletableDeferred<JSONObject>>()
    private val pendingPermissions = ConcurrentHashMap<String, CompletableDeferred<String?>>()
    private val writeLock = Any()

    private var process: Process? = null
    private var writer: BufferedWriter? = null

    @Volatile
    var isAlive: Boolean = false
        private set

    @Volatile
    var currentAcpSessionId: String? = null
        private set

    @Volatile
    var supportsLoadSession: Boolean = false
        private set

    @Volatile
    var supportsSetMode: Boolean = false
        private set

    @Volatile
    var availableModes: List<String> = emptyList()
        private set

    @Volatile
    var permissionMode: HarnessPermissionMode = HarnessPermissionMode.WORKSPACE_AUTO

    @Volatile
    var onStreamEvent: ((HarnessStreamEvent) -> Unit)? = null

    @Volatile
    var onPermissionRequested: ((PendingPermissionRequest) -> Unit)? = null

    suspend fun ensureConnected(): Result<Unit> = withContext(Dispatchers.IO) {
        if (isAlive && process?.isAlive == true) {
            return@withContext Result.success(Unit)
        }
        runCatching {
            val pb = ProcessBuilder(launchCommand).redirectErrorStream(false)
            val wsDir = workspacePath.takeIf { it.isNotBlank() }?.let(::File)
            if (wsDir != null && wsDir.exists() && wsDir.isDirectory) {
                pb.directory(wsDir)
            }
            pb.environment()["NO_COLOR"] = "1"
            pb.environment()["FORCE_COLOR"] = "0"
            pb.environment()["PYTHONIOENCODING"] = "utf-8"

            val proc = pb.start()
            process = proc
            writer = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
            isAlive = true

            // Drain stderr so subprocess never blocks on pipe buffer
            scope.launch {
                try {
                    BufferedReader(InputStreamReader(proc.errorStream, Charsets.UTF_8)).use { errReader ->
                        while (true) {
                            val line = errReader.readLine() ?: break
                            val trimmed = line.trim()
                            if (trimmed.contains("error", ignoreCase = true) || trimmed.contains("fatal", ignoreCase = true)) {
                                onStreamEvent?.invoke(HarnessStreamEvent.ErrorNotice(HarnessSecretRedactor.redact(trimmed).take(400)))
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }

            // Read stdout NDJSON frames
            scope.launch {
                try {
                    BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.length > 512 * 1024) {
                                onStreamEvent?.invoke(HarnessStreamEvent.ErrorNotice("تم تجاهل إطار ACP ضخم يتجاوز 512 KB."))
                                continue
                            }
                            val trimmed = line.trim()
                            if (!trimmed.startsWith("{")) continue
                            handleIncomingFrame(trimmed)
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    isAlive = false
                    failAllPending("انتهى اتصال ACP مع ${provider.shortLabel}.")
                }
            }

            val initParams = JSONObject().apply {
                put("protocolVersion", 1)
                put("clientInfo", JSONObject().apply {
                    put("name", "BuildBox-Desktop")
                    put("version", BuildDesktopConfig.APP_VERSION)
                })
                put("clientCapabilities", JSONObject().apply {
                    put("fs", JSONObject().apply {
                        put("readTextFile", true)
                        put("writeTextFile", true)
                    })
                    put("terminal", false)
                })
            }
            val initResp = sendRequest("initialize", initParams, timeoutMs = 15_000L)
            val resultObj = initResp.optJSONObject("result") ?: JSONObject()
            val caps = resultObj.optJSONObject("agentCapabilities") ?: JSONObject()
            supportsLoadSession = caps.optBoolean("loadSession", false) ||
                caps.optJSONObject("sessions")?.optBoolean("load", false) == true
            supportsSetMode = caps.optBoolean("setMode", false) ||
                caps.optJSONObject("sessions")?.optBoolean("setMode", false) == true
        }.onFailure { err ->
            close()
            if (err is CancellationException) throw err
        }
    }

    suspend fun ensureSession(savedSessionId: String?): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = currentAcpSessionId
            if (!existing.isNullOrBlank()) return@runCatching existing

            val absCwd = workspacePath.takeIf { it.isNotBlank() }?.let { File(it).absolutePath }
                ?: System.getProperty("user.home").orEmpty()

            if (!savedSessionId.isNullOrBlank() && supportsLoadSession) {
                val loadParams = JSONObject().apply {
                    put("sessionId", savedSessionId)
                    put("cwd", absCwd)
                    put("mcpServers", JSONArray())
                }
                val loadRes = runCatching { sendRequest("session/load", loadParams, timeoutMs = 15_000L) }.getOrNull()
                val loadedId = loadRes?.optJSONObject("result")?.optString("sessionId", "").orEmpty()
                if (loadedId.isNotBlank() || loadRes?.has("result") == true) {
                    val sid = loadedId.ifBlank { savedSessionId }
                    currentAcpSessionId = sid
                    return@runCatching sid
                }
            }

            val newParams = JSONObject().apply {
                put("cwd", absCwd)
                put("mcpServers", JSONArray())
            }
            val resp = sendRequest("session/new", newParams, timeoutMs = 20_000L)
            val sid = resp.optJSONObject("result")?.optString("sessionId", "").orEmpty()
            if (sid.isBlank()) {
                val err = resp.optJSONObject("error")?.optString("message", "فشل إنشاء جلسة ACP") ?: "فشل إنشاء جلسة ACP"
                error(err)
            }
            val modesObj = resp.optJSONObject("result")?.optJSONObject("modes")
            val modesArr = modesObj?.optJSONArray("availableModes")
            if (modesArr != null) {
                availableModes = (0 until modesArr.length()).mapNotNull { i ->
                    modesArr.optJSONObject(i)?.optString("id", "")?.takeIf { it.isNotBlank() }
                }
                if (availableModes.isNotEmpty()) supportsSetMode = true
            }
            currentAcpSessionId = sid
            sid
        }
    }

    suspend fun setMode(mode: HarnessPermissionMode): Result<Unit> = withContext(Dispatchers.IO) {
        val sid = currentAcpSessionId ?: return@withContext Result.success(Unit)
        if (!supportsSetMode && availableModes.isEmpty()) {
            return@withContext Result.success(Unit)
        }
        val candidateIds = when (mode) {
            HarnessPermissionMode.SAFE_READ_ONLY -> listOf("plan", "read-only", "safe")
            HarnessPermissionMode.WORKSPACE_AUTO -> listOf("auto", "accept-edits", "default")
            HarnessPermissionMode.FULL_BYPASS -> listOf("bypassPermissions", "yolo", "auto")
        }
        val chosen = availableModes.firstOrNull { m -> candidateIds.any { it.equals(m, ignoreCase = true) } }
            ?: candidateIds.first()
        runCatching {
            sendRequest(
                "session/set_mode",
                JSONObject().apply {
                    put("sessionId", sid)
                    put("modeId", chosen)
                },
                timeoutMs = 5_000L
            )
            Unit
        }
    }

    suspend fun sendPrompt(
        sessionId: String,
        promptText: String,
        model: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (model.isNotBlank() && !model.equals("auto", ignoreCase = true)) {
                runCatching {
                    sendRequest(
                        "session/set_model",
                        JSONObject().apply {
                            put("sessionId", sessionId)
                            put("modelId", model)
                        },
                        timeoutMs = 5_000L
                    )
                }
            }

            val params = JSONObject().apply {
                put("sessionId", sessionId)
                put("prompt", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "text")
                        put("text", promptText)
                    })
                })
            }
            val resp = sendRequest("session/prompt", params, timeoutMs = 600_000L)
            if (resp.has("error")) {
                val msg = resp.optJSONObject("error")?.optString("message", "خطأ ACP") ?: "خطأ ACP"
                error(msg)
            }
            val resObj = resp.optJSONObject("result") ?: JSONObject()
            resObj.optString("stopReason", "end_turn")
        }
    }

    fun resolvePermission(requestId: String, selectedOptionId: String?) {
        pendingPermissions.remove(requestId)?.complete(selectedOptionId)
    }

    fun sendCancel() {
        val sid = currentAcpSessionId ?: return
        runCatching {
            sendJsonLine(JSONObject().apply {
                put("jsonrpc", "2.0")
                put("method", "session/cancel")
                put("params", JSONObject().apply {
                    put("sessionId", sid)
                })
            })
        }
    }

    fun close() {
        isAlive = false
        currentAcpSessionId = null
        failAllPending("تم إغلاق اتصال ACP.")
        pendingPermissions.values.forEach { it.complete(null) }
        pendingPermissions.clear()
        runCatching { writer?.close() }
        writer = null
        runCatching {
            process?.descendants()?.forEach { it.destroyForcibly() }
            process?.destroyForcibly()
        }
        process = null
        runCatching { scope.cancel() }
    }

    private suspend fun sendRequest(method: String, params: JSONObject, timeoutMs: Long): JSONObject {
        val id = nextId.getAndIncrement()
        val deferred = CompletableDeferred<JSONObject>()
        pendingRpc[id] = deferred
        val payload = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", id)
            put("method", method)
            put("params", params)
        }
        sendJsonLine(payload)
        return try {
            withTimeout(timeoutMs) { deferred.await() }
        } catch (t: Throwable) {
            pendingRpc.remove(id)
            throw t
        }
    }

    private fun sendJsonLine(obj: JSONObject) {
        val w = writer ?: error("ACP writer closed")
        synchronized(writeLock) {
            w.write(obj.toString())
            w.newLine()
            w.flush()
        }
    }

    private fun failAllPending(reason: String) {
        val keys = pendingRpc.keys.toList()
        for (k in keys) {
            pendingRpc.remove(k)?.complete(
                JSONObject().apply {
                    put("error", JSONObject().apply {
                        put("code", -32000)
                        put("message", reason)
                    })
                }
            )
        }
    }

    private fun handleIncomingFrame(raw: String) {
        val msg = try {
            JSONObject(raw)
        } catch (_: Exception) {
            return
        }

        val hasId = msg.has("id") && !msg.isNull("id")
        val method = msg.optString("method", "")

        // 1. Response to our outgoing request
        if (hasId && method.isBlank()) {
            val id = msg.optInt("id", -1)
            pendingRpc.remove(id)?.complete(msg)
            return
        }

        // 2. Incoming notification from Agent (e.g. session/update)
        if (!hasId && method == "session/update") {
            handleSessionUpdate(msg.optJSONObject("params") ?: return)
            return
        }

        // 3. Incoming bidirectional request from Agent (requires response!)
        if (hasId && method.isNotBlank()) {
            val reqIdAny = msg.opt("id")
            val params = msg.optJSONObject("params") ?: JSONObject()
            scope.launch {
                when (method) {
                    "session/request_permission" -> handlePermissionRequest(reqIdAny, params)
                    "fs/read_text_file" -> handleReadTextFile(reqIdAny, params)
                    "fs/write_text_file" -> handleWriteTextFile(reqIdAny, params)
                    else -> sendRpcError(reqIdAny, -32601, "Method not supported: $method")
                }
            }
        }
    }

    private fun handleSessionUpdate(params: JSONObject) {
        val update = params.optJSONObject("update") ?: return
        val kind = update.optString("sessionUpdate", update.optString("kind", "")).lowercase()
        when (kind) {
            "agent_message_chunk" -> {
                val txt = extractBlockText(update.opt("content"))
                if (txt.isNotBlank()) {
                    onStreamEvent?.invoke(HarnessStreamEvent.TextDelta(txt))
                }
            }

            "agent_thought_chunk" -> {
                val txt = extractBlockText(update.opt("content"))
                if (txt.isNotBlank()) {
                    onStreamEvent?.invoke(HarnessStreamEvent.ThoughtDelta(txt))
                }
            }

            "tool_call" -> {
                val callId = update.optString("toolCallId", System.nanoTime().toString())
                val title = update.optString("title", update.optString("kind", "Tool"))
                val toolKind = update.optString("kind", "")
                val rawInput = update.opt("rawInput")?.toString()?.take(240).orEmpty()
                val detail = if (toolKind.isNotBlank() && rawInput.isNotBlank()) "[$toolKind] $rawInput" else rawInput.ifBlank { toolKind }
                onStreamEvent?.invoke(HarnessStreamEvent.ToolStarted(callId, title, detail))
                val status = update.optString("status", "").lowercase()
                if (status == "completed" || status == "failed") {
                    val preview = extractToolContentText(update.optJSONArray("content"))
                    onStreamEvent?.invoke(HarnessStreamEvent.ToolFinished(callId, preview.take(1600), status == "completed"))
                }
            }

            "tool_call_update" -> {
                val callId = update.optString("toolCallId", "")
                if (callId.isBlank()) return
                val status = update.optString("status", "").lowercase()
                val title = update.optString("title", "")
                if (title.isNotBlank() && (status == "pending" || status == "in_progress")) {
                    onStreamEvent?.invoke(HarnessStreamEvent.ToolStarted(callId, title, ""))
                }
                if (status == "completed" || status == "failed") {
                    val preview = extractToolContentText(update.optJSONArray("content"))
                    onStreamEvent?.invoke(HarnessStreamEvent.ToolFinished(callId, preview.take(1600), status == "completed"))
                }
            }

            "usage_update" -> {
                val used = update.optInt("used", 0)
                val size = update.optInt("size", 0)
                if (used > 0) {
                    val summary = if (size > 0) "$used / $size tokens" else "$used tokens"
                    onStreamEvent?.invoke(HarnessStreamEvent.UsageReported(summary))
                }
            }
        }
    }

    private suspend fun handlePermissionRequest(reqIdAny: Any?, params: JSONObject) {
        val toolCall = params.optJSONObject("toolCall") ?: JSONObject()
        val toolTitle = toolCall.optString("title", "عملية تتطلب موافقة")
        val toolKind = toolCall.optString("kind", "other")
        val detail = toolCall.opt("rawInput")?.toString()?.take(300).orEmpty()
        val optionsArr = params.optJSONArray("options") ?: JSONArray()
        val options = (0 until optionsArr.length()).mapNotNull { idx ->
            val o = optionsArr.optJSONObject(idx) ?: return@mapNotNull null
            val optId = o.optString("optionId", "").ifBlank { return@mapNotNull null }
            PermissionOption(
                optionId = optId,
                name = o.optString("name", optId),
                kind = o.optString("kind", "")
            )
        }

        // Unified Host Policy Enforcement Point (fail-closed on credential paths, destructive commands, and R3)
        val policyDecision = HarnessPolicyEngine.evaluateAcpPermission(
            toolTitle = toolTitle,
            toolKind = toolKind,
            target = detail.ifBlank { toolTitle },
            mode = permissionMode
        )
        when (policyDecision) {
            PolicyDecision.DENY -> {
                val rejectOpt = options.firstOrNull { it.kind.contains("reject", true) }
                sendPermissionOutcome(reqIdAny, rejectOpt?.optionId)
                onStreamEvent?.invoke(
                    HarnessStreamEvent.ErrorNotice(
                        HarnessSecretRedactor.redact("تم رفض العملية بواسطة سياسة الأمان (${permissionMode.shortTitle}): $toolTitle")
                    )
                )
                return
            }
            PolicyDecision.ALLOW -> {
                val allowOpt = options.firstOrNull { it.kind.contains("allow_always", true) }
                    ?: options.firstOrNull { it.kind.contains("allow", true) }
                    ?: options.firstOrNull()
                sendPermissionOutcome(reqIdAny, allowOpt?.optionId)
                return
            }
            PolicyDecision.REQUIRE_APPROVAL -> Unit
        }

        val reqKey = "perm-${System.nanoTime()}"
        val deferred = CompletableDeferred<String?>()
        pendingPermissions[reqKey] = deferred
        onPermissionRequested?.invoke(
            PendingPermissionRequest(
                requestId = reqKey,
                toolTitle = toolTitle,
                toolKind = toolKind,
                detail = HarnessSecretRedactor.redact(detail),
                options = options
            )
        )

        val chosenOptionId = deferred.await()
        sendPermissionOutcome(reqIdAny, chosenOptionId)
    }

    private fun sendPermissionOutcome(reqIdAny: Any?, optionId: String?) {
        val outcomeObj = if (!optionId.isNullOrBlank()) {
            JSONObject().apply {
                put("outcome", "selected")
                put("optionId", optionId)
            }
        } else {
            JSONObject().apply {
                put("outcome", "cancelled")
            }
        }
        sendRpcResult(reqIdAny, JSONObject().apply { put("outcome", outcomeObj) })
    }

    companion object {
        private const val MAX_ACP_FILE_READ_BYTES = 2 * 1024 * 1024L

        fun validateWorkspaceFilePath(workspacePath: String, pathStr: String): File? {
            return WorkspacePathSandbox.resolveInsideWorkspace(workspacePath, pathStr)
        }
    }

    private fun isInsideWorkspace(pathStr: String): File? = validateWorkspaceFilePath(workspacePath, pathStr)

    private fun handleReadTextFile(reqIdAny: Any?, params: JSONObject) {
        val pathStr = params.optString("path", "")
        val target = isInsideWorkspace(pathStr)
        if (target == null || !target.exists() || !target.isFile) {
            sendRpcError(reqIdAny, -32002, "File not accessible inside workspace: $pathStr")
            return
        }
        if (HarnessPolicyEngine.isCredentialPath(target.path)) {
            SecurityAuditLog.record("fs/read_text_file", target.path, ToolRiskTier.R0_OBSERVE, PolicyDecision.DENY, "Protected credential path")
            sendRpcError(reqIdAny, -32003, "Read denied for protected credential path")
            return
        }
        if (target.length() > MAX_ACP_FILE_READ_BYTES) {
            sendRpcError(reqIdAny, -32002, "File exceeds max ACP read limit (2 MB)")
            return
        }
        runCatching {
            val allLines = target.readLines(Charsets.UTF_8)
            val requestedLine = params.optInt("line", 1)
            if (requestedLine < 1) {
                sendRpcError(reqIdAny, -32602, "ACP line numbers are 1-indexed (received $requestedLine)")
                return
            }
            val startLine = requestedLine - 1
            val limit = params.optInt("limit", allLines.size).coerceAtLeast(1)
            val slice = allLines.drop(startLine).take(limit).joinToString("\n")
            SecurityAuditLog.record("fs/read_text_file", target.path, ToolRiskTier.R0_OBSERVE, PolicyDecision.ALLOW, "Read ${limit} lines")
            sendRpcResult(reqIdAny, JSONObject().apply { put("content", slice) })
        }.onFailure { err ->
            sendRpcError(reqIdAny, -32000, HarnessSecretRedactor.redact(err.message ?: "Read failed"))
        }
    }

    private fun handleWriteTextFile(reqIdAny: Any?, params: JSONObject) {
        if (permissionMode == HarnessPermissionMode.SAFE_READ_ONLY) {
            sendRpcError(reqIdAny, -32003, "Write denied in SAFE_READ_ONLY mode")
            return
        }
        val pathStr = params.optString("path", "")
        val target = isInsideWorkspace(pathStr)
        if (target == null) {
            sendRpcError(reqIdAny, -32002, "Path outside workspace boundary: $pathStr")
            return
        }
        if (HarnessPolicyEngine.isCredentialPath(target.path)) {
            SecurityAuditLog.record("fs/write_text_file", target.path, ToolRiskTier.R1_REVERSIBLE_LOCAL, PolicyDecision.DENY, "Protected credential path")
            sendRpcError(reqIdAny, -32003, "Write denied for protected credential path")
            return
        }
        runCatching {
            val receipt = WorkspacePathSandbox.writeVerifiedAtomic(target, params.optString("content", ""))
            SecurityAuditLog.record("fs/write_text_file", target.path, ToolRiskTier.R1_REVERSIBLE_LOCAL, PolicyDecision.ALLOW, "Atomic write sha256=${receipt.afterSha256.take(12)}")
            sendRpcResult(reqIdAny, JSONObject())
        }.onFailure { err ->
            sendRpcError(reqIdAny, -32000, HarnessSecretRedactor.redact(err.message ?: "Write failed"))
        }
    }

    private fun sendRpcResult(reqIdAny: Any?, result: JSONObject) {
        runCatching {
            sendJsonLine(JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", reqIdAny)
                put("result", result)
            })
        }
    }

    private fun sendRpcError(reqIdAny: Any?, code: Int, message: String) {
        runCatching {
            sendJsonLine(JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", reqIdAny)
                put("error", JSONObject().apply {
                    put("code", code)
                    put("message", message)
                })
            })
        }
    }

    private fun extractBlockText(contentAny: Any?): String {
        return when (contentAny) {
            is JSONObject -> contentAny.optString("text", contentAny.optString("thought", ""))
            is String -> contentAny
            else -> ""
        }
    }

    private fun extractToolContentText(arr: JSONArray?): String {
        if (arr == null) return ""
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val inner = obj.optJSONObject("content")
            inner?.optString("text", "")?.takeIf { it.isNotBlank() }
                ?: obj.optString("text", "").takeIf { it.isNotBlank() }
        }.joinToString("\n")
    }
}
