package com.buildbox.desktop

/**
 * Deterministic Timeline Grouper:
 * Collapses consecutive completed READ/search ToolCallItems (2+) into a single
 * expandable ActivityGroup ("Worked for N steps"), while NEVER hiding:
 * - RUNNING or FAILED tool calls
 * - WRITE_WORKSPACE, EXEC_SHELL, or EXTERNAL_NETWORK operations
 * - User prompts, assistant messages, or system notices
 */
sealed class GroupedTimelineEntry {
    abstract val key: String

    data class SingleItem(
        override val key: String,
        val item: AgentTimelineItem
    ) : GroupedTimelineEntry()

    data class ActivityGroup(
        override val key: String,
        val steps: List<AgentTimelineItem.ToolCallItem>
    ) : GroupedTimelineEntry()
}

object HarnessTimelineGrouper {
    fun isSafeToCollapse(item: AgentTimelineItem.ToolCallItem): Boolean {
        if (item.status != ToolCallStatus.SUCCESS) return false
        val assessment = SideEffectClassifier.classify(item.toolName, "", item.detail)
        return assessment.scope == SideEffectScope.READ
    }

    fun group(items: List<AgentTimelineItem>): List<GroupedTimelineEntry> {
        val result = ArrayList<GroupedTimelineEntry>(items.size)
        val buffer = ArrayList<AgentTimelineItem.ToolCallItem>()

        fun flushBuffer() {
            if (buffer.isEmpty()) return
            if (buffer.size == 1) {
                val single = buffer[0]
                result.add(GroupedTimelineEntry.SingleItem(single.id, single))
            } else {
                val groupKey = "grp-${buffer.first().id}-${buffer.size}"
                result.add(GroupedTimelineEntry.ActivityGroup(groupKey, buffer.toList()))
            }
            buffer.clear()
        }

        for (item in items) {
            if (item is AgentTimelineItem.ToolCallItem && isSafeToCollapse(item)) {
                buffer.add(item)
            } else {
                flushBuffer()
                result.add(GroupedTimelineEntry.SingleItem(item.id, item))
            }
        }
        flushBuffer()
        return result
    }
}
