package com.buildbox.desktop

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.atomic.AtomicLong

/**
 * Phase 2 & HAX G3 (Time services based on context):
 * Prioritized event-driven ingress queue so urgent user prompts and interrupts
 * preempt background folder-watch / auto-heal tasks, and non-urgent notifications
 * are deferred while the user is actively typing.
 */
enum class HarnessTaskPriority(val weight: Int, val label: String) {
    URGENT_USER(0, "مهمة مستخدم فورية"),
    AUTO_HEAL(1, "إصلاح تلقائي (CI)"),
    BACKGROUND_WATCH(2, "مراقبة المجلدات")
}

data class QueuedHarnessTask(
    val id: Long,
    val priority: HarnessTaskPriority,
    val title: String,
    val enqueuedAtMs: Long = System.currentTimeMillis()
) : Comparable<QueuedHarnessTask> {
    override fun compareTo(other: QueuedHarnessTask): Int {
        val p = priority.weight.compareTo(other.priority.weight)
        return if (p != 0) p else id.compareTo(other.id)
    }
}

data class HarnessQueueSnapshot(
    val activePriority: HarnessTaskPriority? = null,
    val pendingCount: Int = 0,
    val deferredToastCount: Int = 0,
    val isUserTyping: Boolean = false,
    val pendingTasks: List<QueuedHarnessTask> = emptyList()
)

object HarnessEventQueue {
    private val seq = AtomicLong(1L)
    private val queue = PriorityBlockingQueue<QueuedHarnessTask>()
    private val deferredToasts = mutableListOf<Pair<String, ToastType>>()
    private val lock = Any()

    private val _snapshot = MutableStateFlow(HarnessQueueSnapshot())
    val snapshot: StateFlow<HarnessQueueSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var lastTypingAtMs: Long = 0L

    fun markUserTyping(active: Boolean) {
        lastTypingAtMs = if (active) System.currentTimeMillis() else 0L
        refreshSnapshot()
    }

    fun isUserActivelyTyping(nowMs: Long = System.currentTimeMillis()): Boolean {
        return lastTypingAtMs > 0L && (nowMs - lastTypingAtMs) < 1800L
    }

    fun enqueue(priority: HarnessTaskPriority, title: String): QueuedHarnessTask {
        val task = QueuedHarnessTask(
            id = seq.getAndIncrement(),
            priority = priority,
            title = title.take(80)
        )
        queue.offer(task)
        refreshSnapshot(active = _snapshot.value.activePriority)
        return task
    }

    fun pollNext(): QueuedHarnessTask? {
        val next = queue.poll()
        refreshSnapshot(active = next?.priority)
        return next
    }

    fun markIdle() {
        refreshSnapshot(active = null)
    }

    fun clearBackgroundTasks() {
        synchronized(lock) {
            queue.removeIf { it.priority != HarnessTaskPriority.URGENT_USER }
        }
        refreshSnapshot(active = _snapshot.value.activePriority)
    }

    fun removeTask(taskId: Long): Boolean {
        val removed = synchronized(lock) { queue.removeIf { it.id == taskId } }
        if (removed) refreshSnapshot(active = _snapshot.value.activePriority)
        return removed
    }

    fun moveTaskUp(taskId: Long): Boolean {
        val moved = synchronized(lock) {
            val ordered = queue.toList().sorted()
            val idx = ordered.indexOfFirst { it.id == taskId }
            if (idx <= 0) return@synchronized false
            val prev = ordered[idx - 1]
            val curr = ordered[idx]
            val swapped = ordered.toMutableList().apply {
                set(idx - 1, curr.copy(id = prev.id, priority = prev.priority))
                set(idx, prev.copy(id = curr.id, priority = curr.priority))
            }
            queue.clear()
            queue.addAll(swapped)
            true
        }
        if (moved) refreshSnapshot(active = _snapshot.value.activePriority)
        return moved
    }

    /**
     * HAX G3: Defer non-urgent background notifications while user is typing.
     * Returns true if deferred, false if safe to show immediately.
     */
    fun deferIfTyping(text: String, type: ToastType): Boolean {
        if (type == ToastType.ERROR || !isUserActivelyTyping()) return false
        synchronized(lock) {
            if (deferredToasts.size < 5) {
                deferredToasts.add(text to type)
            }
        }
        refreshSnapshot(active = _snapshot.value.activePriority)
        return true
    }

    fun drainDeferredToasts(): List<Pair<String, ToastType>> {
        if (isUserActivelyTyping()) return emptyList()
        val drained = synchronized(lock) {
            val copy = deferredToasts.toList()
            deferredToasts.clear()
            copy
        }
        refreshSnapshot(active = _snapshot.value.activePriority)
        return drained
    }

    private fun refreshSnapshot(active: HarnessTaskPriority? = _snapshot.value.activePriority) {
        val deferredCount = synchronized(lock) { deferredToasts.size }
        val orderedTasks = queue.toList().sorted()
        _snapshot.value = HarnessQueueSnapshot(
            activePriority = active,
            pendingCount = orderedTasks.size,
            deferredToastCount = deferredCount,
            isUserTyping = isUserActivelyTyping(),
            pendingTasks = orderedTasks
        )
    }
}
