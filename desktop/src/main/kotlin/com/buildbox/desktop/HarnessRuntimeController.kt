package com.buildbox.desktop

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong
import java.io.File
import java.util.Collections

/**
 * Phase 2 (I/O-Agnostic Core Runtime):
 * Encapsulates agent turn execution (ACP persistent + Headless NDJSON fallback),
 * KV-cache-friendly tail context assembly, cancellation, and trace recording
 * outside Compose UI files.
 */
class HarnessRuntimeController(
    private val scope: CoroutineScope,
    private val acpClients: MutableMap<String, AcpClient>,
    private val onActiveProcessChanged: (Process?) -> Unit,
    private val onUpdateSession: (String, (AgentSession) -> AgentSession) -> Unit,
    private val onTraceRecorded: (HarnessTraceEvent) -> Unit,
    private val onRefreshGitChanges: (String) -> Unit,
    private val uiDispatcher: CoroutineDispatcher = Dispatchers.Main,
    private val runStore: DurableRunStore = FileDurableRunStore(),
    private val workspaceLocks: WorkspaceLockManager = WorkspaceLockManager(),
    private val turnTimeoutMs: Long = 900_000L
) {
    private val idempotencyRegistry = IdempotencyRegistry()
    fun acpKeyFor(sess: AgentSession): String = "${sess.id}:${sess.provider.name}:${sess.workspacePath}"

    private fun recordTrace(
        sess: AgentSession,
        eventType: String,
        detail: String,
        durationMs: Long? = null,
        level: TraceLevel = TraceLevel.INFO,
        runId: String = sess.id,
        seq: Long = System.nanoTime()
    ) {
        val redactedDetail = HarnessSecretRedactor.redact(detail)
        val ev = HarnessObservability.record(
            sessionId = sess.id,
            provider = sess.provider,
            transport = sess.transportMode,
            eventType = eventType,
            detail = redactedDetail,
            durationMs = durationMs,
            level = level
        )
        runStore.appendEvent(runId, seq, eventType, redactedDetail)
        onTraceRecorded(ev)
    }

    suspend fun executeAgentTurn(
        sessSnapshot: AgentSession,
        config: DesktopConfig,
        cliStatus: CliStatus?,
        promptText: String,
        displayPrompt: String,
        gitChangesCount: Int,
        autoHealStatus: AutoHealStatus,
        onClearComposer: () -> Unit,
        onMissingCliToast: (CliProvider) -> Unit
    ): Boolean {
        val cleanPrompt = promptText.trim()
        if (cleanPrompt.isEmpty() || sessSnapshot.isRunning) return false

        val exePath = cliStatus?.resolvedPath?.takeIf { it.isNotBlank() }
            ?: CliHarnessRunner.resolveExecutable(
                sessSnapshot.provider.binaryName,
                CliHarnessRunner.customPathFor(sessSnapshot.provider, config)
            )

        if (exePath.isNullOrBlank()) {
            recordTrace(sessSnapshot, "cli.missing", "${sessSnapshot.provider.binaryName} not found", level = TraceLevel.ERROR)
            onUpdateSession(sessSnapshot.id) { s ->
                s.copy(
                    items = s.items + AgentTimelineItem.SystemNoticeItem(
                        id = "err-${System.nanoTime()}",
                        title = "${sessSnapshot.provider.displayName} غير مثبّت",
                        detail = "لم يتم العثور على ${sessSnapshot.provider.binaryName}. ثبّته بالأمر: ${sessSnapshot.provider.installCommand} أو حدد المسار من إعدادات CLI.",
                        isError = true,
                        nextStepHint = "الخطوة التالية: افتح إعدادات CLI وحدد مسار الأداة أو قم بتثبيتها.",
                        recoveryAction = FailureRecoveryAction.OPEN_CLI_SETTINGS
                    )
                )
            }
            onMissingCliToast(sessSnapshot.provider)
            return false
        }

        val queueTask = HarnessEventQueue.enqueue(
            priority = if (autoHealStatus.isActive) HarnessTaskPriority.AUTO_HEAL else HarnessTaskPriority.URGENT_USER,
            title = displayPrompt
        )
        HarnessEventQueue.pollNext()

        val turnIdempotencyKey = "turn-${sessSnapshot.id}-${queueTask.id}"
        if (!idempotencyRegistry.tryBegin(turnIdempotencyKey)) {
            HarnessEventQueue.markIdle()
            return false
        }
        val cliPolicy = HarnessPolicyEngine.evaluateCliExecution(
            provider = sessSnapshot.provider,
            workspacePath = sessSnapshot.workspacePath,
            mode = sessSnapshot.permissionMode
        )
        if (cliPolicy == PolicyDecision.DENY && sessSnapshot.permissionMode != HarnessPermissionMode.SAFE_READ_ONLY) {
            idempotencyRegistry.markFailed(turnIdempotencyKey)
            HarnessEventQueue.markIdle()
            return false
        }

        onClearComposer()
        val turnStartMs = System.currentTimeMillis()
        val runId = "run-${sessSnapshot.id}-${turnStartMs}"
        val eventSeq = AtomicLong(0L)
        var currentRunStatus = HarnessRunStatus.QUEUED
        runStore.saveCheckpoint(
            DurableRunCheckpoint(
                runId = runId,
                sessionId = sessSnapshot.id,
                workspacePath = sessSnapshot.workspacePath,
                providerId = sessSnapshot.provider.id,
                status = currentRunStatus,
                lastSeq = 0L,
                idempotencyKey = turnIdempotencyKey
            )
        )
        val userItemId = "usr-${System.nanoTime()}"
        val msgItemId = "msg-${System.nanoTime()}"
        val thoughtItemId = "thought-${System.nanoTime()}"
        val turnSources = Collections.synchronizedSet(linkedSetOf<String>())
        val nowStr = java.time.LocalTime.now().toString().take(8)
        val autoTitle = if (sessSnapshot.items.isEmpty()) displayPrompt.take(34) else sessSnapshot.title

        val compaction = if (sessSnapshot.items.size > 24) ContextCompactor.compact(sessSnapshot.items, keepRecentCount = 8) else null
        val compactedNote = if (compaction != null && compaction.compactedSummary.isNotBlank()) {
            "\n[Compacted Session Context | ${compaction.droppedCount} older steps]\n${compaction.compactedSummary}"
        } else ""

        // KV-cache-friendly tail context: workspace status + persistent workspace memory
        val promptWithTail = cleanPrompt +
            compactedNote +
            HarnessObservability.buildTailStatusContext(
                session = sessSnapshot,
                gitChangesCount = gitChangesCount,
                autoHeal = autoHealStatus
            ) +
            HarnessMemoryStore.buildMemoryTailContext(sessSnapshot.workspacePath)

        recordTrace(
            sessSnapshot,
            "turn.start",
            "[${queueTask.priority.name}] ${displayPrompt.take(90)}",
            runId = runId,
            seq = eventSeq.incrementAndGet()
        )

        onUpdateSession(sessSnapshot.id) { s ->
            s.copy(
                title = autoTitle,
                isRunning = true,
                updatedAt = System.currentTimeMillis(),
                items = s.items + listOf(
                    AgentTimelineItem.UserPromptItem(
                        id = userItemId,
                        text = displayPrompt,
                        timestamp = nowStr,
                        provider = sessSnapshot.provider,
                        workspacePath = sessSnapshot.workspacePath
                    ),
                    AgentTimelineItem.AgentMessageItem(
                        id = msgItemId,
                        text = "",
                        isStreaming = true,
                        provider = sessSnapshot.provider,
                        model = sessSnapshot.model
                    )
                )
            )
        }

        fun handleHarnessEvent(ev: HarnessStreamEvent) {
            scope.launch(uiDispatcher) {
                when (ev) {
                    is HarnessStreamEvent.SessionStarted -> {
                        onUpdateSession(sessSnapshot.id) { s -> s.copy(cliSessionId = ev.cliSessionId) }
                    }
                    is HarnessStreamEvent.TransportChanged -> {
                        recordTrace(sessSnapshot, "transport.selected", ev.mode.label, runId = runId, seq = eventSeq.incrementAndGet())
                        onUpdateSession(sessSnapshot.id) { s -> s.copy(transportMode = ev.mode) }
                    }
                    is HarnessStreamEvent.ThoughtDelta -> {
                        onUpdateSession(sessSnapshot.id) { s ->
                            val hasThought = s.items.any { it.id == thoughtItemId }
                            val nextItems = if (hasThought) {
                                s.items.map { item ->
                                    if (item is AgentTimelineItem.ThoughtItem && item.id == thoughtItemId) {
                                        item.copy(text = item.text + ev.text)
                                    } else item
                                }
                            } else {
                                val msgIdx = s.items.indexOfLast { it.id == msgItemId }
                                val tItem = AgentTimelineItem.ThoughtItem(id = thoughtItemId, text = ev.text)
                                if (msgIdx >= 0) s.items.toMutableList().apply { add(msgIdx, tItem) } else s.items + tItem
                            }
                            s.copy(items = nextItems)
                        }
                    }
                    is HarnessStreamEvent.TextDelta -> {
                        onUpdateSession(sessSnapshot.id) { s ->
                            s.copy(
                                items = s.items.map { item ->
                                    if (item is AgentTimelineItem.AgentMessageItem && item.id == msgItemId) {
                                        val nextText = if (ev.isReplace) ev.text else item.text + ev.text
                                        item.copy(text = nextText)
                                    } else item
                                }
                            )
                        }
                    }
                    is HarnessStreamEvent.ToolStarted -> {
                        val srcLabel = if (ev.detail.isNotBlank()) "${ev.toolName}: ${ev.detail.take(40)}" else ev.toolName
                        turnSources.add(srcLabel)
                        recordTrace(sessSnapshot, "tool.start", "${ev.toolName} ${ev.detail}".trim(), runId = runId, seq = eventSeq.incrementAndGet())
                        val toolId = "tool-${ev.callId}"
                        onUpdateSession(sessSnapshot.id) { s ->
                            val already = s.items.any { it.id == toolId }
                            val nextItems = if (already) {
                                s.items.map {
                                    if (it is AgentTimelineItem.ToolCallItem && it.id == toolId) {
                                        it.copy(toolName = ev.toolName, detail = ev.detail.ifBlank { it.detail })
                                    } else it
                                }
                            } else {
                                val msgIdx = s.items.indexOfLast { it.id == msgItemId }
                                val newTool = AgentTimelineItem.ToolCallItem(
                                    id = toolId,
                                    toolName = ev.toolName,
                                    detail = ev.detail,
                                    status = ToolCallStatus.RUNNING
                                )
                                if (msgIdx >= 0) s.items.toMutableList().apply { add(msgIdx, newTool) } else s.items + newTool
                            }
                            s.copy(items = nextItems)
                        }
                    }
                    is HarnessStreamEvent.ToolFinished -> {
                        recordTrace(
                            sessSnapshot,
                            "tool.end",
                            ev.callId,
                            level = if (ev.success) TraceLevel.SUCCESS else TraceLevel.ERROR,
                            runId = runId,
                            seq = eventSeq.incrementAndGet()
                        )
                        val toolId = "tool-${ev.callId}"
                        onUpdateSession(sessSnapshot.id) { s ->
                            s.copy(
                                items = s.items.map { item ->
                                    if (item is AgentTimelineItem.ToolCallItem && item.id == toolId) {
                                        item.copy(
                                            status = if (ev.success) ToolCallStatus.SUCCESS else ToolCallStatus.FAILED,
                                            outputPreview = ev.outputPreview
                                        )
                                    } else item
                                }
                            )
                        }
                    }
                    is HarnessStreamEvent.UsageReported -> {
                        recordTrace(sessSnapshot, "usage.reported", ev.summary, runId = runId, seq = eventSeq.incrementAndGet())
                        onUpdateSession(sessSnapshot.id) { s -> s.copy(totalTokensText = ev.summary) }
                    }
                    is HarnessStreamEvent.ErrorNotice -> {
                        recordTrace(sessSnapshot, "agent.notice", ev.message, level = TraceLevel.WARN, runId = runId, seq = eventSeq.incrementAndGet())
                        val classified = HarnessObservability.classifyFailure(ev.message, sessSnapshot.provider)
                        onUpdateSession(sessSnapshot.id) { s ->
                            s.copy(
                                items = s.items + AgentTimelineItem.SystemNoticeItem(
                                    id = "err-${System.nanoTime()}",
                                    title = classified.title,
                                    detail = classified.detail,
                                    isError = true,
                                    nextStepHint = classified.nextStepHint,
                                    recoveryAction = classified.recoveryAction
                                )
                            )
                        }
                    }
                }
            }
        }

        currentRunStatus = RunStateMachine.transition(currentRunStatus, HarnessRunStatus.RUNNING)
        runStore.saveCheckpoint(
            DurableRunCheckpoint(
                runId = runId,
                sessionId = sessSnapshot.id,
                workspacePath = sessSnapshot.workspacePath,
                providerId = sessSnapshot.provider.id,
                status = currentRunStatus,
                lastSeq = eventSeq.incrementAndGet(),
                idempotencyKey = "turn-${sessSnapshot.id}-${queueTask.id}",
                dispatchStatus = SideEffectDispatchStatus.STARTED_UNKNOWN
            )
        )
        var turnSucceeded = false
        var timedOut = false
        var acpAttemptedAndDone = false
        workspaceLocks.withWorkspaceLock(sessSnapshot.workspacePath) {
            val completedWithinBudget = withTimeoutOrNull(turnTimeoutMs) {
        val acpCmd = CliHarnessRunner.buildAcpLaunchCommand(
            provider = sessSnapshot.provider,
            executablePath = exePath,
            acpCommandPath = cliStatus?.acpCommandPath.orEmpty(),
            workspacePath = sessSnapshot.workspacePath
        )

        if (acpCmd != null) {
            val key = acpKeyFor(sessSnapshot)
            val acp = acpClients.getOrPut(key) {
                AcpClient(
                    provider = sessSnapshot.provider,
                    launchCommand = acpCmd,
                    workspacePath = sessSnapshot.workspacePath
                )
            }
            acp.permissionMode = sessSnapshot.permissionMode
            acp.onStreamEvent = ::handleHarnessEvent
            acp.onPermissionRequested = { req ->
                scope.launch(uiDispatcher) {
                    recordTrace(sessSnapshot, "permission.request", req.toolTitle, level = TraceLevel.WARN, runId = runId, seq = eventSeq.incrementAndGet())
                    onUpdateSession(sessSnapshot.id) { it.copy(pendingPermission = req) }
                }
            }

            val connRes = acp.ensureConnected()
            if (connRes.isSuccess) {
                val sidRes = acp.ensureSession(if (sessSnapshot.continueSession) sessSnapshot.cliSessionId else null)
                if (sidRes.isSuccess) {
                    val sid = sidRes.getOrThrow()
                    acp.setMode(sessSnapshot.permissionMode)
                    handleHarnessEvent(HarnessStreamEvent.TransportChanged(HarnessTransportMode.ACP_PERSISTENT))
                    handleHarnessEvent(HarnessStreamEvent.SessionStarted(sid))
                    val promptRes = acp.sendPrompt(sid, promptWithTail, sessSnapshot.model)
                    acpAttemptedAndDone = true
                    turnSucceeded = promptRes.isSuccess
                    promptRes.onFailure { err ->
                        handleHarnessEvent(HarnessStreamEvent.ErrorNotice(err.message ?: "توقفت جولة ACP"))
                    }
                } else {
                    acp.close()
                    acpClients.remove(key)
                }
            } else {
                acp.close()
                acpClients.remove(key)
            }
        }

        if (!acpAttemptedAndDone) {
            handleHarnessEvent(HarnessStreamEvent.TransportChanged(HarnessTransportMode.HEADLESS_FALLBACK))
            val result = CliHarnessRunner.runPromptStreaming(
                provider = sessSnapshot.provider,
                executablePath = exePath,
                prompt = promptWithTail,
                model = sessSnapshot.model,
                permissionMode = sessSnapshot.permissionMode,
                workspacePath = sessSnapshot.workspacePath,
                continueSession = sessSnapshot.continueSession,
                cliSessionId = sessSnapshot.cliSessionId,
                onProcessStarted = { proc ->
                    scope.launch(uiDispatcher) { onActiveProcessChanged(proc) }
                },
                onEvent = ::handleHarnessEvent
            )
            turnSucceeded = result.getOrNull() == 0
            result.onFailure { err ->
                handleHarnessEvent(HarnessStreamEvent.ErrorNotice(err.message ?: "فشل تشغيل الوكيل"))
            }
        }

                true
            }
            if (completedWithinBudget == null) {
                timedOut = true
                handleHarnessEvent(HarnessStreamEvent.ErrorNotice("انتهت مهلة الجولة (${turnTimeoutMs / 1000}s) — تحقق من حالة مساحة العمل قبل إعادة المحاولة."))
            }
        }
        val finalStatus = when {
            timedOut -> HarnessRunStatus.TIMED_OUT
            turnSucceeded -> HarnessRunStatus.SUCCEEDED
            else -> HarnessRunStatus.FAILED
        }
        runStore.saveCheckpoint(
            DurableRunCheckpoint(
                runId = runId,
                sessionId = sessSnapshot.id,
                workspacePath = sessSnapshot.workspacePath,
                providerId = sessSnapshot.provider.id,
                status = finalStatus,
                lastSeq = eventSeq.incrementAndGet(),
                idempotencyKey = "turn-${sessSnapshot.id}-${queueTask.id}",
                dispatchStatus = when {
                    timedOut -> SideEffectDispatchStatus.STARTED_UNKNOWN
                    turnSucceeded -> SideEffectDispatchStatus.CONFIRMED
                    else -> SideEffectDispatchStatus.FAILED
                },
                stopReason = if (timedOut) "turn_timeout" else if (turnSucceeded) "completed" else "failed"
            )
        )
        val elapsed = System.currentTimeMillis() - turnStartMs
        if (turnSucceeded) idempotencyRegistry.markConfirmed(turnIdempotencyKey)
        else if (!timedOut) idempotencyRegistry.markFailed(turnIdempotencyKey)
        recordTrace(
            sessSnapshot,
            "turn.end",
            if (turnSucceeded) "completed" else if (timedOut) "timed_out_unknown_outcome" else "failed_or_interrupted",
            durationMs = elapsed,
            level = if (turnSucceeded) TraceLevel.SUCCESS else TraceLevel.WARN,
            runId = runId,
            seq = eventSeq.incrementAndGet()
        )

        HarnessEventQueue.markIdle()
        onActiveProcessChanged(null)
        onRefreshGitChanges(sessSnapshot.workspacePath)
        onUpdateSession(sessSnapshot.id) { s ->
            s.copy(
                isRunning = false,
                pendingPermission = null,
                items = s.items.map { item ->
                    if (item is AgentTimelineItem.AgentMessageItem && item.id == msgItemId) {
                        item.copy(isStreaming = false, sources = turnSources.toList())
                    } else item
                }
            )
        }
        return turnSucceeded
    }
}
