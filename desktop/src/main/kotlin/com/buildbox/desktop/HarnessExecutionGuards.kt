package com.buildbox.desktop

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.random.Random

/**
 * Concurrency Control, Transient Retry Policy, and Bounded Subagent Coordination.
 * Completely independent of Compose UI and model providers.
 */
class WorkspaceLockManager {
    private val locks = ConcurrentHashMap<String, Mutex>()

    fun canonicalKey(workspacePath: String): String {
        val trimmed = workspacePath.trim()
        if (trimmed.isEmpty()) return "__default_workspace__"
        return runCatching { File(trimmed).canonicalPath.lowercase() }
            .getOrElse { trimmed.lowercase() }
    }

    suspend fun <T> withWorkspaceLock(workspacePath: String, block: suspend () -> T): T {
        val key = canonicalKey(workspacePath)
        val mutex = locks.computeIfAbsent(key) { Mutex() }
        return mutex.withLock { block() }
    }
}

enum class ErrorRetryability {
    TRANSIENT,
    NON_RETRYABLE
}

object TransientErrorClassifier {
    fun classify(message: String): ErrorRetryability {
        val lower = message.lowercase()
        return when {
            lower.contains("429") || lower.contains("rate limit") || lower.contains("timeout") ||
                lower.contains("timed out") || lower.contains("econnreset") ||
                lower.contains("temporarily unavailable") || lower.contains("503") -> ErrorRetryability.TRANSIENT
            else -> ErrorRetryability.NON_RETRYABLE
        }
    }
}

data class RetryPolicy(
    val maxAttempts: Int = 3,
    val baseDelayMs: Long = 500L,
    val maxDelayMs: Long = 8000L
) {
    fun computeBackoffMs(attempt: Int, random: Random = Random.Default): Long {
        val exp = baseDelayMs * (1L shl attempt.coerceAtLeast(0).coerceAtMost(6))
        val capped = min(exp, maxDelayMs)
        val jitter = random.nextLong(0L, (capped / 4).coerceAtLeast(1L))
        return capped + jitter
    }

    suspend fun <T> executeWithRetry(
        onRetry: (attempt: Int, delayMs: Long, error: Throwable) -> Unit = { _, _, _ -> },
        block: suspend (attempt: Int) -> T
    ): T {
        var lastErr: Throwable? = null
        for (attempt in 0 until maxAttempts) {
            try {
                return block(attempt)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastErr = t
                val isLast = attempt >= maxAttempts - 1
                val kind = TransientErrorClassifier.classify(t.message.orEmpty())
                if (isLast || kind == ErrorRetryability.NON_RETRYABLE) {
                    throw t
                }
                val waitMs = computeBackoffMs(attempt)
                onRetry(attempt + 1, waitMs, t)
                delay(waitMs)
            }
        }
        throw lastErr ?: IllegalStateException("Retry loop exhausted without result")
    }
}

class SubagentCoordinator(
    private val maxConcurrentSubagents: Int = 3
) {
    private val semaphore = Semaphore(maxConcurrentSubagents)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val summaries = ConcurrentHashMap<String, SubagentRunSummary>()

    fun launchSubagent(
        parentScope: CoroutineScope,
        subagentId: String,
        role: String,
        task: suspend () -> String
    ): Job {
        summaries[subagentId] = SubagentRunSummary(
            id = subagentId,
            role = role,
            status = ToolUiStatus.QUEUED,
            summary = "Queued"
        )
        val job = parentScope.launch {
            semaphore.withPermit {
                summaries[subagentId] = SubagentRunSummary(
                    id = subagentId,
                    role = role,
                    status = ToolUiStatus.RUNNING,
                    summary = "Executing"
                )
                try {
                    val resultSummary = task()
                    summaries[subagentId] = SubagentRunSummary(
                        id = subagentId,
                        role = role,
                        status = ToolUiStatus.SUCCEEDED,
                        summary = resultSummary.take(180)
                    )
                } catch (ce: CancellationException) {
                    summaries[subagentId] = SubagentRunSummary(
                        id = subagentId,
                        role = role,
                        status = ToolUiStatus.CANCELLED,
                        summary = "Cancelled"
                    )
                    throw ce
                } catch (t: Throwable) {
                    summaries[subagentId] = SubagentRunSummary(
                        id = subagentId,
                        role = role,
                        status = ToolUiStatus.FAILED,
                        summary = t.message?.take(180) ?: "Failed"
                    )
                }
            }
        }
        activeJobs[subagentId] = job
        job.invokeOnCompletion { activeJobs.remove(subagentId) }
        return job
    }

    fun cancelAll(reason: String = "Parent run cancelled") {
        activeJobs.values.forEach { it.cancel(CancellationException(reason)) }
    }

    fun listSummaries(): List<SubagentRunSummary> = summaries.values.sortedByDescending { it.updatedAtMs }
}
