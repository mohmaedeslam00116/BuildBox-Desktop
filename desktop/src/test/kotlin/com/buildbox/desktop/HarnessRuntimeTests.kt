package com.buildbox.desktop

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HarnessRuntimeTests {

    @Test
    fun `run state machine enforces valid transitions and blocks terminal reversals`() {
        var s = HarnessRunStatus.CREATED
        s = RunStateMachine.transition(s, HarnessRunStatus.QUEUED)
        s = RunStateMachine.transition(s, HarnessRunStatus.RUNNING)
        s = RunStateMachine.transition(s, HarnessRunStatus.WAITING_FOR_APPROVAL)
        s = RunStateMachine.transition(s, HarnessRunStatus.RUNNING)
        s = RunStateMachine.transition(s, HarnessRunStatus.SUCCEEDED)
        assertEquals(HarnessRunStatus.SUCCEEDED, s)

        assertFalse(RunStateMachine.canTransition(HarnessRunStatus.SUCCEEDED, HarnessRunStatus.RUNNING))
        assertFailsWith<IllegalArgumentException> {
            RunStateMachine.transition(HarnessRunStatus.CANCELLED, HarnessRunStatus.RUNNING)
        }
    }

    @Test
    fun `durable run store reconciles interrupted runs after simulated process restart`() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "buildbox-rt-test-${System.nanoTime()}")
        try {
            val store1 = FileDurableRunStore(tempDir)
            val cp = DurableRunCheckpoint(
                runId = "run-crash-1",
                sessionId = "sess-1",
                workspacePath = "C:/repo/demo",
                providerId = "agy",
                status = HarnessRunStatus.RUNNING,
                lastSeq = 7L,
                idempotencyKey = "idem-1"
            )
            store1.saveCheckpoint(cp)
            store1.appendEvent("run-crash-1", 1L, "tool.start", "token=ghp_1234567890abcdef123456")

            // Simulate process restart with a fresh store instance
            val store2 = FileDurableRunStore(tempDir)
            val reconciled = store2.reconcileInterruptedRuns()
            assertEquals(1, reconciled.size)
            assertEquals(HarnessRunStatus.PARTIAL, reconciled.first().status)
            assertEquals(SideEffectDispatchStatus.STARTED_UNKNOWN, reconciled.first().dispatchStatus)

            val events = store2.loadEvents("run-crash-1")
            assertEquals(1, events.size)
            assertFalse(events.first().contains("ghp_1234567890"))
            assertTrue(events.first().contains("[REDACTED_GH_TOKEN]"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `workspace lock manager serializes concurrent runs on same workspace`() = runBlocking {
        val lockManager = WorkspaceLockManager()
        val concurrentCount = AtomicInteger(0)
        val maxObserved = AtomicInteger(0)

        val jobs = (1..4).map {
            async {
                lockManager.withWorkspaceLock("C:/projects/shared-repo") {
                    val cur = concurrentCount.incrementAndGet()
                    maxObserved.updateAndGet { prev -> maxOf(prev, cur) }
                    delay(20)
                    concurrentCount.decrementAndGet()
                }
            }
        }
        jobs.awaitAll()
        assertEquals(1, maxObserved.get())
    }

    @Test
    fun `retry policy retries transient failures and stops immediately on policy denial`() = runBlocking {
        val policy = RetryPolicy(maxAttempts = 3, baseDelayMs = 10L, maxDelayMs = 30L)
        var attempts = 0
        val res = policy.executeWithRetry { attempt ->
            attempts = attempt + 1
            if (attempt < 2) throw RuntimeException("HTTP 429 rate limit")
            "ok"
        }
        assertEquals("ok", res)
        assertEquals(3, attempts)

        var nonRetryAttempts = 0
        assertFailsWith<IllegalStateException> {
            policy.executeWithRetry {
                nonRetryAttempts++
                throw IllegalStateException("Policy denied tool execution")
            }
        }
        assertEquals(1, nonRetryAttempts)
    }

    @Test
    fun `idempotency registry prevents duplicate side-effect dispatch`() {
        val reg = IdempotencyRegistry()
        assertTrue(reg.tryBegin("op-123"))
        assertFalse(reg.tryBegin("op-123"))
        assertEquals(SideEffectDispatchStatus.STARTED_UNKNOWN, reg.statusOf("op-123"))
        reg.markConfirmed("op-123")
        assertEquals(SideEffectDispatchStatus.CONFIRMED, reg.statusOf("op-123"))
    }

    @Test
    fun `subagent coordinator cancels active children when parent cancels`() = runBlocking {
        val coordinator = SubagentCoordinator(maxConcurrentSubagents = 2)
        val job = coordinator.launchSubagent(this, "sub-1", "Log Analyzer") {
            delay(5000)
            "done"
        }
        delay(30)
        coordinator.cancelAll("Parent interrupted")
        job.join()
        val summary = coordinator.listSummaries().first { it.id == "sub-1" }
        assertEquals(ToolUiStatus.CANCELLED, summary.status)
    }
}
