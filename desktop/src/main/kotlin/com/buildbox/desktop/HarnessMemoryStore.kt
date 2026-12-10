package com.buildbox.desktop

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant

/**
 * Phase 1 & HAX G12/G13/G16/G17:
 * Persistent cross-session workspace memory with explicit user inspection,
 * deletion, and global opt-out controls. Appended strictly at the prompt tail
 * to preserve KV-cache prefix stability.
 */
data class HarnessMemoryEntry(
    val id: String,
    val workspaceScope: String,
    val summary: String,
    val source: String = "user",
    val createdAt: String = Instant.now().toString()
)

object HarnessMemoryStore {
    private val memoryFile: File
        get() = File(System.getProperty("user.home"), ".buildbox-desktop/harness_memory.json")

    private val lock = Any()

    @Volatile
    var isMemoryEnabled: Boolean = true

    fun loadMemories(workspacePath: String = ""): List<HarnessMemoryEntry> {
        return synchronized(lock) {
            runCatching {
                if (!memoryFile.exists()) return@runCatching emptyList()
                val arr = JSONArray(memoryFile.readText(Charsets.UTF_8))
                val normWs = normalizeScope(workspacePath)
                (0 until arr.length()).mapNotNull { idx ->
                    val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val entry = HarnessMemoryEntry(
                        id = o.optString("id", "mem-$idx"),
                        workspaceScope = o.optString("workspaceScope", "global"),
                        summary = o.optString("summary", "").trim(),
                        source = o.optString("source", "user"),
                        createdAt = o.optString("createdAt", "")
                    )
                    if (entry.summary.isBlank()) null else entry
                }.filter {
                    normWs.isBlank() || it.workspaceScope == "global" || it.workspaceScope == normWs
                }
            }.getOrDefault(emptyList())
        }
    }

    fun addMemory(workspacePath: String, summary: String, source: String = "user"): HarnessMemoryEntry? {
        if (!isMemoryEnabled) return null
        val redacted = HarnessSecretRedactor.redact(summary).trim().take(300)
        if (redacted.isBlank()) return null
        val trust = if (source == "user") ContextTrustLevel.USER_STATED else ContextTrustLevel.UNTRUSTED_EXTERNAL
        val guardItem = TieredMemoryItem(
            id = "check",
            tier = MemoryTier.SEMANTIC,
            trustLevel = trust,
            source = source,
            content = redacted
        )
        if (!MemoryPoisoningGuard.isSafeToPersist(guardItem)) return null
        val clean = redacted
        val scope = normalizeScope(workspacePath).ifBlank { "global" }
        val entry = HarnessMemoryEntry(
            id = "mem-${System.nanoTime()}",
            workspaceScope = scope,
            summary = clean,
            source = source
        )
        synchronized(lock) {
            val all = loadAllRaw().toMutableList()
            if (all.none { it.workspaceScope == scope && it.summary.equals(clean, ignoreCase = true) }) {
                all.add(0, entry)
                saveAllRaw(all.take(60))
            }
        }
        return entry
    }

    fun deleteMemory(id: String) {
        synchronized(lock) {
            val remaining = loadAllRaw().filterNot { it.id == id }
            saveAllRaw(remaining)
        }
    }

    fun clearWorkspaceMemories(workspacePath: String) {
        val scope = normalizeScope(workspacePath)
        synchronized(lock) {
            val remaining = if (scope.isBlank()) {
                emptyList()
            } else {
                loadAllRaw().filterNot { it.workspaceScope == scope }
            }
            saveAllRaw(remaining)
        }
    }

    fun buildMemoryTailContext(workspacePath: String): String {
        if (!isMemoryEnabled) return ""
        val relevant = loadMemories(workspacePath).take(5)
        if (relevant.isEmpty()) return ""
        val joined = relevant.joinToString(" ; ") { it.summary }
        return "\n[Workspace Memory | $joined]"
    }

    private fun normalizeScope(workspacePath: String): String {
        return workspacePath.trim().replace('\\', '/').trimEnd('/').lowercase()
    }

    private fun loadAllRaw(): List<HarnessMemoryEntry> {
        return runCatching {
            if (!memoryFile.exists()) return emptyList()
            val arr = JSONArray(memoryFile.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val s = o.optString("summary", "").trim()
                if (s.isBlank()) null else HarnessMemoryEntry(
                    id = o.optString("id", "mem-$idx"),
                    workspaceScope = o.optString("workspaceScope", "global"),
                    summary = s,
                    source = o.optString("source", "user"),
                    createdAt = o.optString("createdAt", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveAllRaw(entries: List<HarnessMemoryEntry>) {
        runCatching {
            memoryFile.parentFile?.mkdirs()
            val arr = JSONArray()
            entries.forEach { e ->
                arr.put(JSONObject().apply {
                    put("id", e.id)
                    put("workspaceScope", e.workspaceScope)
                    put("summary", e.summary)
                    put("source", e.source)
                    put("createdAt", e.createdAt)
                })
            }
            val tmp = File(memoryFile.parentFile, ".${memoryFile.name}.${System.nanoTime()}.tmp")
            try {
                tmp.writeText(arr.toString(2), Charsets.UTF_8)
                try {
                    java.nio.file.Files.move(
                        tmp.toPath(),
                        memoryFile.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (_: Exception) {
                    java.nio.file.Files.move(
                        tmp.toPath(),
                        memoryFile.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING
                    )
                }
            } finally {
                if (tmp.exists()) tmp.delete()
            }
        }
    }
}
