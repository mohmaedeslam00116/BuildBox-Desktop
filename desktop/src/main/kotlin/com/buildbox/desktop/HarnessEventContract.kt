package com.buildbox.desktop

/**
 * Typed event contract, 11-state tool lifecycle, side-effect classification,
 * and idempotent sequence-numbered reducer for BuildBox Agent Harness.
 */
enum class ToolUiStatus(val label: String, val isTerminal: Boolean) {
    QUEUED("Queued", false),
    PREPARING("Preparing", false),
    AWAITING_APPROVAL("Awaiting Approval", false),
    APPROVED("Approved", false),
    DENIED("Denied", true),
    RUNNING("Running", false),
    STREAMING_OUTPUT("Streaming", false),
    SUCCEEDED("Succeeded", true),
    FAILED("Failed", true),
    CANCELLED("Cancelled", true),
    TIMED_OUT("Timed Out (Status Unknown)", true)
}

enum class SideEffectScope(val label: String) {
    READ("READ"),
    WRITE_WORKSPACE("WRITE"),
    EXEC_SHELL("SHELL"),
    EXTERNAL_NETWORK("NETWORK")
}

enum class ReversibilityKind(val label: String) {
    REVERSIBLE_GIT("Reversible via Git"),
    REVERSIBLE_BACKUP("Reversible"),
    IRREVERSIBLE("Irreversible Side Effect")
}

enum class SteeredPromptAction(val label: String) {
    QUEUE("Add to Queue"),
    STEER("Steer Next Step"),
    STOP_AND_SEND("Stop & Send")
}

data class ContextChip(
    val id: String,
    val kind: String, // "file", "tool", "diff-comment"
    val label: String,
    val reference: String
)

data class SubagentRunSummary(
    val id: String,
    val role: String,
    val status: ToolUiStatus,
    val summary: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class SideEffectAssessment(
    val scope: SideEffectScope,
    val reversibility: ReversibilityKind,
    val target: String
)

data class HarnessEventEnvelope(
    val eventId: String,
    val seq: Long,
    val runId: String,
    val payload: HarnessStreamEvent
)

/**
 * Idempotent sequence-numbered reducer:
 * Drops duplicate eventIds and stale out-of-order sequence numbers per runId.
 */
class HarnessSequenceReducer {
    private val seenEventIds = HashSet<String>()
    private val lastSeqByRun = HashMap<String, Long>()

    @Synchronized
    fun accept(envelope: HarnessEventEnvelope): Boolean {
        if (envelope.eventId.isNotBlank() && !seenEventIds.add(envelope.eventId)) {
            return false
        }
        val prevSeq = lastSeqByRun[envelope.runId] ?: -1L
        if (envelope.seq <= prevSeq) {
            return false
        }
        lastSeqByRun[envelope.runId] = envelope.seq
        return true
    }

    @Synchronized
    fun lastSeq(runId: String): Long = lastSeqByRun[runId] ?: -1L

    @Synchronized
    fun clearRun(runId: String) {
        lastSeqByRun.remove(runId)
    }
}

object SideEffectClassifier {
    fun classify(toolTitle: String, toolKind: String, detail: String): SideEffectAssessment {
        val combined = "$toolTitle $toolKind $detail".lowercase()
        val scope = when {
            combined.contains("bash") || combined.contains("shell") || combined.contains("terminal") ||
                combined.contains("exec") || combined.contains("powershell") || combined.contains("cmd") ->
                SideEffectScope.EXEC_SHELL
            combined.contains("http") || combined.contains("fetch") || combined.contains("web") ||
                combined.contains("curl") || combined.contains("push") || combined.contains("release") ->
                SideEffectScope.EXTERNAL_NETWORK
            combined.contains("write") || combined.contains("edit") || combined.contains("patch") ||
                combined.contains("delete") || combined.contains("rm ") || combined.contains("create") ->
                SideEffectScope.WRITE_WORKSPACE
            else -> SideEffectScope.READ
        }

        val reversibility = when (scope) {
            SideEffectScope.READ -> ReversibilityKind.REVERSIBLE_BACKUP
            SideEffectScope.WRITE_WORKSPACE -> {
                if (combined.contains("delete") || combined.contains("rm ")) {
                    ReversibilityKind.REVERSIBLE_GIT
                } else {
                    ReversibilityKind.REVERSIBLE_GIT
                }
            }
            SideEffectScope.EXEC_SHELL -> {
                if (combined.contains("rm -rf") || combined.contains("force") || combined.contains("drop")) {
                    ReversibilityKind.IRREVERSIBLE
                } else {
                    ReversibilityKind.REVERSIBLE_GIT
                }
            }
            SideEffectScope.EXTERNAL_NETWORK -> ReversibilityKind.IRREVERSIBLE
        }

        val target = detail.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(110)
            ?: toolTitle.trim().take(110)

        return SideEffectAssessment(
            scope = scope,
            reversibility = reversibility,
            target = target
        )
    }
}
