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
}
