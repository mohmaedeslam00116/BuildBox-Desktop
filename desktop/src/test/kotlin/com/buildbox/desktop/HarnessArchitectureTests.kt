package com.buildbox.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HarnessArchitectureTests {

    @Test
    fun `event queue prioritizes urgent user tasks over background watch and auto-heal`() {
        HarnessEventQueue.clearBackgroundTasks()
        while (HarnessEventQueue.pollNext() != null) { /* drain */ }

        HarnessEventQueue.enqueue(HarnessTaskPriority.BACKGROUND_WATCH, "Watch sync")
        HarnessEventQueue.enqueue(HarnessTaskPriority.AUTO_HEAL, "CI auto-heal")
        HarnessEventQueue.enqueue(HarnessTaskPriority.URGENT_USER, "User prompt")

        assertEquals(HarnessTaskPriority.URGENT_USER, HarnessEventQueue.pollNext()?.priority)
        assertEquals(HarnessTaskPriority.AUTO_HEAL, HarnessEventQueue.pollNext()?.priority)
        assertEquals(HarnessTaskPriority.BACKGROUND_WATCH, HarnessEventQueue.pollNext()?.priority)
        assertNull(HarnessEventQueue.pollNext())
        HarnessEventQueue.markIdle()
    }

    @Test
    fun `event queue defers non-urgent notifications while user is typing`() {
        HarnessEventQueue.markUserTyping(true)
        assertTrue(HarnessEventQueue.deferIfTyping("Background sync ready", ToastType.INFO))
        assertFalse(HarnessEventQueue.deferIfTyping("Critical build failure", ToastType.ERROR))

        HarnessEventQueue.markUserTyping(false)
        val drained = HarnessEventQueue.drainDeferredToasts()
        assertTrue(drained.any { it.first == "Background sync ready" })
    }

    @Test
    fun `memory store isolates workspace memories and respects global opt-out`() {
        val ws = "C:/projects/demo-harness-test-${System.nanoTime()}"
        try {
            HarnessMemoryStore.isMemoryEnabled = true
            val added = HarnessMemoryStore.addMemory(ws, "Use Java 21 with Gradle KTS")
            assertNotNull(added)

            val loaded = HarnessMemoryStore.loadMemories(ws)
            assertTrue(loaded.any { it.summary == "Use Java 21 with Gradle KTS" })

            val tail = HarnessMemoryStore.buildMemoryTailContext(ws)
            assertTrue(tail.contains("Workspace Memory"))
            assertTrue(tail.contains("Use Java 21 with Gradle KTS"))

            HarnessMemoryStore.isMemoryEnabled = false
            assertEquals("", HarnessMemoryStore.buildMemoryTailContext(ws))
            assertNull(HarnessMemoryStore.addMemory(ws, "Should not be saved"))
        } finally {
            HarnessMemoryStore.isMemoryEnabled = true
            HarnessMemoryStore.clearWorkspaceMemories(ws)
        }
    }

    @Test
    fun `sequence reducer rejects duplicate eventIds and out-of-order seq numbers`() {
        val reducer = HarnessSequenceReducer()
        val ev1 = HarnessEventEnvelope("evt-1", 1L, "run-1", HarnessStreamEvent.TextDelta("Hello"))
        val ev1Dup = HarnessEventEnvelope("evt-1", 2L, "run-1", HarnessStreamEvent.TextDelta("Hello"))
        val evOutOfOrder = HarnessEventEnvelope("evt-2", 1L, "run-1", HarnessStreamEvent.TextDelta("Stale"))
        val ev2 = HarnessEventEnvelope("evt-3", 2L, "run-1", HarnessStreamEvent.TextDelta(" World"))

        assertTrue(reducer.accept(ev1))
        assertFalse(reducer.accept(ev1Dup))
        assertFalse(reducer.accept(evOutOfOrder))
        assertTrue(reducer.accept(ev2))
        assertEquals(2L, reducer.lastSeq("run-1"))
    }

    @Test
    fun `side effect classifier separates read, write, shell, and network scopes`() {
        val read = SideEffectClassifier.classify("read_file", "read", "src/Main.kt")
        assertEquals(SideEffectScope.READ, read.scope)

        val write = SideEffectClassifier.classify("edit_file", "write", "desktop/Main.kt")
        assertEquals(SideEffectScope.WRITE_WORKSPACE, write.scope)
        assertEquals(ReversibilityKind.REVERSIBLE_GIT, write.reversibility)

        val shell = SideEffectClassifier.classify("bash", "exec", "rm -rf build/")
        assertEquals(SideEffectScope.EXEC_SHELL, shell.scope)
        assertEquals(ReversibilityKind.IRREVERSIBLE, shell.reversibility)

        val net = SideEffectClassifier.classify("http_push", "network", "https://api.github.com/releases")
        assertEquals(SideEffectScope.EXTERNAL_NETWORK, net.scope)
        assertEquals(ReversibilityKind.IRREVERSIBLE, net.reversibility)
    }

    @Test
    fun `timeline grouper collapses consecutive read successes but never hides failures or writes`() {
        val items = listOf(
            AgentTimelineItem.ToolCallItem("t1", "read_file", "A.kt", "", ToolCallStatus.SUCCESS),
            AgentTimelineItem.ToolCallItem("t2", "grep_search", "Main", "", ToolCallStatus.SUCCESS),
            AgentTimelineItem.ToolCallItem("t3", "read_file", "Broken.kt", "err", ToolCallStatus.FAILED),
            AgentTimelineItem.ToolCallItem("t4", "edit_file", "Main.kt", "", ToolCallStatus.SUCCESS),
            AgentTimelineItem.ToolCallItem("t5", "read_file", "B.kt", "", ToolCallStatus.RUNNING)
        )
        val grouped = HarnessTimelineGrouper.group(items)
        assertEquals(4, grouped.size)
        assertTrue(grouped[0] is GroupedTimelineEntry.ActivityGroup)
        assertEquals(2, (grouped[0] as GroupedTimelineEntry.ActivityGroup).steps.size)
        assertTrue(grouped[1] is GroupedTimelineEntry.SingleItem)
        assertTrue(grouped[2] is GroupedTimelineEntry.SingleItem)
        assertTrue(grouped[3] is GroupedTimelineEntry.SingleItem)
    }

    @Test
    fun `secret redactor masks GitHub, API, and Bearer tokens`() {
        val raw = "token=ghp_1234567890abcdef123456 key=sk-proj1234567890abcdef12 auth=Bearer mySecretJwtToken123"
        val clean = HarnessSecretRedactor.redact(raw)
        assertFalse(clean.contains("ghp_1234567890"))
        assertFalse(clean.contains("sk-proj1234567890"))
        assertFalse(clean.contains("mySecretJwtToken123"))
        assertTrue(clean.contains("[REDACTED_GH_TOKEN]"))
        assertTrue(clean.contains("[REDACTED_API_KEY]"))
        assertTrue(clean.contains("[REDACTED_TOKEN]"))
    }

    @Test
    fun `event queue supports reordering and removing queued user prompts`() {
        HarnessEventQueue.clearBackgroundTasks()
        while (HarnessEventQueue.pollNext() != null) { /* drain */ }

        val t1 = HarnessEventQueue.enqueue(HarnessTaskPriority.URGENT_USER, "First task")
        val t2 = HarnessEventQueue.enqueue(HarnessTaskPriority.URGENT_USER, "Second task")
        assertTrue(HarnessEventQueue.moveTaskUp(t2.id))
        val firstPolled = HarnessEventQueue.pollNext()
        assertEquals("Second task", firstPolled?.title)
        assertTrue(HarnessEventQueue.removeTask(t2.id) || HarnessEventQueue.removeTask(t1.id))
        HarnessEventQueue.markIdle()
    }

    @Test
    fun `markdown parser handles unclosed streaming code fences gracefully`() {
        val blocks = HarnessMarkdownParser.parse("# Title\n```kotlin\nfun demo() {")
        assertEquals(2, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        val fence = blocks[1] as MarkdownBlock.CodeFence
        assertEquals("kotlin", fence.language)
        assertFalse(fence.isClosed)
    }
}
