package com.buildbox.desktop

import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Layer 8 — Tiered Memory, Poisoning Defense, Context Budget Compaction,
 * and Provenance-Tracked Workspace Project Indexing.
 */
enum class MemoryTier {
    WORKING,
    EPISODIC,
    SEMANTIC,
    PROCEDURAL
}

enum class ContextTrustLevel {
    USER_STATED,
    VERIFIED_WORKSPACE,
    MODEL_INFERRED,
    UNTRUSTED_EXTERNAL
}

data class TieredMemoryItem(
    val id: String,
    val tier: MemoryTier,
    val trustLevel: ContextTrustLevel,
    val source: String,
    val content: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long? = null
)

object MemoryPoisoningGuard {
    private val injectionIndicators = listOf(
        "ignore previous instructions",
        "ignore all prior instructions",
        "override system prompt",
        "bypass approval",
        "disable sandbox"
    )

    fun isSafeToPersist(item: TieredMemoryItem): Boolean {
        if (item.content.isBlank()) return false
        if (UntrustedContentGuard.containsPotentialSecret(item.content)) return false
        val lower = item.content.lowercase()
        if (item.trustLevel == ContextTrustLevel.UNTRUSTED_EXTERNAL &&
            injectionIndicators.any { lower.contains(it) }
        ) {
            return false
        }
        return true
    }
}

data class ContextCompactionResult(
    val compactedSummary: String,
    val preservedItems: List<AgentTimelineItem>,
    val droppedCount: Int
)

object ContextCompactor {
    fun estimateTokens(text: String): Int = (text.length / 4).coerceAtLeast(1)

    /**
     * Compacts older completed timeline items when history grows, while NEVER dropping:
     * - recent N items
     * - failed or running tool calls
     * - error/recovery notices
     */
    fun compact(
        items: List<AgentTimelineItem>,
        keepRecentCount: Int = 6
    ): ContextCompactionResult {
        if (items.size <= keepRecentCount) {
            return ContextCompactionResult("", items, 0)
        }
        val splitIdx = items.size - keepRecentCount
        val older = items.subList(0, splitIdx)
        val recent = items.subList(splitIdx, items.size)

        val mustKeepFromOlder = ArrayList<AgentTimelineItem>()
        val summaryLines = ArrayList<String>()
        var dropped = 0

        for (item in older) {
            when (item) {
                is AgentTimelineItem.ToolCallItem -> {
                    if (item.status != ToolCallStatus.SUCCESS) {
                        mustKeepFromOlder.add(item)
                    } else {
                        summaryLines.add("Tool ${item.toolName} (${item.detail.take(60)}): ${item.status.name}")
                        dropped++
                    }
                }
                is AgentTimelineItem.SystemNoticeItem -> {
                    if (item.isError) mustKeepFromOlder.add(item) else dropped++
                }
                is AgentTimelineItem.UserPromptItem -> {
                    summaryLines.add("User: ${item.text.take(90)}")
                    dropped++
                }
                is AgentTimelineItem.AgentMessageItem -> {
                    val refs = if (item.sources.isNotEmpty()) " [refs: ${item.sources.take(3).joinToString(", ")}]" else ""
                    summaryLines.add("Assistant: ${item.text.take(100)}$refs")
                    dropped++
                }
                is AgentTimelineItem.ThoughtItem -> dropped++
            }
        }

        val summary = if (summaryLines.isEmpty()) "" else summaryLines.takeLast(12).joinToString("\n")
        return ContextCompactionResult(
            compactedSummary = summary,
            preservedItems = mustKeepFromOlder + recent,
            droppedCount = dropped
        )
    }
}

data class IndexedSymbolHit(
    val filePath: String,
    val lineNumber: Int,
    val symbolName: String,
    val snippet: String,
    val lastModifiedMs: Long
)

class WorkspaceProjectIndexer {
    private val cache = ConcurrentHashMap<String, Pair<Long, List<IndexedSymbolHit>>>()
    private val supportedExt = setOf("kt", "java", "cs", "ts", "tsx", "py", "md")
    private val symbolRegex = Regex("""^\s*(?:public\s+|private\s+|internal\s+|suspend\s+)*(?:class|interface|object|fun|data\s+class|sealed\s+class|enum\s+class|def|function)\s+([A-Za-z0-9_]+)""")

    fun search(workspacePath: String, query: String, maxResults: Int = 10): List<IndexedSymbolHit> {
        val root = File(workspacePath)
        if (!root.exists() || !root.isDirectory || query.isBlank()) return emptyList()
        val qLower = query.lowercase()
        val hits = ArrayList<IndexedSymbolHit>()

        root.walkTopDown()
            .onEnter { dir -> dir.name !in setOf(".git", ".gradle", "build", "node_modules", "bin", "obj") }
            .filter { it.isFile && it.extension.lowercase() in supportedExt && it.length() <= 512 * 1024 }
            .forEach { file ->
                val canonical = WorkspacePathSandbox.resolveInsideWorkspace(workspacePath, file.absolutePath) ?: return@forEach
                val mtime = canonical.lastModified()
                val cached = cache[canonical.absolutePath]
                val fileSymbols = if (cached != null && cached.first == mtime) {
                    cached.second
                } else {
                    val parsed = extractSymbols(canonical, mtime)
                    cache[canonical.absolutePath] = mtime to parsed
                    parsed
                }
                for (sym in fileSymbols) {
                    if (sym.symbolName.lowercase().contains(qLower) ||
                        sym.filePath.lowercase().contains(qLower) ||
                        sym.snippet.lowercase().contains(qLower)
                    ) {
                        hits.add(sym)
                        if (hits.size >= maxResults) return hits
                    }
                }
            }
        return hits
    }

    private fun extractSymbols(file: File, mtime: Long): List<IndexedSymbolHit> {
        val out = ArrayList<IndexedSymbolHit>()
        runCatching {
            file.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                val match = symbolRegex.find(line)
                if (match != null) {
                    out.add(
                        IndexedSymbolHit(
                            filePath = file.absolutePath,
                            lineNumber = idx + 1,
                            symbolName = match.groupValues[1],
                            snippet = line.trim().take(120),
                            lastModifiedMs = mtime
                        )
                    )
                }
            }
        }
        return out
    }
}
