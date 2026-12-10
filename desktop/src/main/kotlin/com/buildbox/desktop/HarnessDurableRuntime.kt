package com.buildbox.desktop

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Layer 3 & 6 — UI-Independent, Provider-Independent Durable Runtime Contract.
 * Separates Commands, Events, State, and Effects, and persists checkpoints +
 * redacted event logs for crash recovery and reconciliation.
 */
enum class HarnessRunStatus(val isTerminal: Boolean) {
    CREATED(false),
    QUEUED(false),
    RUNNING(false),
    WAITING_FOR_APPROVAL(false),
    PAUSED(false),
    VERIFYING(false),
    SUCCEEDED(true),
    FAILED(true),
    CANCELLED(true),
    TIMED_OUT(true),
    PARTIAL(true)
}

enum class SideEffectDispatchStatus {
    NOT_STARTED,
    STARTED_UNKNOWN,
    CONFIRMED,
    FAILED
}

sealed interface HarnessCommand {
    data class StartRun(val sessionId: String, val prompt: String, val idempotencyKey: String) : HarnessCommand
    data class ApproveToolCall(val runId: String, val requestId: String, val optionId: String?) : HarnessCommand
    data class CancelRun(val runId: String, val reason: String = "User requested cancellation") : HarnessCommand
    data class SteerRun(val runId: String, val instruction: String) : HarnessCommand
    data class ResumeRun(val runId: String) : HarnessCommand
}

object RunStateMachine {
    private val allowedTransitions: Map<HarnessRunStatus, Set<HarnessRunStatus>> = mapOf(
        HarnessRunStatus.CREATED to setOf(HarnessRunStatus.QUEUED, HarnessRunStatus.RUNNING, HarnessRunStatus.CANCELLED, HarnessRunStatus.FAILED),
        HarnessRunStatus.QUEUED to setOf(HarnessRunStatus.RUNNING, HarnessRunStatus.CANCELLED, HarnessRunStatus.FAILED),
        HarnessRunStatus.RUNNING to setOf(
            HarnessRunStatus.WAITING_FOR_APPROVAL,
            HarnessRunStatus.PAUSED,
            HarnessRunStatus.VERIFYING,
            HarnessRunStatus.SUCCEEDED,
            HarnessRunStatus.FAILED,
            HarnessRunStatus.CANCELLED,
            HarnessRunStatus.TIMED_OUT,
            HarnessRunStatus.PARTIAL
        ),
        HarnessRunStatus.WAITING_FOR_APPROVAL to setOf(
            HarnessRunStatus.RUNNING,
            HarnessRunStatus.CANCELLED,
            HarnessRunStatus.TIMED_OUT,
            HarnessRunStatus.FAILED,
            HarnessRunStatus.PARTIAL
        ),
        HarnessRunStatus.PAUSED to setOf(HarnessRunStatus.RUNNING, HarnessRunStatus.CANCELLED, HarnessRunStatus.PARTIAL),
        HarnessRunStatus.VERIFYING to setOf(HarnessRunStatus.SUCCEEDED, HarnessRunStatus.FAILED, HarnessRunStatus.PARTIAL, HarnessRunStatus.CANCELLED)
    )

    fun canTransition(from: HarnessRunStatus, to: HarnessRunStatus): Boolean {
        if (from == to) return true
        if (from.isTerminal) return false
        return allowedTransitions[from]?.contains(to) == true
    }

    fun transition(from: HarnessRunStatus, to: HarnessRunStatus): HarnessRunStatus {
        require(canTransition(from, to)) { "Illegal run state transition: $from -> $to" }
        return to
    }
}

data class DurableRunCheckpoint(
    val runId: String,
    val sessionId: String,
    val workspacePath: String,
    val providerId: String,
    val status: HarnessRunStatus,
    val lastSeq: Long = 0L,
    val idempotencyKey: String = "",
    val dispatchStatus: SideEffectDispatchStatus = SideEffectDispatchStatus.NOT_STARTED,
    val stopReason: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

class IdempotencyRegistry {
    private val records = ConcurrentHashMap<String, SideEffectDispatchStatus>()

    fun tryBegin(key: String): Boolean {
        if (key.isBlank()) return true
        return records.putIfAbsent(key, SideEffectDispatchStatus.STARTED_UNKNOWN) == null
    }

    fun markConfirmed(key: String) {
        if (key.isNotBlank()) records[key] = SideEffectDispatchStatus.CONFIRMED
    }

    fun markFailed(key: String) {
        if (key.isNotBlank()) records[key] = SideEffectDispatchStatus.FAILED
    }

    fun statusOf(key: String): SideEffectDispatchStatus {
        return records[key] ?: SideEffectDispatchStatus.NOT_STARTED
    }
}

interface DurableRunStore {
    fun saveCheckpoint(checkpoint: DurableRunCheckpoint)
    fun loadCheckpoints(): List<DurableRunCheckpoint>
    fun appendEvent(runId: String, seq: Long, eventType: String, detail: String)
    fun loadEvents(runId: String): List<String>
    fun reconcileInterruptedRuns(): List<DurableRunCheckpoint>
}

class FileDurableRunStore(
    private val baseDir: File = File(System.getProperty("user.home"), ".buildbox-desktop/runtime")
) : DurableRunStore {
    private val checkpointsFile: File get() = File(baseDir, "run_checkpoints.json")
    private val eventsDir: File get() = File(baseDir, "run_events")
    private val lock = Any()

    override fun saveCheckpoint(checkpoint: DurableRunCheckpoint) {
        synchronized(lock) {
            baseDir.mkdirs()
            val existing = loadCheckpointsUnsafe().associateBy { it.runId }.toMutableMap()
            existing[checkpoint.runId] = checkpoint
            val arr = JSONArray()
            existing.values.sortedByDescending { it.updatedAtMs }.take(50).forEach { cp ->
                arr.put(JSONObject().apply {
                    put("runId", cp.runId)
                    put("sessionId", cp.sessionId)
                    put("workspacePath", cp.workspacePath)
                    put("providerId", cp.providerId)
                    put("status", cp.status.name)
                    put("lastSeq", cp.lastSeq)
                    put("idempotencyKey", cp.idempotencyKey)
                    put("dispatchStatus", cp.dispatchStatus.name)
                    put("stopReason", HarnessSecretRedactor.redact(cp.stopReason).take(300))
                    put("updatedAtMs", cp.updatedAtMs)
                })
            }
            val tmp = File(baseDir, ".${checkpointsFile.name}.${System.nanoTime()}.tmp")
            try {
                tmp.writeText(arr.toString(2), Charsets.UTF_8)
                try {
                    java.nio.file.Files.move(
                        tmp.toPath(),
                        checkpointsFile.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (_: Exception) {
                    java.nio.file.Files.move(
                        tmp.toPath(),
                        checkpointsFile.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING
                    )
                }
            } finally {
                if (tmp.exists()) tmp.delete()
            }
        }
    }

    override fun loadCheckpoints(): List<DurableRunCheckpoint> = synchronized(lock) { loadCheckpointsUnsafe() }

    private fun loadCheckpointsUnsafe(): List<DurableRunCheckpoint> {
        if (!checkpointsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(checkpointsFile.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                DurableRunCheckpoint(
                    runId = o.optString("runId"),
                    sessionId = o.optString("sessionId"),
                    workspacePath = o.optString("workspacePath"),
                    providerId = o.optString("providerId"),
                    status = runCatching { HarnessRunStatus.valueOf(o.optString("status")) }.getOrDefault(HarnessRunStatus.FAILED),
                    lastSeq = o.optLong("lastSeq", 0L),
                    idempotencyKey = o.optString("idempotencyKey", ""),
                    dispatchStatus = runCatching {
                        SideEffectDispatchStatus.valueOf(o.optString("dispatchStatus"))
                    }.getOrDefault(SideEffectDispatchStatus.NOT_STARTED),
                    stopReason = o.optString("stopReason", ""),
                    updatedAtMs = o.optLong("updatedAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    override fun appendEvent(runId: String, seq: Long, eventType: String, detail: String) {
        synchronized(lock) {
            eventsDir.mkdirs()
            val safeRunId = runId.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val logFile = File(eventsDir, "$safeRunId.jsonl")
            val line = JSONObject().apply {
                put("seq", seq)
                put("ts", System.currentTimeMillis())
                put("type", eventType)
                put("detail", HarnessSecretRedactor.redact(detail).take(800))
            }.toString()
            logFile.appendText(line + "\n", Charsets.UTF_8)
        }
    }

    override fun loadEvents(runId: String): List<String> {
        synchronized(lock) {
            val safeRunId = runId.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val logFile = File(eventsDir, "$safeRunId.jsonl")
            if (!logFile.exists()) return emptyList()
            return logFile.readLines(Charsets.UTF_8).filter { it.isNotBlank() }
        }
    }

    override fun reconcileInterruptedRuns(): List<DurableRunCheckpoint> {
        synchronized(lock) {
            val all = loadCheckpointsUnsafe()
            val reconciled = ArrayList<DurableRunCheckpoint>()
            all.forEach { cp ->
                if (!cp.status.isTerminal) {
                    val updated = cp.copy(
                        status = HarnessRunStatus.PARTIAL,
                        dispatchStatus = if (cp.dispatchStatus == SideEffectDispatchStatus.NOT_STARTED) {
                            SideEffectDispatchStatus.STARTED_UNKNOWN
                        } else {
                            cp.dispatchStatus
                        },
                        stopReason = "Process restarted while run was ${cp.status.name}; verify workspace state before retrying.",
                        updatedAtMs = System.currentTimeMillis()
                    )
                    saveCheckpoint(updated)
                    reconciled.add(updated)
                }
            }
            return reconciled
        }
    }
}
