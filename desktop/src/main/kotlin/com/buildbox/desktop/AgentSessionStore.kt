package com.buildbox.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class WorkspaceFileChange(
    val statusCode: String,
    val path: String
)

object AgentSessionStore {
    private val sessionsFile: File
        get() = File(System.getProperty("user.home"), ".buildbox-desktop/agent_sessions.json")

    fun loadSessions(): List<AgentSession> {
        return try {
            if (!sessionsFile.exists()) return emptyList()
            val arr = JSONArray(sessionsFile.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                val items = (0 until itemsArr.length()).mapNotNull { j ->
                    val it = itemsArr.optJSONObject(j) ?: return@mapNotNull null
                    val id = it.optString("id", "item-$j")
                    when (it.optString("kind", "")) {
                        "user" -> AgentTimelineItem.UserPromptItem(
                            id = id,
                            text = it.optString("text", ""),
                            timestamp = it.optString("timestamp", ""),
                            provider = CliProvider.fromIdOrName(it.optString("provider", "ANTIGRAVITY")),
                            workspacePath = it.optString("workspacePath", "")
                        )
                        "thought" -> AgentTimelineItem.ThoughtItem(
                            id = id,
                            text = it.optString("text", "")
                        )
                        "agent" -> AgentTimelineItem.AgentMessageItem(
                            id = id,
                            text = it.optString("text", ""),
                            isStreaming = false,
                            provider = CliProvider.fromIdOrName(it.optString("provider", "ANTIGRAVITY")),
                            model = it.optString("model", ""),
                            tokensSummary = it.optString("tokensSummary", ""),
                            feedback = runCatching {
                                MessageFeedback.valueOf(it.optString("feedback", MessageFeedback.NONE.name))
                            }.getOrDefault(MessageFeedback.NONE),
                            feedbackNote = it.optString("feedbackNote", ""),
                            sources = it.optJSONArray("sources")?.let { sArr ->
                                (0 until sArr.length()).mapNotNull { k -> sArr.optString(k).takeIf { v -> v.isNotBlank() } }
                            } ?: emptyList()
                        )
                        "tool" -> AgentTimelineItem.ToolCallItem(
                            id = id,
                            toolName = it.optString("toolName", "Tool"),
                            detail = it.optString("detail", ""),
                            outputPreview = it.optString("outputPreview", ""),
                            status = runCatching {
                                ToolCallStatus.valueOf(it.optString("status", ToolCallStatus.SUCCESS.name))
                            }.getOrDefault(ToolCallStatus.SUCCESS)
                        )
                        "notice" -> AgentTimelineItem.SystemNoticeItem(
                            id = id,
                            title = it.optString("title", ""),
                            detail = it.optString("detail", ""),
                            isError = it.optBoolean("isError", false),
                            nextStepHint = it.optString("nextStepHint", ""),
                            recoveryAction = runCatching {
                                FailureRecoveryAction.valueOf(it.optString("recoveryAction", FailureRecoveryAction.NONE.name))
                            }.getOrDefault(FailureRecoveryAction.NONE)
                        )
                        else -> null
                    }
                }
                AgentSession(
                    id = obj.optString("id", "session-$idx"),
                    title = obj.optString("title", "جلسة الوكيل"),
                    provider = CliProvider.fromIdOrName(obj.optString("provider", "ANTIGRAVITY")),
                    transportMode = runCatching {
                        HarnessTransportMode.valueOf(obj.optString("transportMode", HarnessTransportMode.ACP_PERSISTENT.name))
                    }.getOrDefault(HarnessTransportMode.ACP_PERSISTENT),
                    cliSessionId = obj.optString("cliSessionId", "").ifBlank { null },
                    workspacePath = obj.optString("workspacePath", ""),
                    linkedRepoFullName = obj.optString("linkedRepoFullName", ""),
                    model = obj.optString("model", "auto"),
                    permissionMode = HarnessPermissionMode.fromName(obj.optString("permissionMode", "WORKSPACE_AUTO")),
                    continueSession = obj.optBoolean("continueSession", true),
                    items = items,
                    isRunning = false,
                    totalTokensText = obj.optString("totalTokensText", ""),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSessions(sessions: List<AgentSession>) {
        runCatching {
            sessionsFile.parentFile?.mkdirs()
            val arr = JSONArray()
            sessions.take(25).forEach { s ->
                val itemsArr = JSONArray()
                s.items.takeLast(80).forEach { item ->
                    // Never persist private chain-of-thought to disk
                    if (item is AgentTimelineItem.ThoughtItem) return@forEach
                    val o = JSONObject().apply { put("id", item.id) }
                    when (item) {
                        is AgentTimelineItem.UserPromptItem -> {
                            o.put("kind", "user")
                            o.put("text", HarnessSecretRedactor.redact(item.text))
                            o.put("timestamp", item.timestamp)
                            o.put("provider", item.provider.name)
                            o.put("workspacePath", item.workspacePath)
                        }
                        is AgentTimelineItem.ThoughtItem -> Unit
                        is AgentTimelineItem.AgentMessageItem -> {
                            o.put("kind", "agent")
                            o.put("text", HarnessSecretRedactor.redact(item.text.take(16000)))
                            o.put("provider", item.provider.name)
                            o.put("model", item.model)
                            o.put("tokensSummary", item.tokensSummary)
                            o.put("feedback", item.feedback.name)
                            o.put("feedbackNote", HarnessSecretRedactor.redact(item.feedbackNote))
                            o.put("sources", JSONArray(item.sources.take(12)))
                        }
                        is AgentTimelineItem.ToolCallItem -> {
                            o.put("kind", "tool")
                            o.put("toolName", item.toolName)
                            o.put("detail", HarnessSecretRedactor.redact(item.detail))
                            o.put("outputPreview", HarnessSecretRedactor.redact(item.outputPreview.take(1500)))
                            o.put("status", if (item.status == ToolCallStatus.RUNNING) ToolCallStatus.FAILED.name else item.status.name)
                        }
                        is AgentTimelineItem.SystemNoticeItem -> {
                            o.put("kind", "notice")
                            o.put("title", item.title)
                            o.put("detail", HarnessSecretRedactor.redact(item.detail))
                            o.put("isError", item.isError)
                            o.put("nextStepHint", item.nextStepHint)
                            o.put("recoveryAction", item.recoveryAction.name)
                        }
                    }
                    itemsArr.put(o)
                }
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("provider", s.provider.name)
                    put("transportMode", s.transportMode.name)
                    put("cliSessionId", s.cliSessionId ?: "")
                    put("workspacePath", s.workspacePath)
                    put("linkedRepoFullName", s.linkedRepoFullName)
                    put("model", s.model)
                    put("permissionMode", s.permissionMode.name)
                    put("continueSession", s.continueSession)
                    put("items", itemsArr)
                    put("totalTokensText", s.totalTokensText)
                    put("updatedAt", s.updatedAt)
                })
            }
            val tmp = File(sessionsFile.parentFile, ".${sessionsFile.name}.${System.nanoTime()}.tmp")
            try {
                tmp.writeText(arr.toString(2), Charsets.UTF_8)
                try {
                    java.nio.file.Files.move(
                        tmp.toPath(),
                        sessionsFile.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (_: Exception) {
                    java.nio.file.Files.move(
                        tmp.toPath(),
                        sessionsFile.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING
                    )
                }
            } finally {
                if (tmp.exists()) tmp.delete()
            }
        }
    }

    suspend fun inspectGitChanges(workspacePath: String): List<WorkspaceFileChange> = withContext(Dispatchers.IO) {
        if (workspacePath.isBlank()) return@withContext emptyList()
        val dir = File(workspacePath)
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        try {
            val proc = ProcessBuilder("git", "status", "--short")
                .directory(dir)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
            if (!proc.waitFor(3, TimeUnit.SECONDS) || proc.exitValue() != 0) {
                return@withContext emptyList()
            }
            out.lineSequence()
                .map { it.trimEnd() }
                .filter { it.length >= 4 }
                .take(40)
                .map { line ->
                    WorkspaceFileChange(
                        statusCode = line.substring(0, 2).trim().ifBlank { "M" },
                        path = line.substring(3).trim()
                    )
                }
                .toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun revertWorkspaceFile(workspacePath: String, relativePath: String, statusCode: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = File(workspacePath).canonicalFile
                require(root.exists() && root.isDirectory) { "مسار المشروع غير صالح." }
                val target = File(root, relativePath).canonicalFile
                require(target.path.startsWith(root.path + File.separator)) { "تم حظر مسار غير آمن خارج مجلد المشروع." }

                if (statusCode == "??") {
                    if (target.exists()) {
                        if (target.isDirectory) target.deleteRecursively() else target.delete()
                    }
                    "تم حذف الملف الجديد: $relativePath"
                } else {
                    val proc = ProcessBuilder("git", "checkout", "--", relativePath)
                        .directory(root)
                        .redirectErrorStream(true)
                        .start()
                    val out = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                    if (!proc.waitFor(5, TimeUnit.SECONDS) || proc.exitValue() != 0) {
                        error(out.ifBlank { "تعذر التراجع عن $relativePath" })
                    }
                    "تم التراجع عن تعديلات: $relativePath"
                }
            }
        }

    suspend fun revertAllWorkspaceChanges(workspacePath: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = File(workspacePath).canonicalFile
                require(root.exists() && root.isDirectory) { "مسار المشروع غير صالح." }
                val proc = ProcessBuilder("git", "checkout", "--", ".")
                    .directory(root)
                    .redirectErrorStream(true)
                    .start()
                val out = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                if (!proc.waitFor(6, TimeUnit.SECONDS) || proc.exitValue() != 0) {
                    error(out.ifBlank { "تعذر التراجع عن التعديلات" })
                }
                "تمت استعادة كافة الملفات المتتبعة إلى آخر Commit."
            }
        }

    suspend fun inspectFileDiff(workspacePath: String, relativePath: String): String =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = File(workspacePath).canonicalFile
                if (!root.exists() || !root.isDirectory) return@runCatching ""
                val target = File(root, relativePath).canonicalFile
                if (!target.path.startsWith(root.path + File.separator)) return@runCatching ""
                val proc = ProcessBuilder("git", "diff", "--", relativePath)
                    .directory(root)
                    .redirectErrorStream(true)
                    .start()
                val out = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                if (proc.waitFor(4, TimeUnit.SECONDS) && proc.exitValue() == 0 && out.isNotBlank()) {
                    out.take(12000)
                } else if (target.exists() && target.isFile && target.length() < 32_000) {
                    target.readText(Charsets.UTF_8).take(12000)
                } else ""
            }.getOrDefault("")
        }
}
