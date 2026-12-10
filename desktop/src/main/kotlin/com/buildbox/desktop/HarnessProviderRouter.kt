package com.buildbox.desktop

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Layer 5 — Provider Capability Profiles, Task-Based Routing, Circuit Breakers,
 * Policy-Aware Fallbacks, and Cost/Resource Budgets.
 */
enum class TaskProfile {
    QUICK_CLASSIFICATION,
    REPO_SEARCH,
    CODING,
    LONG_CONTEXT,
    FINAL_SYNTHESIS
}

data class ProviderCapabilityProfile(
    val provider: CliProvider,
    val modelId: String,
    val supportsStreaming: Boolean,
    val supportsToolCalling: Boolean,
    val supportsAcp: Boolean,
    val supportsStructuredOutput: Boolean,
    val contextWindowTokens: Int,
    val isLocal: Boolean = false,
    val lastVerifiedDate: String = "2026-12-10"
)

enum class CircuitState {
    CLOSED,
    OPEN,
    HALF_OPEN
}

class ProviderCircuitBreaker(
    private val failureThreshold: Int = 3,
    private val cooldownMs: Long = 30_000L
) {
    private val failures = ConcurrentHashMap<CliProvider, AtomicInteger>()
    private val openedAtMs = ConcurrentHashMap<CliProvider, AtomicLong>()

    fun state(provider: CliProvider, nowMs: Long = System.currentTimeMillis()): CircuitState {
        val opened = openedAtMs[provider]?.get() ?: 0L
        if (opened == 0L) return CircuitState.CLOSED
        return if (nowMs - opened >= cooldownMs) CircuitState.HALF_OPEN else CircuitState.OPEN
    }

    fun recordSuccess(provider: CliProvider) {
        failures[provider]?.set(0)
        openedAtMs.remove(provider)
    }

    fun recordFailure(provider: CliProvider, nowMs: Long = System.currentTimeMillis()) {
        val count = failures.computeIfAbsent(provider) { AtomicInteger(0) }.incrementAndGet()
        if (count >= failureThreshold) {
            openedAtMs.computeIfAbsent(provider) { AtomicLong(nowMs) }.set(nowMs)
        }
    }
}

data class RoutingDecision(
    val selected: ProviderCapabilityProfile,
    val isFallback: Boolean,
    val reason: String,
    val lostCapabilities: List<String> = emptyList()
)

object ProviderCapabilityRegistry {
    val defaultProfiles: List<ProviderCapabilityProfile> = listOf(
        ProviderCapabilityProfile(
            provider = CliProvider.ANTIGRAVITY,
            modelId = "gemini-2.5-pro",
            supportsStreaming = true,
            supportsToolCalling = true,
            supportsAcp = true,
            supportsStructuredOutput = true,
            contextWindowTokens = 1_000_000
        ),
        ProviderCapabilityProfile(
            provider = CliProvider.ANTIGRAVITY,
            modelId = "gemini-2.5-flash",
            supportsStreaming = true,
            supportsToolCalling = true,
            supportsAcp = true,
            supportsStructuredOutput = true,
            contextWindowTokens = 1_000_000
        ),
        ProviderCapabilityProfile(
            provider = CliProvider.CODEX,
            modelId = "gpt-5.3-codex",
            supportsStreaming = true,
            supportsToolCalling = true,
            supportsAcp = true,
            supportsStructuredOutput = true,
            contextWindowTokens = 200_000
        ),
        ProviderCapabilityProfile(
            provider = CliProvider.OPENCODE,
            modelId = "anthropic/claude-sonnet-4-5",
            supportsStreaming = true,
            supportsToolCalling = true,
            supportsAcp = true,
            supportsStructuredOutput = true,
            contextWindowTokens = 200_000
        )
    )
}

class ProviderRouter(
    private val profiles: List<ProviderCapabilityProfile> = ProviderCapabilityRegistry.defaultProfiles,
    private val circuitBreaker: ProviderCircuitBreaker = ProviderCircuitBreaker()
) {
    fun selectProvider(
        preferredProvider: CliProvider,
        taskProfile: TaskProfile,
        installedStatuses: Map<CliProvider, CliStatus>,
        allowFallback: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): RoutingDecision? {
        val candidates = profiles.filter { prof ->
            val status = installedStatuses[prof.provider]
            (status?.isInstalled == true) && circuitBreaker.state(prof.provider, nowMs) != CircuitState.OPEN
        }
        if (candidates.isEmpty()) return null

        val preferredMatches = candidates.filter { it.provider == preferredProvider }
        val primary = pickBestForTask(preferredMatches, taskProfile)
        if (primary != null) {
            return RoutingDecision(
                selected = primary,
                isFallback = false,
                reason = "Primary provider ${primary.provider.shortLabel} healthy for ${taskProfile.name}"
            )
        }

        if (!allowFallback) return null
        val fallback = pickBestForTask(candidates, taskProfile) ?: return null
        val preferredBaseline = profiles.firstOrNull { it.provider == preferredProvider }
        val lost = ArrayList<String>()
        if (preferredBaseline != null) {
            if (preferredBaseline.supportsAcp && !fallback.supportsAcp) lost.add("ACP bidirectional approval")
            if (preferredBaseline.contextWindowTokens > fallback.contextWindowTokens) {
                lost.add("Reduced context window (${fallback.contextWindowTokens} vs ${preferredBaseline.contextWindowTokens})")
            }
            if (preferredBaseline.isLocal && !fallback.isLocal) lost.add("Local-only privacy boundary")
        }
        return RoutingDecision(
            selected = fallback,
            isFallback = true,
            reason = "Fallback from ${preferredProvider.shortLabel} to ${fallback.provider.shortLabel} (${fallback.modelId})",
            lostCapabilities = lost
        )
    }

    private fun pickBestForTask(list: List<ProviderCapabilityProfile>, task: TaskProfile): ProviderCapabilityProfile? {
        if (list.isEmpty()) return null
        return when (task) {
            TaskProfile.LONG_CONTEXT -> list.maxByOrNull { it.contextWindowTokens }
            TaskProfile.QUICK_CLASSIFICATION, TaskProfile.REPO_SEARCH ->
                list.firstOrNull { it.modelId.contains("flash", ignoreCase = true) } ?: list.first()
            TaskProfile.CODING, TaskProfile.FINAL_SYNTHESIS ->
                list.firstOrNull { it.supportsToolCalling && it.supportsStructuredOutput } ?: list.first()
        }
    }
}

data class RunCostBudget(
    val maxTotalTokens: Int = 120_000,
    val reservedOutputTokens: Int = 4_096,
    val maxToolCalls: Int = 40,
    val maxWallClockMs: Long = 900_000L
) {
    var usedInputTokens: Int = 0
        private set
    var usedOutputTokens: Int = 0
        private set
    var toolCallsCount: Int = 0
        private set

    fun availableInputBudget(): Int = (maxTotalTokens - reservedOutputTokens - usedInputTokens - usedOutputTokens).coerceAtLeast(0)

    fun recordUsage(inputDelta: Int, outputDelta: Int, toolDelta: Int = 0) {
        usedInputTokens += inputDelta.coerceAtLeast(0)
        usedOutputTokens += outputDelta.coerceAtLeast(0)
        toolCallsCount += toolDelta.coerceAtLeast(0)
    }

    fun isExhausted(elapsedMs: Long = 0L): Boolean {
        return (usedInputTokens + usedOutputTokens) >= (maxTotalTokens - reservedOutputTokens) ||
            toolCallsCount >= maxToolCalls ||
            elapsedMs >= maxWallClockMs
    }
}
